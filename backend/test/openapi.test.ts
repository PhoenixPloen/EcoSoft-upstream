import request from 'supertest';
import { describe, expect, it } from 'vitest';
import { createApp } from '../src/app.js';
import { silentLogger } from '../src/lib/logger.js';
import { buildOpenApiDocument } from '../src/modules/openapi/document.js';
import { buildTestConfig } from './fixtures/config.js';

function buildApp() {
  return createApp({
    config: buildTestConfig(),
    logger: silentLogger(),
    checkDatabase: async () => ({ ok: true, latencyMs: 1 }),
    checkStorage: async () => ({ ok: true, latencyMs: 1 }),
  });
}

describe('OpenAPI document', () => {
  it('is an OpenAPI 3.1 document with servers from PUBLIC_BASE_URL', () => {
    const document = buildOpenApiDocument(buildTestConfig());

    expect(document.openapi).toBe('3.1.0');
    expect(document.info.title).toBe('EcoSoft API');
    expect(document.servers).toEqual([expect.objectContaining({ url: 'http://localhost:3000' })]);
  });

  it('documents health paths and shared components', () => {
    const document = buildOpenApiDocument(buildTestConfig());

    expect(Object.keys(document.paths ?? {})).toEqual(
      expect.arrayContaining(['/healthz', '/readyz']),
    );
    expect(document.paths?.['/healthz']?.get?.responses).toHaveProperty('200');
    expect(document.paths?.['/readyz']?.get?.responses).toHaveProperty('503');

    const schemas = document.components?.schemas ?? {};
    expect(Object.keys(schemas)).toEqual(
      expect.arrayContaining([
        'HealthResponse',
        'ReadinessResponse',
        'Problem',
        'ProblemFieldError',
        'ErrorCode',
      ]),
    );
  });

  it('documents the D2 auth module: paths, schemas and bearer security', () => {
    const document = buildOpenApiDocument(buildTestConfig());

    expect(Object.keys(document.paths ?? {})).toEqual(
      expect.arrayContaining([
        '/v1/auth/register',
        '/v1/auth/login',
        '/v1/auth/google',
        '/v1/auth/refresh',
        '/v1/auth/logout',
        '/v1/me',
        '/v1/admin/ping',
      ]),
    );
    expect(document.paths?.['/v1/auth/register']?.post?.responses).toHaveProperty('201');
    expect(document.paths?.['/v1/auth/login']?.post?.responses).toHaveProperty('429');

    const schemas = document.components?.schemas ?? {};
    expect(Object.keys(schemas)).toEqual(
      expect.arrayContaining([
        'User',
        'AuthSessionResponse',
        'MeResponse',
        'RegisterRequest',
        'LoginRequest',
        'GoogleAuthRequest',
        'RefreshRequest',
        'LogoutRequest',
        'MeUpdateRequest',
      ]),
    );
    expect(document.components?.securitySchemes?.bearerAuth).toMatchObject({
      type: 'http',
      scheme: 'bearer',
    });
  });

  it('describes the delivered auth tag', () => {
    const document = buildOpenApiDocument(buildTestConfig());
    const authTag = document.tags?.find((tag) => tag.name === 'auth');

    expect(authTag?.description).toMatch(/D2/);
    expect(authTag?.description).not.toMatch(/intentionally absent/);
  });

  it('documents the D3 catalog, reports, zones and media surface', () => {
    const document = buildOpenApiDocument(buildTestConfig());

    expect(Object.keys(document.paths ?? {})).toEqual(
      expect.arrayContaining([
        '/v1/categories',
        '/v1/streams',
        '/v1/uploads',
        '/v1/reports',
        '/v1/reports/mine',
        '/v1/reports/{id}',
        '/v1/reports/{id}/history',
        '/v1/reports/{id}/status',
        '/v1/zones',
        '/v1/zones/{id}',
        '/v1/recycling-points',
        '/v1/recycling-points/{id}',
        '/v1/media/{key}',
      ]),
    );

    for (const tag of ['catalog', 'reports', 'zones', 'media']) {
      expect(document.tags?.some((entry) => entry.name === tag)).toBe(true);
    }

    expect(document.paths?.['/v1/reports']?.post?.responses).toHaveProperty('201');
    expect(document.paths?.['/v1/reports']?.post?.responses).toHaveProperty('200');
    expect(document.paths?.['/v1/reports/{id}/status']?.patch?.responses).toHaveProperty('409');
    expect(document.paths?.['/v1/media/{key}']?.get?.responses).toHaveProperty('404');

    const schemas = document.components?.schemas ?? {};
    expect(Object.keys(schemas)).toEqual(
      expect.arrayContaining([
        'Category',
        'Stream',
        'UploadRequest',
        'UploadResponse',
        'CreateReportRequest',
        'ReportDetail',
        'ReportSummary',
        'ReportListResponse',
        'ChangeStatusRequest',
        'Zone',
        'CreateZoneRequest',
        'RecyclingPoint',
        'RecyclingPointLocation',
        'CreateRecyclingPointRequest',
        'UpdateRecyclingPointRequest',
      ]),
    );
  });

  it('documents the recycling-points surface with problem responses', () => {
    const document = buildOpenApiDocument(buildTestConfig());

    expect(document.tags?.some((tag) => tag.name === 'recycling-points')).toBe(true);
    expect(Object.keys(document.paths ?? {})).toEqual(
      expect.arrayContaining(['/v1/recycling-points', '/v1/recycling-points/{id}']),
    );
    const collection = document.paths?.['/v1/recycling-points'];
    const item = document.paths?.['/v1/recycling-points/{id}'];
    for (const responses of [collection?.get?.responses, collection?.post?.responses]) {
      for (const status of ['401', '403', '404', '422', '500']) {
        expect(responses).toHaveProperty(status);
      }
    }
    for (const responses of [item?.patch?.responses, item?.delete?.responses]) {
      for (const status of ['401', '403', '404', '422', '500']) {
        expect(responses).toHaveProperty(status);
      }
    }
    expect(collection?.post?.responses).toHaveProperty('201');
    expect(item?.delete?.responses).toHaveProperty('200');
  });
});

describe('documentation endpoints', () => {
  it('serves /openapi.json', async () => {
    const response = await request(buildApp()).get('/openapi.json').expect(200);

    expect(response.headers['content-type']).toContain('application/json');
    expect(response.body.openapi).toBe('3.1.0');
    expect(response.body.paths).toHaveProperty('/healthz');
  });

  it('serves /docs with a local Scalar bundle and no CDN reference', async () => {
    const response = await request(buildApp()).get('/docs').expect(200);

    expect(response.headers['content-type']).toContain('text/html');
    expect(response.text).toContain('/openapi.json');
    expect(response.text).toContain('/docs/assets/scalar.js');
    expect(response.text).not.toContain('cdn.jsdelivr.net');
  });

  it('serves the Scalar browser bundle locally', async () => {
    const response = await request(buildApp()).get('/docs/assets/scalar.js').expect(200);

    expect(response.headers['content-type']).toContain('javascript');
    expect(response.text.length).toBeGreaterThan(100_000);
  });
});
