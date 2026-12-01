import path from 'node:path';
import { fileURLToPath } from 'node:url';
import { closePool, getPool } from './pool.js';
import { closeS3Client } from './s3.js';
import { createStorageService } from '../modules/reports/storage.service.js';
import { REPORT_KEY_PREFIX } from '../modules/reports/media-key.js';

/**
 * Deletes orphaned report uploads: objects under `reports/` older than 24 h
 * that no `reports.image_key` / `reports.thumb_key` row references. Objects
 * with any other prefix are never touched.
 *
 * Runbook (see README): run hourly/daily from cron or a scheduler.
 *   npm run storage:cleanup
 *   npm run storage:cleanup -- --hours=48 --dry-run
 */
export interface CleanupSummary {
  readonly scanned: number;
  readonly orphans: number;
  readonly deleted: number;
  readonly dryRun: boolean;
}

export async function cleanupOrphanedUploads(
  options: {
    olderThanHours?: number;
    dryRun?: boolean;
  } = {},
): Promise<CleanupSummary> {
  const olderThanHours = options.olderThanHours ?? 24;
  const dryRun = options.dryRun ?? false;
  if (!Number.isFinite(olderThanHours) || olderThanHours <= 0) {
    throw new Error('--hours must be a positive number');
  }

  const storage = createStorageService();
  const cutoff = Date.now() - olderThanHours * 60 * 60 * 1000;
  const objects = (await storage.list(REPORT_KEY_PREFIX)).filter(
    (object) => object.lastModified.getTime() < cutoff,
  );

  let orphans = 0;
  let deleted = 0;
  for (const object of objects) {
    if (!object.key.startsWith(REPORT_KEY_PREFIX)) continue;
    const referenced = await getPool().query<{ exists: boolean }>(
      `SELECT EXISTS (
         SELECT 1 FROM reports WHERE image_key = $1 OR thumb_key = $1
       ) AS exists`,
      [object.key],
    );
    if (referenced.rows[0]?.exists === true) continue;
    orphans += 1;
    if (!dryRun) {
      await storage.remove(object.key);
      deleted += 1;
    }
  }

  return { scanned: objects.length, orphans, deleted, dryRun };
}

function parseArgs(argv: readonly string[]): { olderThanHours?: number; dryRun?: boolean } {
  let olderThanHours: number | undefined;
  let dryRun = false;
  for (const arg of argv) {
    if (arg.startsWith('--hours=')) {
      const value = Number(arg.slice('--hours='.length));
      if (!Number.isFinite(value) || value <= 0) throw new Error('--hours must be positive');
      olderThanHours = value;
    }
    if (arg === '--dry-run') dryRun = true;
  }
  return {
    ...(olderThanHours === undefined ? {} : { olderThanHours }),
    ...(dryRun ? { dryRun } : {}),
  };
}

function isMainModule(): boolean {
  const entry = process.argv[1];
  return entry !== undefined && path.resolve(entry) === fileURLToPath(import.meta.url);
}

if (isMainModule()) {
  cleanupOrphanedUploads(parseArgs(process.argv.slice(2)))
    .then((summary) => {
      console.log(
        [
          `Storage cleanup ${summary.dryRun ? '(dry run)' : 'complete'}:`,
          `  scanned (older than cutoff): ${summary.scanned}`,
          `  orphans:                     ${summary.orphans}`,
          `  deleted:                     ${summary.deleted}`,
        ].join('\n'),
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
