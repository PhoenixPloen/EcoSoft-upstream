import path from 'node:path';
import { fileURLToPath } from 'node:url';
import { Client, escapeIdentifier } from 'pg';
import { loadConfig } from '../config/env.js';
import { parseDatabaseTarget } from './database-url.js';

/**
 * Creates the target database by connecting to the maintenance database
 * (`postgres`) derived from DATABASE_URL. Running it when the database already
 * exists is a no-op.
 */
export async function createDatabase(databaseUrl: string): Promise<'created' | 'exists'> {
  const { adminUrl, database } = parseDatabaseTarget(databaseUrl);
  const client = new Client({ connectionString: adminUrl, application_name: 'ecosoft-db-create' });

  await client.connect();
  try {
    const existing = await client.query('SELECT 1 FROM pg_database WHERE datname = $1', [database]);
    if (existing.rowCount !== null && existing.rowCount > 0) {
      return 'exists';
    }
    // Identifiers cannot be parameterized; escapeIdentifier quotes them safely.
    await client.query(`CREATE DATABASE ${escapeIdentifier(database)}`);
    return 'created';
  } finally {
    await client.end();
  }
}

function isMainModule(): boolean {
  const entry = process.argv[1];
  return entry !== undefined && path.resolve(entry) === fileURLToPath(import.meta.url);
}

if (isMainModule()) {
  createDatabase(loadConfig().databaseUrl)
    .then((result) => {
      console.log(
        result === 'created' ? 'Database created.' : 'Database already exists; nothing to do.',
      );
    })
    .catch((error: unknown) => {
      console.error(error instanceof Error ? error.message : String(error));
      process.exitCode = 1;
    });
}
