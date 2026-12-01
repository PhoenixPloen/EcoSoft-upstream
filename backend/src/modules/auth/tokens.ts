import { createHash, randomBytes, randomUUID } from 'node:crypto';
import { AppError } from '../../lib/http-error.js';
import { ACCESS_TTL_SECONDS, REFRESH_TOKEN_BYTES, REFRESH_TTL_DAYS } from './auth-config.js';
import { signAccessToken } from './jwt.js';
import type { RefreshTokensRepository } from './refresh-tokens.repository.js';
import type { UserRow, UsersRepository } from './users.repository.js';

/**
 * Opaque refresh tokens and session issuance (D2).
 *
 * A refresh token is 32 random bytes, base64url-encoded. Only its SHA-256
 * hash is stored. Tokens rotate on every use within a family (`family_id`);
 * replaying a rotated token revokes the whole family (`TOKEN_REUSED`).
 */

export interface GeneratedRefreshToken {
  /** The plaintext token: only ever shown to the client, never stored. */
  readonly raw: string;
  /** SHA-256 digest of `raw` (what gets persisted). */
  readonly hash: Buffer;
}

export function hashRefreshToken(raw: string): Buffer {
  return createHash('sha256').update(raw, 'utf8').digest();
}

export function generateRefreshToken(): GeneratedRefreshToken {
  const raw = randomBytes(REFRESH_TOKEN_BYTES).toString('base64url');
  return { raw, hash: hashRefreshToken(raw) };
}

export function refreshExpiration(): Date {
  return new Date(Date.now() + REFRESH_TTL_DAYS * 24 * 60 * 60 * 1000);
}

export interface RotateRefreshTokenDeps {
  readonly refreshTokens: RefreshTokensRepository;
  readonly users: UsersRepository;
}

export interface RotateRefreshTokenOptions {
  readonly userAgent?: string | null;
}

export interface RotatedRefreshToken {
  /** New plaintext token for the client. */
  readonly raw: string;
  /** Row inserted for the new token (same `family_id` as the old one). */
  readonly row: RefreshTokenRowLike;
  readonly user: UserRow;
}

// Structural type to avoid a circular import with the repository module.
interface RefreshTokenRowLike {
  readonly id: string;
  readonly familyId: string;
  readonly expiresAt: Date;
}

/**
 * Rotates a refresh token inside a transaction:
 *
 * 1. unknown hash → `401 INVALID_REFRESH_TOKEN`
 * 2. already revoked (replayed) → revoke the whole family, `401 TOKEN_REUSED`
 * 3. expired → `401 SESSION_EXPIRED`
 * 4. valid → insert successor (same family, +30 days), revoke + link the old
 *    token via `replaced_by`, return the new raw token and the user.
 */
export async function rotateRefreshToken(
  rawToken: string,
  options: RotateRefreshTokenOptions,
  deps: RotateRefreshTokenDeps,
): Promise<RotatedRefreshToken> {
  const existing = await deps.refreshTokens.findByHash(hashRefreshToken(rawToken));
  if (existing === null) {
    throw new AppError('INVALID_REFRESH_TOKEN', 'The refresh token is invalid.');
  }

  if (existing.revokedAt !== null) {
    await deps.refreshTokens.revokeFamily(existing.familyId);
    throw new AppError(
      'TOKEN_REUSED',
      'This refresh token was already used. Every session in the family was revoked.',
    );
  }

  if (existing.expiresAt.getTime() <= Date.now()) {
    throw new AppError('SESSION_EXPIRED', 'The session has expired. Sign in again.');
  }

  const user = await deps.users.findById(existing.userId);
  if (user === null) {
    throw new AppError('INVALID_REFRESH_TOKEN', 'The refresh token is invalid.');
  }
  if (!user.isActive) {
    throw new AppError('ACCOUNT_DISABLED', 'This account has been deactivated.');
  }

  const next = generateRefreshToken();
  const row = await deps.refreshTokens.rotate(existing, {
    tokenHash: next.hash,
    expiresAt: refreshExpiration(),
    userAgent: options.userAgent ?? null,
  });

  return { raw: next.raw, row, user };
}

export interface SessionIssuanceDeps {
  readonly refreshTokens: RefreshTokensRepository;
  readonly jwtSecret: string;
}

export interface IssuedSession {
  readonly accessToken: string;
  readonly refreshToken: string;
  readonly expiresIn: number;
}

/** Signs an access token and starts a new refresh-token family for `user`. */
export async function issueSessionTokens(
  user: UserRow,
  options: RotateRefreshTokenOptions,
  deps: SessionIssuanceDeps,
): Promise<IssuedSession> {
  const accessToken = await signAccessToken({ userId: user.id, role: user.role }, deps.jwtSecret);
  const refreshToken = generateRefreshToken();
  await deps.refreshTokens.insert({
    userId: user.id,
    tokenHash: refreshToken.hash,
    familyId: randomUUID(),
    expiresAt: refreshExpiration(),
    userAgent: options.userAgent ?? null,
  });
  return { accessToken, refreshToken: refreshToken.raw, expiresIn: ACCESS_TTL_SECONDS };
}
