import { AppError } from '../../lib/http-error.js';
import { ACCESS_TTL_SECONDS } from './auth-config.js';
import type { GoogleProfile } from './google.js';
import { hashPassword, validatePasswordPolicy, verifyPassword } from './password.js';
import type { RefreshTokensRepository } from './refresh-tokens.repository.js';
import {
  hashRefreshToken,
  issueSessionTokens,
  rotateRefreshToken,
  type IssuedSession,
  type RotateRefreshTokenOptions,
} from './tokens.js';
import { signAccessToken } from './jwt.js';
import type { UserRow, UsersRepository } from './users.repository.js';

/**
 * Authentication service (D2): registration, local and Google login, refresh
 * rotation and logout. Routes stay thin; all policy and error mapping lives
 * here so tests can exercise it with repository fakes.
 */
export interface AuthServiceDeps {
  readonly users: UsersRepository;
  readonly refreshTokens: RefreshTokensRepository;
  readonly jwtSecret: string;
}

export interface PublicUser {
  readonly id: string;
  readonly email: string;
  readonly displayName: string;
  readonly role: UserRow['role'];
}

export interface SessionResponse extends IssuedSession {
  readonly user: PublicUser;
}

export interface MeResponse extends PublicUser {
  readonly createdAt: string;
}

export interface RegisterInput {
  readonly email: string;
  readonly password: string;
  readonly displayName: string;
}

export interface LoginInput {
  readonly email: string;
  readonly password: string;
}

export type GoogleLoginOutcome =
  | { readonly status: 'login'; readonly session: SessionResponse }
  | { readonly status: 'created'; readonly session: SessionResponse };

const INVALID_CREDENTIALS_DETAIL = 'The email or password is incorrect.';

/** Public user shape used in auth responses (never exposes hashes). */
export function toPublicUser(user: UserRow): PublicUser {
  return { id: user.id, email: user.email, displayName: user.displayName, role: user.role };
}

/** Profile shape for GET/PATCH /v1/me (`createdAt` as ISO-8601 UTC). */
export function toMeResponse(user: UserRow): MeResponse {
  return { ...toPublicUser(user), createdAt: user.createdAt.toISOString() };
}

function isUniqueViolation(error: unknown): boolean {
  return (
    typeof error === 'object' &&
    error !== null &&
    'code' in error &&
    (error as { code?: unknown }).code === '23505'
  );
}

/**
 * Burns the same Argon2id time as a real verification when the user does not
 * exist or has no local password, so response timing cannot enumerate emails.
 */
let dummyHashPromise: Promise<string> | undefined;
function timingDummyHash(): Promise<string> {
  dummyHashPromise ??= hashPassword('timing-equalization-dummy-password-1');
  return dummyHashPromise;
}

export class AuthService {
  private readonly users: UsersRepository;
  private readonly refreshTokens: RefreshTokensRepository;
  private readonly jwtSecret: string;

  constructor(deps: AuthServiceDeps) {
    this.users = deps.users;
    this.refreshTokens = deps.refreshTokens;
    this.jwtSecret = deps.jwtSecret;
  }

  /** Creates a citizen account (role always 'citizen') and issues a session. */
  async register(
    input: RegisterInput,
    options: RotateRefreshTokenOptions = {},
  ): Promise<SessionResponse> {
    const policy = validatePasswordPolicy(input.password);
    if (!policy.valid) {
      throw new AppError('VALIDATION_ERROR', 'The password does not meet the security policy.', {
        status: 422,
        errors: policy.errors,
      });
    }

    const existing = await this.users.findByEmail(input.email);
    if (existing !== null) {
      throw new AppError('EMAIL_TAKEN', 'An account with this email already exists.');
    }

    const passwordHash = await hashPassword(input.password);
    let user: UserRow;
    try {
      user = await this.users.createLocal({
        email: input.email,
        passwordHash,
        displayName: input.displayName,
      });
    } catch (error) {
      // Concurrent registration with the same email loses the unique race.
      if (isUniqueViolation(error)) {
        throw new AppError('EMAIL_TAKEN', 'An account with this email already exists.');
      }
      throw error;
    }

    return this.sessionFor(user, options);
  }

  /**
   * Local login. Unknown email, missing password hash and wrong password all
   * answer the same generic `INVALID_CREDENTIALS` problem (no enumeration).
   * A successful login against a legacy scrypt hash upgrades it to Argon2id.
   */
  async login(
    input: LoginInput,
    options: RotateRefreshTokenOptions = {},
  ): Promise<SessionResponse> {
    const user = await this.users.findByEmail(input.email);
    const storedHash = user?.passwordHash ?? null;
    const verification = await verifyPassword(
      storedHash ?? (await timingDummyHash()),
      input.password,
    );

    if (user === null || storedHash === null || !verification.valid) {
      throw new AppError('INVALID_CREDENTIALS', INVALID_CREDENTIALS_DETAIL);
    }
    if (!user.isActive) {
      throw new AppError('ACCOUNT_DISABLED', 'This account has been deactivated.');
    }

    if (verification.legacy) {
      // Transparent upgrade: legacy D1 scrypt → Argon2id.
      await this.users.updatePasswordHash(user.id, await hashPassword(input.password));
    }

    return this.sessionFor(user, options);
  }

  /**
   * Google login. Existing `google_sub` → login. Matching local account by
   * email → `409 ACCOUNT_LINK_REQUIRED` (Google is NEVER auto-linked, to
   * prevent account takeover). Otherwise a new citizen is created with a
   * null password hash.
   */
  async loginWithGoogle(
    profile: GoogleProfile,
    options: RotateRefreshTokenOptions = {},
  ): Promise<GoogleLoginOutcome> {
    const bySub = await this.users.findByGoogleSub(profile.sub);
    if (bySub !== null) {
      if (!bySub.isActive) {
        throw new AppError('ACCOUNT_DISABLED', 'This account has been deactivated.');
      }
      return { status: 'login', session: await this.sessionFor(bySub, options) };
    }

    const byEmail = await this.users.findByEmail(profile.email);
    if (byEmail !== null) {
      throw new AppError(
        'ACCOUNT_LINK_REQUIRED',
        'An account with this email already exists. Sign in with your password to link Google.',
      );
    }

    const displayName = profile.name ?? profile.email.split('@')[0] ?? profile.email;
    const created = await this.users.createGoogle({
      sub: profile.sub,
      email: profile.email,
      displayName,
    });
    return { status: 'created', session: await this.sessionFor(created, options) };
  }

  /**
   * Rotates a refresh token: the old one becomes invalid and a fresh pair
   * (access + refresh, same family) is returned. Replay of an already-used
   * token revokes the entire family (`TOKEN_REUSED`); expired tokens answer
   * `SESSION_EXPIRED`; unknown tokens `INVALID_REFRESH_TOKEN`.
   */
  async refresh(
    rawRefreshToken: string,
    options: RotateRefreshTokenOptions = {},
  ): Promise<SessionResponse> {
    const rotated = await rotateRefreshToken(rawRefreshToken, options, {
      refreshTokens: this.refreshTokens,
      users: this.users,
    });
    const accessToken = await this.signAccess(rotated.user);
    return {
      accessToken,
      refreshToken: rotated.raw,
      expiresIn: ACCESS_TTL_SECONDS,
      user: toPublicUser(rotated.user),
    };
  }

  /**
   * Logout. With a refresh token in the body, revokes that token's family;
   * otherwise (bearer-authenticated) revokes every refresh token of the
   * user. Both paths are idempotent: unknown tokens are a no-op.
   */
  /** Privacy deletion: revoke every session and anonymize the user row. */
  async deleteAccount(userId: string): Promise<void> {
    await this.refreshTokens.revokeAllForUser(userId);
    const deleted = await this.users.deleteAccount(userId);
    if (!deleted) {
      throw new AppError('NOT_FOUND', 'The account no longer exists.');
    }
  }

  async logout(
    input: { readonly refreshToken?: string },
    auth?: { readonly userId: string },
  ): Promise<void> {
    if (input.refreshToken !== undefined) {
      const stored = await this.refreshTokens.findByHash(hashRefreshToken(input.refreshToken));
      if (stored !== null) {
        await this.refreshTokens.revokeFamily(stored.familyId);
      }
      return;
    }
    if (auth !== undefined) {
      await this.refreshTokens.revokeAllForUser(auth.userId);
    }
  }

  private async sessionFor(
    user: UserRow,
    options: RotateRefreshTokenOptions,
  ): Promise<SessionResponse> {
    const issued = await issueSessionTokens(user, options, {
      refreshTokens: this.refreshTokens,
      jwtSecret: this.jwtSecret,
    });
    return { ...issued, user: toPublicUser(user) };
  }

  private signAccess(user: UserRow): Promise<string> {
    return signAccessToken({ userId: user.id, role: user.role }, this.jwtSecret);
  }
}
