import { Pool, type QueryResult, type QueryResultRow } from 'pg';
import { loadConfig } from '../config/env.js';
import { errorMessage, type ComponentCheck } from '../lib/health.js';

let pool: Pool | undefined;

/** Lazily creates the shared connection pool from the validated config. */
export function getPool(): Pool {
  if (pool === undefined) {
    const config = loadConfig();
    pool = new Pool({
      connectionString: config.databaseUrl,
      max: 10,
      idleTimeoutMillis: 30_000,
      connectionTimeoutMillis: 5_000,
      application_name: 'ecosoft-api',
    });
    pool.on('error', (error) => {
      process.stderr.write(`[db] idle client error: ${errorMessage(error)}\n`);
    });
  }
  return pool;
}

/** Parameterized query helper. */
export function query<T extends QueryResultRow = QueryResultRow>(
  text: string,
  params: unknown[] = [],
): Promise<QueryResult<T>> {
  return getPool().query<T>(text, params);
}

/** Probe used by `/readyz`; never throws. */
export async function checkDatabase(): Promise<ComponentCheck> {
  const startedAt = Date.now();
  try {
    await getPool().query('SELECT 1');
    return { ok: true, latencyMs: Date.now() - startedAt };
  } catch (error) {
    return {
      ok: false,
      latencyMs: Date.now() - startedAt,
      error: errorMessage(error),
    };
  }
}

/** Closes the shared pool; safe to call multiple times. */
export async function closePool(): Promise<void> {
  const current = pool;
  pool = undefined;
  if (current !== undefined) {
    await current.end();
  }
}
