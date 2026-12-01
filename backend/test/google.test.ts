import { SignJWT, createLocalJWKSet, exportJWK, generateKeyPair } from 'jose';
import { describe, expect, it } from 'vitest';
import { JoseGoogleIdTokenVerifier } from '../src/modules/auth/google.js';

/**
 * Hermetic tests for the Google ID token verifier: a local ES256 JWKS stands
 * in for Google's remote one, so no network is touched.
 */
const WEB_CLIENT_ID = 'test-google-web-client-id';

type GeneratedKeyPair = Awaited<ReturnType<typeof generateKeyPair>>;

async function buildVerifier() {
  const { publicKey, privateKey } = await generateKeyPair('ES256');
  const jwks = createLocalJWKSet({ keys: [await exportJWK(publicKey)] });
  const verifier = new JoseGoogleIdTokenVerifier(WEB_CLIENT_ID, { jwks });
  return { verifier, privateKey };
}

function signIdToken(
  privateKey: GeneratedKeyPair['privateKey'],
  claims: Record<string, unknown>,
  overrides: { issuer?: string; audience?: string; expiresIn?: string | number } = {},
): Promise<string> {
  const builder = new SignJWT(claims)
    .setProtectedHeader({ alg: 'ES256' })
    .setIssuer(overrides.issuer ?? 'https://accounts.google.com')
    .setAudience(overrides.audience ?? WEB_CLIENT_ID)
    .setIssuedAt();
  if (overrides.expiresIn !== undefined) {
    builder.setExpirationTime(overrides.expiresIn);
  } else {
    builder.setExpirationTime('5m');
  }
  return builder.sign(privateKey);
}

describe('JoseGoogleIdTokenVerifier', () => {
  it('accepts a valid token and maps the profile', async () => {
    const { verifier, privateKey } = await buildVerifier();
    const idToken = await signIdToken(privateKey, {
      sub: 'google-sub-1',
      email: 'g@example.com',
      email_verified: true,
      name: 'Goo Gle',
    });

    expect(await verifier.verify(idToken)).toEqual({
      sub: 'google-sub-1',
      email: 'g@example.com',
      emailVerified: true,
      name: 'Goo Gle',
    });
  });

  it('accepts both issuer spellings and the string "true" for email_verified', async () => {
    const { verifier, privateKey } = await buildVerifier();
    const idToken = await signIdToken(
      privateKey,
      { sub: 's', email: 'g@example.com', email_verified: 'true' },
      { issuer: 'accounts.google.com' },
    );
    expect((await verifier.verify(idToken)).emailVerified).toBe(true);
  });

  it('rejects an unverified email with EMAIL_NOT_VERIFIED', async () => {
    const { verifier, privateKey } = await buildVerifier();
    const idToken = await signIdToken(privateKey, {
      sub: 's',
      email: 'g@example.com',
      email_verified: false,
    });
    await expect(verifier.verify(idToken)).rejects.toMatchObject({
      code: 'EMAIL_NOT_VERIFIED',
      status: 401,
    });
  });

  it('rejects a wrong audience with INVALID_GOOGLE_TOKEN', async () => {
    const { verifier, privateKey } = await buildVerifier();
    const idToken = await signIdToken(
      privateKey,
      { sub: 's', email: 'g@example.com', email_verified: true },
      { audience: 'android-client-id' },
    );
    await expect(verifier.verify(idToken)).rejects.toMatchObject({
      code: 'INVALID_GOOGLE_TOKEN',
      status: 401,
    });
  });

  it('rejects a wrong issuer with INVALID_GOOGLE_TOKEN', async () => {
    const { verifier, privateKey } = await buildVerifier();
    const idToken = await signIdToken(
      privateKey,
      { sub: 's', email: 'g@example.com', email_verified: true },
      { issuer: 'https://evil.example' },
    );
    await expect(verifier.verify(idToken)).rejects.toMatchObject({ code: 'INVALID_GOOGLE_TOKEN' });
  });

  it('rejects an expired token with INVALID_GOOGLE_TOKEN', async () => {
    const { verifier, privateKey } = await buildVerifier();
    const idToken = await signIdToken(
      privateKey,
      { sub: 's', email: 'g@example.com', email_verified: true },
      { expiresIn: -120 },
    );
    await expect(verifier.verify(idToken)).rejects.toMatchObject({ code: 'INVALID_GOOGLE_TOKEN' });
  });

  it('rejects a token with a missing email or sub', async () => {
    const { verifier, privateKey } = await buildVerifier();
    const noEmail = await signIdToken(privateKey, { sub: 's', email_verified: true });
    await expect(verifier.verify(noEmail)).rejects.toMatchObject({ code: 'INVALID_GOOGLE_TOKEN' });
  });

  it('rejects garbage input without throwing', async () => {
    const { verifier } = await buildVerifier();
    await expect(verifier.verify('garbage')).rejects.toMatchObject({
      code: 'INVALID_GOOGLE_TOKEN',
    });
  });

  it('answers the fixed not-configured problem when no client ID is set', async () => {
    const { privateKey } = await buildVerifier();
    const unconfigured = new JoseGoogleIdTokenVerifier('');
    const idToken = await signIdToken(privateKey, {
      sub: 's',
      email: 'g@example.com',
      email_verified: true,
    });
    await expect(unconfigured.verify(idToken)).rejects.toMatchObject({
      code: 'INTERNAL',
      message: 'Google sign-in is not configured on the server',
    });
  });
});
