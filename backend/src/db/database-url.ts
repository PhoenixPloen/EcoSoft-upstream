export interface DatabaseTarget {
  /** Connection URL pointing at the maintenance database (`postgres`). */
  readonly adminUrl: string;
  /** Name of the application database. */
  readonly database: string;
}

const ADMIN_DATABASE = 'postgres';

/**
 * Derives the maintenance connection URL and the target database name from a
 * `DATABASE_URL`, keeping credentials and query parameters intact.
 */
export function parseDatabaseTarget(databaseUrl: string): DatabaseTarget {
  let parsed: URL;
  try {
    parsed = new URL(databaseUrl);
  } catch {
    throw new Error('DATABASE_URL is not a valid URL');
  }

  const database = decodeURIComponent(parsed.pathname.replace(/^\//, ''));
  if (database.length === 0) {
    throw new Error('DATABASE_URL must include a database name, for example /ecosoft');
  }

  parsed.pathname = `/${ADMIN_DATABASE}`;
  return { adminUrl: parsed.toString(), database };
}
