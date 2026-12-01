import path from 'node:path';
import { fileURLToPath } from 'node:url';
import { loadConfig } from '../config/env.js';
import { closeS3Client, ensureBucket } from './s3.js';

/** Creates the configured S3 bucket when missing. Safe to re-run. */
export async function initStorage(): Promise<'created' | 'exists'> {
  return ensureBucket();
}

function isMainModule(): boolean {
  const entry = process.argv[1];
  return entry !== undefined && path.resolve(entry) === fileURLToPath(import.meta.url);
}

if (isMainModule()) {
  const bucket = loadConfig().s3.bucket;
  initStorage()
    .then((result) => {
      console.log(
        result === 'created'
          ? `Bucket "${bucket}" created.`
          : `Bucket "${bucket}" already exists; nothing to do.`,
      );
    })
    .catch((error: unknown) => {
      console.error(error instanceof Error ? error.message : String(error));
      process.exitCode = 1;
    })
    .finally(() => {
      closeS3Client();
    });
}
