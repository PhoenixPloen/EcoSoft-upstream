import path from 'node:path';
import { fileURLToPath } from 'node:url';
import { loadConfig } from '../config/env.js';
import { closePool, getPool } from './pool.js';
import { closeS3Client } from './s3.js';
import { createLogger, silentLogger } from '../lib/logger.js';
import { createPriorityService } from '../modules/priority/priority.service.js';
import {
  activeReportIds,
  activeReportIdsByCategory,
  recomputeReportsInTx,
} from '../modules/priority/priority.repository.js';

/**
 * Recomputes active report priorities.
 *
 * Runbooks:
 *   npm run db:recompute                        # every active report, batches of 500
 *   npm run db:recompute -- --category=vidrio   # only that category (slug or id)
 *   npm run db:recompute -- --batch=100
 *
 * Use after changing PRIORITY_* weights or a category `type_weight`. The new
 * `PRIORITY_CONFIG_VERSION` is written into every recomputed breakdown, so the
 * municipal console can explain old vs. new scores.
 */
export interface RecomputeSummary {
  readonly recomputed: number;
  readonly batches: number;
}

export async function recomputeActiveReports(
  options: {
    categorySlug?: string;
    categoryId?: number;
    batchSize?: number;
    logger?: ReturnType<typeof createLogger>;
  } = {},
): Promise<RecomputeSummary> {
  const config = loadConfig();
  const logger = options.logger ?? (config.isTest ? silentLogger() : createLogger(config));
  const priority = createPriorityService(config.priority);
  const batchSize = options.batchSize ?? 500;

  let categoryId = options.categoryId;
  if (categoryId === undefined && options.categorySlug !== undefined) {
    const identifier = options.categorySlug;
    const result = await getPool().query<{ id: number }>(
      `SELECT id FROM categories WHERE slug = $1 OR id::text = $1`,
      [identifier],
    );
    const row = result.rows[0];
    if (row === undefined) {
      throw new Error(`Unknown category: ${identifier}`);
    }
    categoryId = row.id;
  }

  let afterId: string | null = null;
  let recomputed = 0;
  let batches = 0;

  for (;;) {
    const client = await getPool().connect();
    try {
      await client.query('BEGIN');
      const ids: string[] =
        categoryId === undefined
          ? await activeReportIds(client, afterId, batchSize)
          : await activeReportIdsByCategory(client, categoryId, afterId, batchSize);
      if (ids.length === 0) {
        await client.query('COMMIT');
        break;
      }
      const count = await recomputeReportsInTx(client, ids, priority);
      await client.query('COMMIT');
      recomputed += count;
      batches += 1;
      afterId = ids[ids.length - 1] ?? afterId;
      logger.info(
        { batch: batches, batchSize, recomputed, categoryId: categoryId ?? null },
        'priority recompute batch',
      );
    } catch (error) {
      await client.query('ROLLBACK');
      throw error;
    } finally {
      client.release();
    }
  }

  return { recomputed, batches };
}

function parseArgs(argv: readonly string[]): { category?: string; batchSize?: number } {
  let category: string | undefined;
  let batchSize: number | undefined;
  for (const arg of argv) {
    if (arg.startsWith('--category=')) category = arg.slice('--category='.length);
    if (arg.startsWith('--batch=')) {
      const value = Number(arg.slice('--batch='.length));
      if (!Number.isInteger(value) || value <= 0) {
        throw new Error('--batch must be a positive integer');
      }
      batchSize = value;
    }
  }
  return {
    ...(category === undefined ? {} : { category }),
    ...(batchSize === undefined ? {} : { batchSize }),
  };
}

function isMainModule(): boolean {
  const entry = process.argv[1];
  return entry !== undefined && path.resolve(entry) === fileURLToPath(import.meta.url);
}

if (isMainModule()) {
  const args = parseArgs(process.argv.slice(2));
  recomputeActiveReports({
    ...(args.category === undefined ? {} : { categorySlug: args.category }),
    ...(args.batchSize === undefined ? {} : { batchSize: args.batchSize }),
  })
    .then((summary) => {
      console.log(
        `Recompute complete: ${summary.recomputed} active report(s) in ${summary.batches} batch(es) ` +
          `(configVersion ${loadConfig().priority.configVersion}).`,
      );
    })
    .catch((error: unknown) => {
      console.error(error instanceof Error ? error.message : String(error));
      process.exitCode = 1;
    })
    .finally(() => {
      closeS3Client();
      void closePool();
    });
}
