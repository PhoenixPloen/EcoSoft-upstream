import type { PoolClient } from 'pg';
import { loadConfig } from '../../config/env.js';
import { getPool } from '../../db/pool.js';
import { createLogger, type Logger } from '../../lib/logger.js';
import { createPriorityService, type PriorityService } from './priority.service.js';
import {
  activeReportIds,
  activeReportIdsNearZone,
  recomputeClusterInTx,
  recomputeReportsInTx,
} from './priority.repository.js';

/**
 * priority_jobs worker.
 *
 * Started ONLY from `server.ts` (never from `createApp`) so hermetic tests and
 * request handlers have no background timers. Integration tests drain the queue
 * deterministically with `runPriorityJobsTick()`.
 *
 * Concurrency: `FOR UPDATE SKIP LOCKED` lets several replicas poll the same
 * table safely. Each job gets at most 3 attempts; failures keep the error text.
 */

export const MAX_JOB_ATTEMPTS = 3;
export const POLL_INTERVAL_MS = 2000;
const NIGHTLY_BATCH_SIZE = 500;

interface ClaimedJob {
  readonly id: string;
  readonly type: 'zone_recompute' | 'cluster_recompute' | 'nightly_recompute';
  readonly zoneId: string | null;
  readonly clusterId: string | null;
  readonly attempts: number;
}

interface WorkerDeps {
  readonly priority?: PriorityService;
  readonly logger?: Logger;
}

async function claimNextJob(client: PoolClient): Promise<ClaimedJob | null> {
  const result = await client.query<{
    id: string;
    type: ClaimedJob['type'];
    zone_id: string | null;
    cluster_id: string | null;
    attempts: number;
  }>(
    `SELECT id, type, zone_id, cluster_id, attempts
     FROM priority_jobs
     WHERE status = 'pending'
     ORDER BY created_at ASC, id ASC
     LIMIT 1
     FOR UPDATE SKIP LOCKED`,
  );
  const row = result.rows[0];
  if (row === undefined) return null;

  const updated = await client.query<{ attempts: number }>(
    `UPDATE priority_jobs
     SET status = 'running', started_at = now(), attempts = attempts + 1
     WHERE id = $1
     RETURNING attempts`,
    [row.id],
  );

  return {
    id: row.id,
    type: row.type,
    zoneId: row.zone_id,
    clusterId: row.cluster_id,
    attempts: updated.rows[0]?.attempts ?? row.attempts + 1,
  };
}

async function processJob(
  client: PoolClient,
  job: ClaimedJob,
  priority: PriorityService,
  influenceM: number,
): Promise<number> {
  switch (job.type) {
    case 'zone_recompute': {
      if (job.zoneId === null) return 0;
      const ids = await activeReportIdsNearZone(client, job.zoneId, influenceM);
      return recomputeReportsInTx(client, ids, priority);
    }
    case 'cluster_recompute': {
      if (job.clusterId === null) return 0;
      return recomputeClusterInTx(client, job.clusterId, priority);
    }
    case 'nightly_recompute': {
      let afterId: string | null = null;
      let recomputed = 0;
      for (;;) {
        const ids = await activeReportIds(client, afterId, NIGHTLY_BATCH_SIZE);
        if (ids.length === 0) return recomputed;
        recomputed += await recomputeReportsInTx(client, ids, priority);
        afterId = ids[ids.length - 1] ?? null;
      }
    }
    default:
      return 0;
  }
}

/**
 * Processes every currently pending job (bounded by `maxJobs`). Returns the
 * number of jobs completed. Exported for integration tests and runbooks.
 */
export async function runPriorityJobsTick(
  deps: WorkerDeps & { readonly maxJobs?: number } = {},
): Promise<number> {
  const config = loadConfig();
  const priority = deps.priority ?? createPriorityService(config.priority);
  const logger = deps.logger ?? createLogger(config);
  const maxJobs = deps.maxJobs ?? 100;
  let processed = 0;

  for (let index = 0; index < maxJobs; index += 1) {
    const client = await getPool().connect();
    let job: ClaimedJob | null = null;
    try {
      await client.query('BEGIN');
      job = await claimNextJob(client);
      await client.query(job === null ? 'ROLLBACK' : 'COMMIT');
    } catch (error) {
      await client.query('ROLLBACK').catch(() => undefined);
      client.release();
      throw error;
    }

    if (job === null) {
      client.release();
      break;
    }

    const startedAt = Date.now();
    try {
      await client.query('BEGIN');
      const affected = await processJob(client, job, priority, config.priority.zoneInfluenceM);
      await client.query(
        `UPDATE priority_jobs
         SET status = 'done', affected_count = $2, finished_at = now(), error = NULL
         WHERE id = $1`,
        [job.id, affected],
      );
      await client.query('COMMIT');
      processed += 1;
      logger.info(
        {
          jobId: job.id,
          jobType: job.type,
          zoneId: job.zoneId,
          clusterId: job.clusterId,
          affectedCount: affected,
          durationMs: Date.now() - startedAt,
        },
        'priority job completed',
      );
    } catch (error) {
      await client.query('ROLLBACK').catch(() => undefined);
      const message = error instanceof Error ? error.message : String(error);
      const finalFailure = job.attempts >= MAX_JOB_ATTEMPTS;
      await client
        .query(
          `UPDATE priority_jobs
           SET status = $2, error = $3, finished_at = CASE WHEN $2 = 'failed' THEN now() ELSE NULL END
           WHERE id = $1`,
          [job.id, finalFailure ? 'failed' : 'pending', message.slice(0, 2000)],
        )
        .catch(() => undefined);
      logger.error(
        {
          jobId: job.id,
          jobType: job.type,
          attempts: job.attempts,
          finalFailure,
          err: error,
          durationMs: Date.now() - startedAt,
        },
        'priority job failed',
      );
      processed += 1;
    } finally {
      client.release();
    }
  }

  return processed;
}

export interface PriorityWorker {
  stop(): void;
}

/**
 * Polls the queue every `intervalMs`. Safe to call multiple times per process
 * (each call returns its own handle); the server starts exactly one.
 */
export function startPriorityJobWorker(options: {
  readonly intervalMs?: number;
  readonly logger?: Logger;
  readonly priority?: PriorityService;
}): PriorityWorker {
  const intervalMs = options.intervalMs ?? POLL_INTERVAL_MS;
  const config = loadConfig();
  const logger = options.logger ?? createLogger(config);
  let stopped = false;
  let running = false;

  const tick = async (): Promise<void> => {
    if (stopped || running) return;
    running = true;
    try {
      await runPriorityJobsTick({
        logger,
        ...(options.priority ? { priority: options.priority } : {}),
      });
    } catch (error) {
      logger.error({ err: error }, 'priority job tick failed');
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
