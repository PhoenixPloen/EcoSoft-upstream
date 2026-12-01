import path from 'node:path';
import { fileURLToPath } from 'node:url';
import { hashPassword } from '../modules/auth/password.js';
import { closePool, getPool } from './pool.js';

/**
 * Rotates the password of an existing account (demo accounts in production).
 * Usage: npm run db:set-password -- <email> <new-password>
 * Or set SET_PASSWORD_EMAIL / SET_PASSWORD_VALUE.
 */
async function main(): Promise<void> {
  const [emailArg, passwordArg] = process.argv.slice(2);
  const email = (emailArg ?? process.env.SET_PASSWORD_EMAIL ?? '').trim().toLowerCase();
  const password = passwordArg ?? process.env.SET_PASSWORD_VALUE ?? '';
  if (email === '' || password.length < 8) {
    throw new Error('Usage: npm run db:set-password -- <email> <password (>=8 chars)>');
  }
  const hash = await hashPassword(password);
  const result = await getPool().query(
    `UPDATE users SET password_hash = $2, is_active = true, updated_at = now()
      WHERE email = $1`,
    [email, hash],
  );
  if ((result.rowCount ?? 0) === 0) {
    throw new Error(`No account found for ${email}`);
  }
  console.log(`Password updated for ${email}.`);
}

function isMainModule(): boolean {
  const entry = process.argv[1];
  return entry !== undefined && path.resolve(entry) === fileURLToPath(import.meta.url);
}

if (isMainModule()) {
  main()
    .catch((error: unknown) => {
      console.error(error instanceof Error ? error.message : String(error));
      process.exitCode = 1;
    })
    .finally(() => {
      void closePool();
    });
}
