import { Router } from 'express';
import request from 'supertest';
import { describe, expect, it } from 'vitest';
import { z } from 'zod';
import { createApp } from '../src/app.js';
import { AppError } from '../src/lib/http-error.js';
import { silentLogger } from '../src/lib/logger.js';
import { buildTestConfig } from './fixtures/config.js';

const validateBody = z.object({
  name: z.string().min(1, 'name is required'),
  email: z.email('email must be a valid address'),
});

function buildTestRoutes(): Router {
  const router = Router();

  router.post('/v1/test/validate', (req, res) => {
    res.json(validateBody.parse(req.body));
  });

  router.get('/v1/test/unauthorized', () => {
    throw new AppError('UNAUTHORIZED', 'Missing bearer token.');
  });

  router.get('/v1/test/boom', () => {
    throw new Error('internal detail: password=hunter2');
  });

  return router;
}

function buildApp() {
  return createApp({
    config: buildTestConfig(),
    logger: silentLogger(),
    checkDatabase: async () => ({ ok: true, latencyMs: 1 }),
    checkStorage: async () => ({ ok: true, latencyMs: 1 }),
    extraRoutes: buildTestRoutes(),
  });
}

describe('validation errors', () => {
  it('returns application/problem+json with field errors, code and traceId', async () => {
    const response = await request(buildApp())
      .post('/v1/test/validate')
      .set('X-Request-Id', 'trace-validation')
      .send({ email: 'not-an-email' })
      .expect(400);

    expect(response.headers['content-type']).toContain('application/problem+json');
    expect(response.body).toMatchObject({
      status: 400,
      code: 'VALIDATION_ERROR',
      traceId: 'trace-validation',
      title: 'Validation error',
    });
    expect(response.body.type).toMatch(/\/validation-error$/);
    expect(response.body.errors).toEqual(
      expect.arrayContaining([
        expect.objectContaining({ path: 'name' }),
        expect.objectContaining({ path: 'email' }),
      ]),
    );
    expect(response.body.stack).toBeUndefined();
  });

  it('rejects malformed JSON with a 400 problem document', async () => {
    const response = await request(buildApp())
      .post('/v1/test/validate')
      .set('Content-Type', 'application/json')
      .send('{"name": ')
      .expect(400);

    expect(response.headers['content-type']).toContain('application/problem+json');
    expect(response.body.code).toBe('VALIDATION_ERROR');
    expect(response.body.detail).toMatch(/Malformed JSON/);
  });

  it('rejects bodies larger than 1 MB', async () => {
    const response = await request(buildApp())
      .post('/v1/test/validate')
      .send({ name: 'x'.repeat(1_100_000) })
      .expect(413);

    expect(response.headers['content-type']).toContain('application/problem+json');
    expect(response.body.code).toBe('VALIDATION_ERROR');
    expect(response.body.detail).toMatch(/1 MB/);
  });
});

describe('application errors', () => {
  it('serializes a known AppError with its stable code', async () => {
    const response = await request(buildApp()).get('/v1/test/unauthorized').expect(401);

    expect(response.body).toMatchObject({
      status: 401,
      code: 'UNAUTHORIZED',
      detail: 'Missing bearer token.',
    });
  });

  it('hides internal error details and stack traces', async () => {
    const response = await request(buildApp()).get('/v1/test/boom').expect(500);

    expect(response.body).toMatchObject({
      status: 500,
      code: 'INTERNAL',
      detail: 'An unexpected error occurred.',
    });
    expect(JSON.stringify(response.body)).not.toContain('hunter2');
    expect(response.body.stack).toBeUndefined();
  });
});

describe('CORS', () => {
  it('allows a configured origin', async () => {
    const response = await request(buildApp())
      .get('/healthz')
      .set('Origin', 'http://localhost:3000')
      .expect(200);

    expect(response.headers['access-control-allow-origin']).toBe('http://localhost:3000');
  });

  it('does not emit CORS headers for a disallowed origin', async () => {
    const response = await request(buildApp())
      .get('/healthz')
      .set('Origin', 'https://evil.example')
      .expect(200);

    expect(response.headers['access-control-allow-origin']).toBeUndefined();
  });
});
