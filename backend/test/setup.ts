import dotenv from 'dotenv';

/**
 * Sets hermetic defaults for every test run. Tests that exercise the app always
 * inject fake DB/storage probes; these values only keep config parsing valid if
 * a test forgets to inject something.
 *
 * Integration runs (RUN_DB_TESTS=1) load `backend/.env` instead, so they use the
 * real local PostGIS/MinIO credentials. The explicit `??=` defaults below still
 * apply only to variables the file does not define.
 */
if (process.env.RUN_DB_TESTS === '1') {
  dotenv.config({ quiet: true });
}

process.env.NODE_ENV = 'test';
process.env.PORT ??= '3000';
process.env.DATABASE_URL ??= 'postgresql://ecosoft:ecosoft@127.0.0.1:5432/ecosoft_test';
process.env.JWT_SECRET ??= 'test-only-jwt-secret-with-32-plus-characters';
process.env.S3_ENDPOINT ??= 'http://127.0.0.1:9000';
process.env.S3_REGION ??= 'us-east-1';
process.env.S3_ACCESS_KEY ??= 'test-access-key';
process.env.S3_SECRET_KEY ??= 'test-secret-key';
process.env.S3_BUCKET ??= 'ecosoft-test';
process.env.PUBLIC_BASE_URL ??= 'http://localhost:3000';
process.env.LOG_LEVEL ??= 'silent';
process.env.CORS_ORIGINS ??= 'http://localhost:3000';
process.env.GOOGLE_WEB_CLIENT_ID ??= 'test-google-web-client-id';
