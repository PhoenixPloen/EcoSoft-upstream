import { createHash } from 'node:crypto';
import { readFile, readdir } from 'node:fs/promises';
import path from 'node:path';
import { fileURLToPath } from 'node:url';
import type { PoolClient } from 'pg';
import { closePool, getPool } from './pool.js';

const MIGRATIONS_DIR = fileURLToPath(new URL('../../migrations/', import.meta.url));
const MIGRATION_FILE_PATTERN = /^\d{3,}_[a-z0-9_]+\.sql$/i;
const ADVISORY_LOCK_KEY = 'ecosoft:schema_migrations';

interface MigrationFile {
  readonly version: string;
  readonly filePath: string;
  readonly checksum: string;
}

interface AppliedMigration {
  readonly version: string;
  readonly checksum: string;
}

/**
 * Applies pending SQL migrations in filename order.
 *
 * Every migration runs inside its own transaction and is recorded in
 * `schema_migrations` with a SHA-256 checksum. Applied migrations are
 * immutable: changing a file after it ran is refused instead of silently
 * drifting from the deployed database.
 *
 * @returns the versions applied by this invocation (empty when up to date).
 */
export async function runMigrations(): Promise<string[]> {
  const migrations = await loadMigrationFiles();
  const pool = getPool();
  const client = await pool.connect();

  try {
    await client.query('SELECT pg_advisory_lock(hashtext($1))', [ADVISORY_LOCK_KEY]);
    try {
      await ensureMigrationsTable(client);
      const applied = await loadAppliedMigrations(client);
      const appliedByVersion = new Map(applied.map((row) => [row.version, row.checksum]));

      const pending: MigrationFile[] = [];
      for (const migration of migrations) {
        const previousChecksum = appliedByVersion.get(migration.version);
        if (previousChecksum === undefined) {
          pending.push(migration);
          continue;
        }
        if (previousChecksum !== migration.checksum) {
          throw new Error(
            [
              `Migration ${migration.version} changed after it was applied.`,
              `  expected checksum: ${previousChecksum}`,
              `  current checksum:  ${migration.checksum}`,
              'Migrations are immutable. Add a new migration file instead of editing an applied one,',
              'or recreate the local database with `npm run db:reset` (destructive).',
            ].join('\n'),
          );
        }
      }

      if (pending.length === 0) {
        console.log(`Database is up to date (${migrations.length} migration(s) applied).`);
        return [];
      }

      const appliedNow: string[] = [];
      for (const migration of pending) {
        console.log(`Applying ${migration.version}...`);
        await applyMigration(client, migration);
        appliedNow.push(migration.version);
      }
      console.log(`Applied ${appliedNow.length} migration(s).`);
      return appliedNow;
    } finally {
      await client.query('SELECT pg_advisory_unlock(hashtext($1))', [ADVISORY_LOCK_KEY]);
    }
  } finally {
    client.release();
  }
}

async function ensureMigrationsTable(client: PoolClient): Promise<void> {
  await client.query(`
    CREATE TABLE IF NOT EXISTS schema_migrations (
      version text PRIMARY KEY,
      checksum text NOT NULL,
      applied_at timestamptz NOT NULL DEFAULT now()
    )
  `);
}

async function loadAppliedMigrations(client: PoolClient): Promise<AppliedMigration[]> {
  const result = await client.query<AppliedMigration>(
    'SELECT version, checksum FROM schema_migrations ORDER BY version',
  );
  return result.rows;
}

async function applyMigration(client: PoolClient, migration: MigrationFile): Promise<void> {
  const sql = await readFile(migration.filePath, 'utf8');
  await client.query('BEGIN');
  try {
    await client.query(sql);
    await client.query('INSERT INTO schema_migrations (version, checksum) VALUES ($1, $2)', [
      migration.version,
      migration.checksum,
    ]);
    await client.query('COMMIT');
  } catch (error) {
    await client.query('ROLLBACK');
    throw new Error(`Migration ${migration.version} failed`, { cause: error });
  }
}

async function loadMigrationFiles(): Promise<MigrationFile[]> {
  const entries = await readdir(MIGRATIONS_DIR, { withFileTypes: true });
  const names = entries
    .filter((entry) => entry.isFile() && MIGRATION_FILE_PATTERN.test(entry.name))
    .map((entry) => entry.name)
    .sort((left, right) => left.localeCompare(right, 'en'));

  if (names.length === 0) {
    throw new Error(`No migration files found in ${MIGRATIONS_DIR}`);
  }

  const migrations: MigrationFile[] = [];
  for (const name of names) {
    const filePath = path.join(MIGRATIONS_DIR, name);
    const contents = await readFile(filePath);
    migrations.push({
      version: name,
      filePath,
      checksum: createHash('sha256').update(contents).digest('hex'),
    });
  }
  return migrations;
}

function isMainModule(): boolean {
  const entry = process.argv[1];
  return entry !== undefined && path.resolve(entry) === fileURLToPath(import.meta.url);
}

if (isMainModule()) {
  runMigrations()
    .catch((error: unknown) => {
      console.error(error instanceof Error ? error.message : String(error));
      process.exitCode = 1;
    })
    .finally(() => {
      void closePool();
    });
}
