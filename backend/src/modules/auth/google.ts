import { createRemoteJWKSet, jwtVerify, type JWTPayload, type JWTVerifyGetKey } from 'jose';
import { AppError } from '../../lib/http-error.js';
import { CLOCK_TOLERANCE_SECONDS } from './auth-config.js';

/**
 * Google ID token verification (D2).
 *
 * The default implementation validates the JWS signature against Google's
 * remote JWKS, plus `iss`, `aud` (the OAuth *Web* client ID configured in
 * `GOOGLE_WEB_CLIENT_ID`) and `exp` with 60 s of tolerance. The Android app
 * obtains the token with Credential Manager using its own Android client ID;
 * the backend always checks the Web client ID audience.
 *
 * `GoogleIdTokenVerifier` is an interface so tests inject fakes (or a local
 * JWKS) and CI never talks to Google.
 */
export interface GoogleProfile {
  /** Google account identifier (`sub` claim) — stable, never reused. */
  readonly sub: string;
  readonly email: string;
  readonly emailVerified: boolean;
  readonly name?: string;
}

export interface GoogleIdTokenVerifier {
  verify(idToken: string): Promise<GoogleProfile>;
}

const GOOGLE_ISSUERS = ['accounts.google.com', 'https://accounts.google.com'];
const GOOGLE_JWKS_URL = 'https://www.googleapis.com/oauth2/v3/certs';
const NOT_CONFIGURED_DETAIL = 'Google sign-in is not configured on the server';
const INVALID_TOKEN_DETAIL = 'The Google ID token is invalid or expired.';

export interface JoseGoogleVerifierOptions {
  /**
   * Optional key store override (defaults to Google's remote JWKS). Tests
   * inject a local JWKS to sign and verify tokens without network access.
   */
  readonly jwks?: JWTVerifyGetKey;
}

export class JoseGoogleIdTokenVerifier implements GoogleIdTokenVerifier {
  private readonly keyStore: JWTVerifyGetKey;
  private readonly audience: string;

  constructor(audience: string, options: JoseGoogleVerifierOptions = {}) {
    this.audience = audience;
    this.keyStore = options.jwks ?? createRemoteJWKSet(new URL(GOOGLE_JWKS_URL));
  }

  async verify(idToken: string): Promise<GoogleProfile> {
    if (this.audience === '') {
      throw new AppError('INTERNAL', NOT_CONFIGURED_DETAIL);
    }

    let payload: JWTPayload;
    try {
      ({ payload } = await jwtVerify(idToken, this.keyStore, {
        issuer: GOOGLE_ISSUERS,
        audience: this.audience,
        clockTolerance: CLOCK_TOLERANCE_SECONDS,
      }));
    } catch {
      throw new AppError('INVALID_GOOGLE_TOKEN', INVALID_TOKEN_DETAIL);
    }

    const { sub, email, email_verified: emailVerified, name } = payload;
    if (typeof sub !== 'string' || sub === '' || typeof email !== 'string' || email === '') {
      throw new AppError('INVALID_GOOGLE_TOKEN', INVALID_TOKEN_DETAIL);
    }
    // `email_verified` is a boolean in practice but arrives as the string
    // "true" from some legacy clients; accept both.
    const verified = emailVerified === true || emailVerified === 'true';
    if (!verified) {
      throw new AppError('EMAIL_NOT_VERIFIED', 'The Google account email is not verified.');
    }

    return {
      sub,
      email,
      emailVerified: true,
      ...(typeof name === 'string' && name !== '' ? { name } : {}),
    };
  }
}
