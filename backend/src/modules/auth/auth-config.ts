/**
 * Fixed JWT/session constants for D2 authentication. These are code-level
 * policy (not environment configuration) so every environment behaves
 * identically; only the signing secret comes from `JWT_SECRET`.
 *
 * Role values: the D1 schema uses the `user_role` enum with lowercase values.
 * `citizen` maps 1:1 to the plan document's `CIUDADANO` and `municipal` to
 * `ENTIDAD`. The lowercase values are used everywhere (JWT `role` claim, API
 * payloads, seeds).
 */

/** `iss` claim of every access token issued by this API. */
export const JWT_ISSUER = 'ecosoft';

/** `aud` claim of every access token issued by this API. */
export const JWT_AUDIENCE = 'ecosoft-android';

/** Access token lifetime: 15 minutes (also reported as `expiresIn`). */
export const ACCESS_TTL_SECONDS = 900;

/** Refresh token lifetime: 30 days, per rotation chain (family). */
export const REFRESH_TTL_DAYS = 30;

/** Accepted clock skew when verifying `exp`/`nbf` claims. */
export const CLOCK_TOLERANCE_SECONDS = 60;

/** Refresh token raw material: 32 random bytes, base64url-encoded (43 chars). */
export const REFRESH_TOKEN_BYTES = 32;
