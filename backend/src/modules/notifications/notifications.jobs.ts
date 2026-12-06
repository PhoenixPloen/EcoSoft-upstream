import type { PoolClient } from 'pg';
import { loadConfig } from '../../config/env.js';
import { getPool } from '../../db/pool.js';
import { createLogger, type Logger } from '../../lib/logger.js';
import {
  PERMANENT_TOKEN_CODES,
  createFirebaseSender,
  type FcmMessage,
  type FcmSender,
} from './fcm.sender.js';

/**
 * notification_outbox worker.
 *
 * Started ONLY from `server.ts` (never from `createApp`) so hermetic tests and
 * request handlers have no background timers. The tick is exported for
 * deterministic integration tests, mirroring `priority.jobs.ts`.
 *
 * Semantics: claiming leases the row (attempts+1 and `next_attempt_at` moved
 * forward). A crash after the lease expires simply retries later; push failure
 * never affects the status change that created the notification.
 */

export const MAX_ATTEMPTS = 5;
export const CLAIM_BATCH_SIZE = 50;
export const POLL_INTERVAL_MS = 5000;
export const LEASE_SECONDS = 600;
const BACKOFF_SECONDS = [30, 60, 300, 900] as const;
const SENT_RETENTION_DAYS = 30;

interface ClaimedOutboxRow {
  readonly id: number;
  readonly notificationId: string;
  readonly attempts: number;
  readonly userId: string;
  readonly type: string;
  readonly title: string;
  readonly body: string;
  readonly reportId: string | null;
  readonly data: Record<string, unknown>;
}

export interface NotificationWorkerDeps {
  readonly logger?: Logger;
  readonly sender?: FcmSender | null;
}

export interface OutboxTickDeps extends NotificationWorkerDeps {
  readonly maxBatch?: number;
}

/** Backoff before attempt N+1 after `attempts` failures. `null` = give up. */
export function backoffSeconds(attempts: number): number | null {
  if (attempts >= MAX_ATTEMPTS) return null;
  return BACKOFF_SECONDS[Math.min(attempts, BACKOFF_SECONDS.length) - 1] ?? null;
}

async function claimBatch(client: PoolClient, maxBatch: number): Promise<ClaimedOutboxRow[]> {
  const result = await client.query<{
    id: number;
    notification_id: string;
    attempts: number;
    user_id: string;
    type: string;
    title: string;
    body: string;
    report_id: string | null;
    data: Record<string, unknown>;
  }>(
    `WITH claimed AS (
       SELECT o.id, n.user_id, n.type, n.title, n.body, n.report_id, n.data
       FROM notification_outbox o
       JOIN notifications n ON n.id = o.notification_id
       WHERE o.status = 'pending' AND o.next_attempt_at <= now()
       ORDER BY o.next_attempt_at ASC, o.id ASC
       LIMIT $1
       FOR UPDATE OF o SKIP LOCKED
     )
     UPDATE notification_outbox o
     SET attempts = o.attempts + 1,
         next_attempt_at = now() + make_interval(secs => $2)
     FROM claimed c
     WHERE o.id = c.id
     RETURNING o.id, o.notification_id, o.attempts, c.user_id, c.type, c.title,
               c.body, c.report_id, c.data`,
    [maxBatch, LEASE_SECONDS],
  );
  return result.rows.map((row) => ({
    id: row.id,
    notificationId: row.notification_id,
    attempts: row.attempts,
    userId: row.user_id,
    type: row.type,
    title: row.title,
    body: row.body,
    reportId: row.report_id,
    data: row.data,
  }));
}

async function activeTokens(
  client: PoolClient,
  userId: string,
): Promise<ReadonlyArray<{ id: string; token: string }>> {
  const result = await client.query<{ id: string; fcm_token: string }>(
    `SELECT id, fcm_token FROM device_tokens
     WHERE user_id = $1 AND is_active = true
     ORDER BY created_at ASC`,
    [userId],
  );
  return result.rows.map((row) => ({ id: row.id, token: row.fcm_token }));
}

async function deactivateToken(tokenId: string): Promise<void> {
  await getPool()
    .query(`UPDATE device_tokens SET is_active = false WHERE id = $1`, [tokenId])
    .catch(() => undefined);
}

async function finish(
  outboxId: number,
  status: 'sent' | 'failed' | 'pending',
  error: string | null,
  nextAttemptAt?: Date,
): Promise<void> {
  await getPool()
    .query(
      `UPDATE notification_outbox
       SET status = $2,
           error = $3,
           sent_at = CASE WHEN $2 = 'sent' THEN now() ELSE sent_at END,
           next_attempt_at = COALESCE($4, next_attempt_at)
       WHERE id = $1`,
      [outboxId, status, error, nextAttemptAt ?? null],
    )
    .catch(() => undefined);
}

function messageFor(row: ClaimedOutboxRow, token: string): FcmMessage {
  const data: Record<string, string> = {
    type: typeof row.data.type === 'string' ? row.data.type : 'report_status',
  };
  if (row.reportId !== null) data.reportId = row.reportId;
  if (typeof row.data.status === 'string') data.status = row.data.status;
  return {
    token,
    title: row.title,
    body: row.body,
    data,
    channelId: 'report_status',
    clickAction: 'OPEN_REPORT',
    ...(row.reportId === null ? {} : { link: `ecosoft://reports/${row.reportId}` }),
  };
}

async function deliver(row: ClaimedOutboxRow, sender: FcmSender, logger: Logger): Promise<void> {
  const tokens = await getPool()
    .connect()
    .then(async (client) => {
      try {
        return await activeTokens(client, row.userId);
      } finally {
        client.release();
      }
    });

  if (tokens.length === 0) {
    // Nothing to push: the in-app inbox already has the notification.
    await finish(row.id, 'sent', 'no_active_tokens');
    return;
  }

  let anyOk = false;
  let retryableError: string | null = null;
  let permanentError: string | null = null;

  for (const device of tokens) {
    const result = await sender.send(messageFor(row, device.token));
    if (result.ok) {
      anyOk = true;
      continue;
    }
    const code = result.code ?? 'RETRYABLE';
    const detail = `${code}: ${result.message ?? 'FCM send failed'}`;
    if (PERMANENT_TOKEN_CODES.has(code)) {
      permanentError = permanentError ?? detail;
      await deactivateToken(device.id);
      logger.warn({ outboxId: row.id, code }, 'fcm token deactivated');
      continue;
    }
    retryableError = retryableError ?? detail;
  }

  if (anyOk) {
    await finish(row.id, 'sent', permanentError ?? retryableError);
    return;
  }
  if (permanentError !== null) {
    await finish(row.id, 'failed', permanentError);
    return;
  }

  const backoff = backoffSeconds(row.attempts);
  if (backoff === null) {
    await finish(row.id, 'failed', retryableError ?? 'fcm send failed');
    return;
  }
  await finish(
    row.id,
    'pending',
    retryableError ?? 'fcm send failed',
    new Date(Date.now() + backoff * 1000),
  );
}

/**
 * Processes one bounded batch of due outbox rows. Returns the number of rows
 * handled (including rows drained as `failed` when push is disabled).
 */
export async function runNotificationJobsTick(deps: OutboxTickDeps = {}): Promise<number> {
  const config = loadConfig();
  const logger = deps.logger ?? createLogger(config);
  const sender =
    deps.sender !== undefined
      ? deps.sender
      : config.pushDisabled || config.firebaseServiceAccountJson === ''
        ? null
        : createFirebaseSender(config.firebaseServiceAccountJson, logger);
  const maxBatch = deps.maxBatch ?? CLAIM_BATCH_SIZE;
  let processed = 0;

  const client = await getPool().connect();
  let claimed: ClaimedOutboxRow[];
  try {
    await client.query('BEGIN');
    claimed = await claimBatch(client, maxBatch);
    await client.query('COMMIT');
  } catch (error) {
    await client.query('ROLLBACK').catch(() => undefined);
    client.release();
    throw error;
  }
  client.release();

  for (const row of claimed) {
    try {
      if (sender === null) {
        await finish(row.id, 'failed', 'push_disabled');
      } else {
        await deliver(row, sender, logger);
      }
      logger.info(
        {
          outboxId: row.id,
          notificationId: row.notificationId,
          attempts: row.attempts,
          pushDisabled: sender === null,
        },
        'notification outbox row processed',
      );
    } catch (error) {
      logger.error({ outboxId: row.id, err: error }, 'notification delivery crashed');
      const backoff = backoffSeconds(row.attempts);
      await finish(
        row.id,
        backoff === null ? 'failed' : 'pending',
        error instanceof Error ? error.message.slice(0, 2000) : String(error).slice(0, 2000),
        backoff === null ? undefined : new Date(Date.now() + backoff * 1000),
      );
    }
    processed += 1;
  }

  return processed;
}

/**
 * Removes outbox rows that were sent more than `SENT_RETENTION_DAYS` ago.
 * Called at most once per hour from the worker loop.
 */
export async function cleanupSentOutbox(): Promise<number> {
  const result = await getPool().query(
    `DELETE FROM notification_outbox
     WHERE status = 'sent' AND sent_at < now() - make_interval(days => $1)
     RETURNING id`,
    [SENT_RETENTION_DAYS],
  );
  return result.rowCount ?? 0;
}

export interface NotificationWorker {
  stop(): void;
}

export function startNotificationJobWorker(
  options: NotificationWorkerDeps & {
    readonly intervalMs?: number;
  },
): NotificationWorker {
  const intervalMs = options.intervalMs ?? POLL_INTERVAL_MS;
  const config = loadConfig();
  const logger = options.logger ?? createLogger(config);
  let stopped = false;
  let running = false;
  let lastCleanupAt = 0;

  const tick = async (): Promise<void> => {
    if (stopped || running) return;
    running = true;
    try {
      const processed = await runNotificationJobsTick({ logger, sender: options.sender });
      if (processed > 0) {
        logger.info({ processed }, 'notification outbox tick');
      }
      if (Date.now() - lastCleanupAt > 60 * 60 * 1000) {
        lastCleanupAt = Date.now();
        const removed = await cleanupSentOutbox().catch(() => 0);
        if (removed > 0) logger.info({ removed }, 'notification outbox cleanup');
      }
    } catch (error) {
      logger.error({ err: error }, 'notification outbox tick failed');
    } finally {
      running = false;
    }
  };

  const timer = setInterval(() => {
    void tick();
  }, intervalMs);

  return {
    stop() {
      stopped = true;
      clearInterval(timer);
    },
  };
}
