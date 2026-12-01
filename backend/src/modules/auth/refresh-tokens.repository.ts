import type { PoolClient } from 'pg';
import { getPool, query } from '../../db/pool.js';
import { AppError } from '../../lib/http-error.js';

/**
 * Refresh tokens data access (D2).
 *
 * Only SHA-256 hashes (`token_hash` bytea) are ever persisted — the plaintext
 * opaque token lives exclusively in the API response and on the client.
 * Rotation, reuse detection and family revocation are implemented here:
 *
 * - `rotate` runs inside a transaction with `SELECT ... FOR UPDATE` so two
 *   concurrent rotations of the same token cannot both succeed: the loser
 *   observes the token already revoked and triggers family revocation.
 * - `revokeFamily` kills every still-valid token of a rotation chain, which
 *   is the countermeasure when a revoked token is replayed.
 */
export interface RefreshTokenRow {
  readonly id: string;
  readonly userId: string;
  /** SHA-256 of the opaque token, as returned by PostgreSQL (bytea → Buffer). */
  readonly tokenHash: Buffer;
  readonly familyId: string;
  readonly expiresAt: Date;
  readonly revokedAt: Date | null;
  readonly replacedBy: string | null;
  readonly userAgent: string | null;
  readonly createdAt: Date;
}

export interface InsertRefreshTokenInput {
  readonly userId: string;
  readonly tokenHash: Buffer;
  readonly familyId: string;
  readonly expiresAt: Date;
  readonly userAgent?: string | null;
}

export interface RotateSuccessorInput {
  readonly tokenHash: Buffer;
  readonly expiresAt: Date;
  readonly userAgent?: string | null;
}

export interface RefreshTokensRepository {
  findByHash(tokenHash: Buffer): Promise<RefreshTokenRow | null>;
  /** Inserts the first token of a new family (or an explicitly created one). */
  insert(input: InsertRefreshTokenInput): Promise<RefreshTokenRow>;
  /** Revokes every still-valid token of the family. Returns rows affected. */
  revokeFamily(familyId: string): Promise<number>;
  /** Revokes every still-valid token of a user (server-wide logout). */
  revokeAllForUser(userId: string): Promise<number>;
  /**
   * Atomically marks `previous` revoked + replaced by a fresh successor token
   * in the same family. Throws `TOKEN_REUSED` if `previous` was concurrently
   * rotated or revoked (the whole family is revoked in that case).
   */
  rotate(previous: RefreshTokenRow, successor: RotateSuccessorInput): Promise<RefreshTokenRow>;
}

const TOKEN_COLUMNS = `id,
       user_id,
       token_hash,
       family_id,
       expires_at,
       revoked_at,
       replaced_by,
       user_agent,
       created_at`;

interface RawTokenRow {
  readonly id: string;
  readonly user_id: string;
  readonly token_hash: Buffer;
  readonly family_id: string;
  readonly expires_at: Date;
  readonly revoked_at: Date | null;
  readonly replaced_by: string | null;
  readonly user_agent: string | null;
  readonly created_at: Date;
}

function mapRow(row: RawTokenRow): RefreshTokenRow {
  return {
    id: row.id,
    userId: row.user_id,
    tokenHash: row.token_hash,
    familyId: row.family_id,
    expiresAt: row.expires_at,
    revokedAt: row.revoked_at,
    replacedBy: row.replaced_by,
    userAgent: row.user_agent,
    createdAt: row.created_at,
  };
}

async function withTransaction<T>(fn: (client: PoolClient) => Promise<T>): Promise<T> {
  const client = await getPool().connect();
  try {
    await client.query('BEGIN');
    try {
      const result = await fn(client);
      await client.query('COMMIT');
      return result;
    } catch (error) {
      await client.query('ROLLBACK');
      throw error;
    }
  } finally {
    client.release();
  }
}

export class PgRefreshTokensRepository implements RefreshTokensRepository {
  async findByHash(tokenHash: Buffer): Promise<RefreshTokenRow | null> {
    const result = await query<RawTokenRow>(
      `SELECT ${TOKEN_COLUMNS} FROM refresh_tokens WHERE token_hash = $1`,
      [tokenHash],
    );
    return result.rows[0] === undefined ? null : mapRow(result.rows[0]);
  }

  async insert(input: InsertRefreshTokenInput): Promise<RefreshTokenRow> {
    const result = await query<RawTokenRow>(
      `INSERT INTO refresh_tokens (user_id, token_hash, family_id, expires_at, user_agent)
       VALUES ($1, $2, $3, $4, $5)
       RETURNING ${TOKEN_COLUMNS}`,
      [input.userId, input.tokenHash, input.familyId, input.expiresAt, input.userAgent ?? null],
    );
    if (result.rows[0] === undefined) {
      throw new Error('insert refresh token returned no row');
    }
    return mapRow(result.rows[0]);
  }

  async revokeFamily(familyId: string): Promise<number> {
    const result = await query(
      `UPDATE refresh_tokens SET revoked_at = now()
       WHERE family_id = $1 AND revoked_at IS NULL`,
      [familyId],
    );
    return result.rowCount ?? 0;
  }

  async revokeAllForUser(userId: string): Promise<number> {
    const result = await query(
      `UPDATE refresh_tokens SET revoked_at = now()
       WHERE user_id = $1 AND revoked_at IS NULL`,
      [userId],
    );
    return result.rowCount ?? 0;
  }

  async rotate(
    previous: RefreshTokenRow,
    successor: RotateSuccessorInput,
  ): Promise<RefreshTokenRow> {
    return withTransaction(async (client) => {
      // Lock the row and re-read it: a concurrent request may have rotated or
      // revoked this token between the service-level check and now.
      const locked = await client.query<RawTokenRow>(
        `SELECT ${TOKEN_COLUMNS} FROM refresh_tokens WHERE id = $1 FOR UPDATE`,
        [previous.id],
      );
      const current = locked.rows[0];
      if (current === undefined) {
        throw new AppError('INVALID_REFRESH_TOKEN', 'The refresh token is invalid.');
      }
      if (current.revoked_at !== null) {
        await client.query(
          `UPDATE refresh_tokens SET revoked_at = now()
           WHERE family_id = $1 AND revoked_at IS NULL`,
          [previous.familyId],
        );
        throw new AppError(
          'TOKEN_REUSED',
          'This refresh token was already used. Every session in the family was revoked.',
        );
      }

      const inserted = await client.query<RawTokenRow>(
        `INSERT INTO refresh_tokens (user_id, token_hash, family_id, expires_at, user_agent)
         VALUES ($1, $2, $3, $4, $5)
         RETURNING ${TOKEN_COLUMNS}`,
        [
          current.user_id,
          successor.tokenHash,
          previous.familyId,
          successor.expiresAt,
          successor.userAgent ?? null,
        ],
      );
      const created = inserted.rows[0];
      if (created === undefined) {
        throw new Error('rotate refresh token returned no row');
      }

      await client.query(
        `UPDATE refresh_tokens SET revoked_at = now(), replaced_by = $2 WHERE id = $1`,
        [previous.id, created.id],
      );
      return mapRow(created);
    });
  }
}
