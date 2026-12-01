import request from 'supertest';
import { describe, expect, it } from 'vitest';
import { createApp, type AppDependencies } from '../src/app.js';
import type { ComponentCheck } from '../src/lib/health.js';
import { silentLogger } from '../src/lib/logger.js';
import { buildTestConfig } from './fixtures/config.js';

const healthyCheck = async (): Promise<ComponentCheck> => ({ ok: true, latencyMs: 3 });
const failedCheck = async (): Promise<ComponentCheck> => ({
  ok: false,
  latencyMs: 7,
  error: 'connection refused',
});

function buildApp(overrides: Partial<AppDependencies> = {}) {
  return createApp({
    config: buildTestConfig(),
    logger: silentLogger(),
    checkDatabase: healthyCheck,
    checkStorage: healthyCheck,
    ...overrides,
  });
}

describe('GET /healthz', () => {
  it('returns 200 even when dependencies are down (liveness)', async () => {
    const response = await request(
      buildApp({ checkDatabase: failedCheck, checkStorage: failedCheck }),
    )
      .get('/healthz')
      .expect(200);

    expect(response.body).toEqual({ status: 'ok' });
  });
});

describe('GET /readyz', () => {
  it('returns 200 when database and storage are up', async () => {
    const response = await request(buildApp()).get('/readyz').expect(200);

    expect(response.body).toMatchObject({
      status: 'ok',
      checks: {
        database: { status: 'up', latencyMs: 3 },
        storage: { status: 'up', latencyMs: 3 },
      },
    });
  });

  it('returns 503 when storage is down', async () => {
    const response = await request(buildApp({ checkStorage: failedCheck }))
      .get('/readyz')
      .expect(503);

    expect(response.body.status).toBe('degraded');
    expect(response.body.checks.database).toMatchObject({ status: 'up' });
    expect(response.body.checks.storage).toMatchObject({
      status: 'down',
      error: 'connection refused',
    });
  });

  it('returns 503 when the database is down', async () => {
    const response = await request(buildApp({ checkDatabase: failedCheck }))
      .get('/readyz')
      .expect(503);

    expect(response.body.checks.database).toMatchObject({ status: 'down' });
    expect(response.body.checks.storage).toMatchObject({ status: 'up' });
  });

  it('returns 503 when a probe throws instead of resolving', async () => {
    const throwingCheck = async (): Promise<ComponentCheck> => {
      throw new Error('unexpected probe failure');
    };

    const response = await request(buildApp({ checkDatabase: throwingCheck }))
      .get('/readyz')
      .expect(503);

    expect(response.body.checks.database.status).toBe('down');
    expect(response.body.checks.database.error).toContain('unexpected probe failure');
  });
});

describe('request id', () => {
  it('echoes a valid X-Request-Id', async () => {
    const response = await request(buildApp())
      .get('/healthz')
      .set('X-Request-Id', 'client-req-1234_test')
      .expect(200);

    expect(response.headers['x-request-id']).toBe('client-req-1234_test');
  });

  it('replaces an invalid X-Request-Id with a UUID', async () => {
    const response = await request(buildApp())
      .get('/healthz')
      .set('X-Request-Id', 'invalid id with spaces')
      .expect(200);

    expect(response.headers['x-request-id']).toMatch(
      /^[0-9a-f]{8}-[0-9a-f]{4}-4[0-9a-f]{3}-[89ab][0-9a-f]{3}-[0-9a-f]{12}$/,
    );
  });
});

describe('not found', () => {
  it('returns an RFC 9457 problem document with the trace id', async () => {
    const response = await request(buildApp())
      .get('/does-not-exist')
      .set('X-Request-Id', 'trace-404')
      .expect(404);

    expect(response.headers['content-type']).toContain('application/problem+json');
    expect(response.body).toMatchObject({
      status: 404,
      code: 'NOT_FOUND',
      traceId: 'trace-404',
      title: 'Not found',
    });
    expect(response.body.type).toMatch(/\/not-found$/);
  });
});
