import path from 'node:path';
import { fileURLToPath } from 'node:url';
import { Client, escapeIdentifier } from 'pg';
import { loadConfig } from '../config/env.js';
import { parseDatabaseTarget } from './database-url.js';
import { runMigrations } from './migrate.js';
import { closePool } from './pool.js';
import { seedDatabase } from './seed.js';

/**
 * DESTRUCTIVE: drops the configured database, recreates it, then runs every
 * migration and the seed. Refuses to run against NODE_ENV=production unless
 * `--force` is passed. Local development and CI only.
 */
export async function resetDatabase(): Promise<void> {
  const config = loadConfig();
  if (config.isProduction && !process.argv.includes('--force')) {
    throw new Error('Refusing to reset a production database without --force.');
  }

  const { adminUrl, database } = parseDatabaseTarget(config.databaseUrl);

  // Release any pooled connections owned by this process before dropping.
  await closePool();

  const admin = new Client({ connectionString: adminUrl, application_name: 'ecosoft-db-reset' });
  await admin.connect();
  try {
    await admin.query(
      `SELECT pg_terminate_backend(pid)
         FROM pg_stat_activity
        WHERE datname = $1
          AND pid <> pg_backend_pid()`,
      [database],
    );
    await admin.query(`DROP DATABASE IF EXISTS ${escapeIdentifier(database)}`);
    await admin.query(`CREATE DATABASE ${escapeIdentifier(database)}`);
  } finally {
    await admin.end();
  }

  console.log(`Database "${database}" recreated.`);
  await runMigrations();
  const summary = await seedDatabase();
  console.log(
    `Reset complete: ${summary.wasteStreams} streams, ${summary.categories} categories, ` +
      `${summary.usersCreated} user(s) created, ` +
      `${summary.demoZonesCreated} demo zone(s) and ${summary.demoReportsCreated} demo report(s).`,
  );
}

function isMainModule(): boolean {
  const entry = process.argv[1];
  return entry !== undefined && path.resolve(entry) === fileURLToPath(import.meta.url);
}

if (isMainModule()) {
  resetDatabase()
    .catch((error: unknown) => {
      console.error(error instanceof Error ? error.message : String(error));
      process.exitCode = 1;
    })
    .finally(() => {
      void closePool();
    });
}
