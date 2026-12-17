import request from 'supertest';
import { describe, expect, it } from 'vitest';
import { createRecyclingPointsService } from '../src/modules/recycling-points/recycling-points.service.js';
import type { RecyclingPointsRepository } from '../src/modules/recycling-points/recycling-points.repository.js';
import {
  buildReportsHarness,
  MUNICIPAL_ID,
  problem,
  sampleRecyclingPointRecord,
} from './fixtures/reports.js';

const POINT_ID = sampleRecyclingPointRecord().id;

const createBody = {
  name: 'Punto de reciclaje Parque Central',
  type: 'contenedor',
  location: { latitude: 4.711, longitude: -74.0721 },
  address: 'Cra. 7 # 22-30',
  schedule: 'Lun–Vie 8:00–18:00',
  acceptedStreams: ['aprovechable'],
  acceptedCategoryIds: [8, 9, 12],
};

describe('recycling-points service (pure normalization)', () => {
  it('deduplicates accepted materials on create and update', async () => {
    const calls: { create?: unknown; update?: unknown }[] = [];
    const repository: RecyclingPointsRepository = {
      async list() {
        return [];
      },
      async get() {
        return null;
      },
      async create(input) {
        calls.push({ create: input });
        return sampleRecyclingPointRecord();
      },
      async update(_id, input) {
        calls.push({ update: input });
        return sampleRecyclingPointRecord();
      },
      async softDelete() {
        return sampleRecyclingPointRecord({ isActive: false });
      },
    };
    const service = createRecyclingPointsService(repository);

    const created = await service.create(MUNICIPAL_ID, {
      name: createBody.name,
      type: 'contenedor',
      latitude: 4.711,
      longitude: -74.0721,
      acceptedStreams: ['aprovechable', 'aprovechable', 'organico'],
      acceptedCategoryIds: [8, 8, 9],
    });
    expect(calls[0]?.create).toMatchObject({
      acceptedStreams: ['aprovechable', 'organico'],
      acceptedCategoryIds: [8, 9],
      createdBy: MUNICIPAL_ID,
    });
    expect(created.createdAt).toMatch(/^\d{4}-\d{2}-\d{2}T.*Z$/);
    expect(created.location).toEqual({ latitude: 4.711, longitude: -74.0721 });

    await service.update(POINT_ID, {
      acceptedStreams: ['organico', 'organico'],
      acceptedCategoryIds: [12, 12],
    });
    expect(calls[1]?.update).toMatchObject({
      acceptedStreams: ['organico'],
      acceptedCategoryIds: [12],
    });
  });
});

describe('GET /v1/recycling-points', () => {
  it('passes bbox, near, stream and categoryId filters to the service', async () => {
    const { app, citizenToken, recyclingPoints } = await buildReportsHarness();
    await request(app)
      .get(
        '/v1/recycling-points?bbox=-74.1,4.6,-74.0,4.8&near=4.71,-74.07,300&stream=aprovechable&categoryId=9',
      )
      .set('Authorization', `Bearer ${citizenToken}`)
      .expect(200);

    expect(recyclingPoints.listCalls).toEqual([
      {
        bbox: { minLng: -74.1, minLat: 4.6, maxLng: -74.0, maxLat: 4.8 },
        near: { latitude: 4.71, longitude: -74.07, radiusM: 300 },
        stream: 'aprovechable',
        categoryId: 9,
      },
    ]);
  });

  it('rejects malformed bbox, near, stream and categoryId with 422', async () => {
    const { app, citizenToken } = await buildReportsHarness();
    for (const query of [
      'bbox=1,2,3',
      'bbox=-74.0,4.6,-74.1,4.8',
      'near=4.71,-74.07',
      'near=91,-74.07,300',
      'near=4.71,-74.07,10',
      'stream=desconocido',
      'categoryId=0',
      'categoryId=abc',
    ]) {
      const response = await request(app)
        .get(`/v1/recycling-points?${query}`)
        .set('Authorization', `Bearer ${citizenToken}`)
        .expect(422);
      expect(response.body.code).toBe('VALIDATION_ERROR');
    }
  });
});

describe('POST /v1/recycling-points', () => {
  it('creates a point as municipal and records the actor', async () => {
    const { app, municipalToken, recyclingPoints } = await buildReportsHarness();
    const response = await request(app)
      .post('/v1/recycling-points')
      .set('Authorization', `Bearer ${municipalToken}`)
      .send(createBody)
      .expect(201);

    expect(response.body).toMatchObject({
      name: createBody.name,
      type: 'contenedor',
      location: createBody.location,
      acceptedStreams: ['aprovechable'],
      acceptedCategoryIds: [8, 9, 12],
      isActive: true,
    });
    expect(recyclingPoints.createCalls[0]?.userId).toBe(MUNICIPAL_ID);
    expect(recyclingPoints.createCalls[0]?.input).toMatchObject({
      name: createBody.name,
      latitude: 4.711,
      longitude: -74.0721,
    });
  });

  it('validates name, type, coordinates, materials and optional fields', async () => {
    const { app, municipalToken } = await buildReportsHarness();
    const cases: Record<string, unknown>[] = [
      { ...createBody, name: 'ab' },
      { ...createBody, name: 'x'.repeat(81) },
      { ...createBody, type: 'otro' },
      { ...createBody, location: { latitude: 91, longitude: -74 } },
      { ...createBody, location: { latitude: 4.7, longitude: 181 } },
      { ...createBody, address: 'x'.repeat(201) },
      { ...createBody, schedule: 'x'.repeat(201) },
      { ...createBody, acceptedStreams: ['no_existe'] },
      { ...createBody, acceptedCategoryIds: [0] },
      { ...createBody, acceptedCategoryIds: [-1] },
      {
        name: createBody.name,
        type: createBody.type,
        location: createBody.location,
      },
    ];
    for (const body of cases) {
      const response = await request(app)
        .post('/v1/recycling-points')
        .set('Authorization', `Bearer ${municipalToken}`)
        .send(body)
        .expect(422);
      expect(response.body.code).toBe('VALIDATION_ERROR');
    }
  });
});

describe('PATCH /v1/recycling-points/{id}', () => {
  it('rejects empty patches', async () => {
    const { app, municipalToken, recyclingPoints } = await buildReportsHarness();
    for (const body of [{}, { unrelated: true }]) {
      const response = await request(app)
        .patch(`/v1/recycling-points/${POINT_ID}`)
        .set('Authorization', `Bearer ${municipalToken}`)
        .send(body)
        .expect(422);
      expect(response.body.code).toBe('VALIDATION_ERROR');
    }
    expect(recyclingPoints.updateCalls).toHaveLength(0);
  });

  it('updates accepted materials and location', async () => {
    const { app, municipalToken, recyclingPoints } = await buildReportsHarness();
    const response = await request(app)
      .patch(`/v1/recycling-points/${POINT_ID}`)
      .set('Authorization', `Bearer ${municipalToken}`)
      .send({ location: { latitude: 4.72, longitude: -74.08 }, acceptedCategoryIds: [8] })
      .expect(200);
    expect(response.body.location).toEqual({ latitude: 4.72, longitude: -74.08 });
    expect(response.body.acceptedCategoryIds).toEqual([8]);
    expect(recyclingPoints.updateCalls[0]?.input).toMatchObject({
      latitude: 4.72,
      longitude: -74.08,
      acceptedCategoryIds: [8],
    });
  });

  it('rejects a non-UUID id and maps a missing point to 404', async () => {
    const { app, municipalToken, recyclingPoints } = await buildReportsHarness();
    await request(app)
      .patch('/v1/recycling-points/not-a-uuid')
      .set('Authorization', `Bearer ${municipalToken}`)
      .send({ name: 'Punto actualizado' })
      .expect(422);

    recyclingPoints.updateImpl = async () => {
      throw problem('RECYCLING_POINT_NOT_FOUND');
    };
    const response = await request(app)
      .patch(`/v1/recycling-points/${POINT_ID}`)
      .set('Authorization', `Bearer ${municipalToken}`)
      .send({ name: 'Punto actualizado' })
      .expect(404);
    expect(response.body.code).toBe('RECYCLING_POINT_NOT_FOUND');
  });
});

describe('DELETE /v1/recycling-points/{id}', () => {
  it('soft-deletes a point and maps a missing point to 404', async () => {
    const { app, municipalToken, recyclingPoints } = await buildReportsHarness();
    const response = await request(app)
      .delete(`/v1/recycling-points/${POINT_ID}`)
      .set('Authorization', `Bearer ${municipalToken}`)
      .expect(200);
    expect(response.body.isActive).toBe(false);
    expect(recyclingPoints.removeCalls).toEqual([POINT_ID]);

    recyclingPoints.removeImpl = async () => {
      throw problem('RECYCLING_POINT_NOT_FOUND');
    };
    const missing = await request(app)
      .delete(`/v1/recycling-points/${POINT_ID}`)
      .set('Authorization', `Bearer ${municipalToken}`)
      .expect(404);
    expect(missing.body.code).toBe('RECYCLING_POINT_NOT_FOUND');
  });
});

describe('recycling-points access control', () => {
  it('requires a bearer token on every endpoint', async () => {
    const { app } = await buildReportsHarness();
    await request(app).get('/v1/recycling-points').expect(401);
    await request(app).post('/v1/recycling-points').send(createBody).expect(401);
    await request(app)
      .patch(`/v1/recycling-points/${POINT_ID}`)
      .send({ name: 'Cambio' })
      .expect(401);
    await request(app).delete(`/v1/recycling-points/${POINT_ID}`).expect(401);
  });

  it('lets citizens read but forbids every write', async () => {
    const { app, citizenToken } = await buildReportsHarness();
    await request(app)
      .get('/v1/recycling-points')
      .set('Authorization', `Bearer ${citizenToken}`)
      .expect(200);
    for (const response of [
      await request(app)
        .post('/v1/recycling-points')
        .set('Authorization', `Bearer ${citizenToken}`)
        .send(createBody),
      await request(app)
        .patch(`/v1/recycling-points/${POINT_ID}`)
        .set('Authorization', `Bearer ${citizenToken}`)
        .send({ name: 'Cambio' }),
      await request(app)
        .delete(`/v1/recycling-points/${POINT_ID}`)
        .set('Authorization', `Bearer ${citizenToken}`),
    ]) {
      expect(response.status).toBe(403);
      expect(response.body.code).toBe('FORBIDDEN');
    }
  });
});
