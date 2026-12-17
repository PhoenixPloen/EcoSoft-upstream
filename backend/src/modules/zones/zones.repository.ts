import type { PoolClient } from 'pg';
import { getPool } from '../../db/pool.js';
import { AppError } from '../../lib/http-error.js';
import type { BBox, ZoneFootprint, ZoneRecord, ZoneType } from '../reports/types.js';
import { enqueueZoneRecompute, type EnqueuedJob } from '../priority/priority.repository.js';

export interface ZoneListFilter {
  readonly bbox?: BBox;
  readonly near?: {
    readonly latitude: number;
    readonly longitude: number;
    readonly radiusM: number;
  };
}

export interface CreateZoneInput {
  readonly name: string;
  readonly type: ZoneType;
  readonly latitude: number;
  readonly longitude: number;
  readonly radiusM: number;
  readonly weight: number;
  readonly createdBy: string;
}

export interface UpdateZoneInput {
  readonly name?: string;
  readonly type?: ZoneType;
  readonly latitude?: number;
  readonly longitude?: number;
  readonly radiusM?: number;
  readonly weight?: number;
}

export interface ZoneMutation {
  readonly zone: ZoneRecord;
  readonly recompute?: { readonly queued: true; readonly estimatedReports: number };
}

export interface ZonesRepository {
  list(filter: ZoneListFilter): Promise<ZoneRecord[]>;
  get(id: string): Promise<ZoneRecord | null>;
  create(input: CreateZoneInput, influenceM: number): Promise<ZoneMutation>;
  update(id: string, input: UpdateZoneInput, influenceM: number): Promise<ZoneMutation>;
  softDelete(id: string, influenceM: number): Promise<ZoneMutation>;
}

interface RawZoneRow {
  readonly id: string;
  readonly name: string;
  readonly type: ZoneType;
  readonly latitude: number;
  readonly longitude: number;
  readonly radius_m: number;
  readonly footprint_json: ZoneFootprint | null;
  readonly weight: number;
  readonly is_active: boolean;
  readonly created_by: string | null;
  readonly source_ref: string | null;
  readonly created_at: Date;
  readonly updated_at: Date;
}

const ZONE_SELECT = `id,
       name,
       type,
       ST_Y(center::geometry) AS latitude,
       ST_X(center::geometry) AS longitude,
       radius_m,
       ST_AsGeoJSON(ST_Multi(ST_SimplifyPreserveTopology(footprint::geometry, 0.00002)))::json
         AS footprint_json,
       weight::float8 AS weight,
       is_active,
       created_by,
       source_ref,
       created_at,
       updated_at`;

function mapZone(row: RawZoneRow): ZoneRecord {
  return {
    id: row.id,
    name: row.name,
    type: row.type,
    latitude: row.latitude,
    longitude: row.longitude,
    radiusM: row.radius_m,
    ...(row.footprint_json === null ? {} : { footprint: row.footprint_json }),
    weight: row.weight,
    isActive: row.is_active,
    createdBy: row.created_by,
    ...(row.source_ref === null ? {} : { sourceRef: row.source_ref }),
    createdAt: row.created_at,
    updatedAt: row.updated_at,
  };
}

export class PgZonesRepository implements ZonesRepository {
  async list(filter: ZoneListFilter): Promise<ZoneRecord[]> {
    const clauses: string[] = ['z.is_active'];
    const params: unknown[] = [];
    const add = (value: unknown): string => {
      params.push(value);
      return `$${params.length}`;
    };

    if (filter.bbox !== undefined) {
      const { minLng, minLat, maxLng, maxLat } = filter.bbox;
      clauses.push(
        `COALESCE(z.footprint::geography, z.center::geography) && ST_MakeEnvelope(${add(minLng)}, ${add(minLat)}, ${add(maxLng)}, ${add(maxLat)}, 4326)::geography`,
      );
    }
    if (filter.near !== undefined) {
      clauses.push(
        `ST_DWithin(COALESCE(z.footprint::geography, z.center::geography), ${add(
          `SRID=4326;POINT(${filter.near.longitude} ${filter.near.latitude})`,
        )}::geography, ${add(filter.near.radiusM)})`,
      );
    }

    const result = await getPool().query<RawZoneRow>(
      `SELECT ${ZONE_SELECT} FROM sensitive_zones z
       WHERE ${clauses.join(' AND ')}
       ORDER BY z.created_at ASC, z.id ASC`,
      params,
    );
    return result.rows.map(mapZone);
  }

  async get(id: string): Promise<ZoneRecord | null> {
    const result = await getPool().query<RawZoneRow>(
      `SELECT ${ZONE_SELECT} FROM sensitive_zones z WHERE z.id = $1`,
      [id],
    );
    const row = result.rows[0];
    return row === undefined ? null : mapZone(row);
  }

  async create(input: CreateZoneInput, influenceM: number): Promise<ZoneMutation> {
    const client = await getPool().connect();
    try {
      await client.query('BEGIN');
      const result = await client.query<RawZoneRow>(
        `INSERT INTO sensitive_zones (name, type, center, radius_m, weight, created_by)
         VALUES ($1, $2, ST_SetSRID(ST_MakePoint($4, $3), 4326)::geography, $5, $6, $7)
         RETURNING ${ZONE_SELECT}`,
        [
          input.name,
          input.type,
          input.latitude,
          input.longitude,
          input.radiusM,
          input.weight,
          input.createdBy,
        ],
      );
      const row = result.rows[0];
      if (row === undefined) throw new Error('create zone returned no row');
      const job = await enqueueZoneRecompute(client, row.id, influenceM);
      await client.query('COMMIT');
      return {
        zone: mapZone(row),
        recompute: { queued: true, estimatedReports: job.estimatedReports },
      };
    } catch (error) {
      await client.query('ROLLBACK');
      throw error;
    } finally {
      client.release();
    }
  }

  async update(id: string, input: UpdateZoneInput, influenceM: number): Promise<ZoneMutation> {
    const client = await getPool().connect();
    try {
      await client.query('BEGIN');
      const before = await this.lockAndRead(client, id);
      if (before === null) {
        throw new AppError('ZONE_NOT_FOUND', 'The requested zone does not exist.');
      }

      const sets: string[] = [];
      const params: unknown[] = [id];
      const add = (value: unknown): string => {
        params.push(value);
        return `$${params.length}`;
      };

      if (input.name !== undefined) sets.push(`name = ${add(input.name)}`);
      if (input.type !== undefined) {
        sets.push(`type = ${add(input.type)}`);
        sets.push(`weight = ${add(input.weight ?? before.weight)}`);
      }
      if (
        before.footprint_json === null &&
        input.latitude !== undefined &&
        input.longitude !== undefined
      ) {
        sets.push(
          `center = ST_SetSRID(ST_MakePoint(${add(input.longitude)}, ${add(input.latitude)}), 4326)::geography`,
        );
      }
      if (before.footprint_json === null && input.radiusM !== undefined)
        sets.push(`radius_m = ${add(input.radiusM)}`);

      if (sets.length === 0) {
        await client.query('COMMIT');
        return { zone: mapZone(before) };
      }

      const result = await client.query<RawZoneRow>(
        `UPDATE sensitive_zones SET ${sets.join(', ')} WHERE id = $1 RETURNING ${ZONE_SELECT}`,
        params,
      );
      const row = result.rows[0];
      if (row === undefined) throw new Error('update zone returned no row');

      const geometryChanged =
        input.latitude !== undefined ||
        input.longitude !== undefined ||
        input.radiusM !== undefined;
      const typeChanged = input.type !== undefined;

      let job: EnqueuedJob | undefined;
      if (geometryChanged || typeChanged) {
        job = await enqueueZoneRecompute(client, id, influenceM);
      }
      await client.query('COMMIT');

      return {
        zone: mapZone(row),
        ...(job === undefined
          ? {}
          : { recompute: { queued: true as const, estimatedReports: job.estimatedReports } }),
      };
    } catch (error) {
      await client.query('ROLLBACK');
      throw error;
    } finally {
      client.release();
    }
  }

  async softDelete(id: string, influenceM: number): Promise<ZoneMutation> {
    const client = await getPool().connect();
    try {
      await client.query('BEGIN');
      const result = await client.query<RawZoneRow>(
        `UPDATE sensitive_zones SET is_active = false WHERE id = $1 RETURNING ${ZONE_SELECT}`,
        [id],
      );
      const row = result.rows[0];
      if (row === undefined) {
        throw new AppError('ZONE_NOT_FOUND', 'The requested zone does not exist.');
      }
      const job = await enqueueZoneRecompute(client, id, influenceM);
      await client.query('COMMIT');
      return {
        zone: mapZone(row),
        recompute: { queued: true, estimatedReports: job.estimatedReports },
      };
    } catch (error) {
      await client.query('ROLLBACK');
      throw error;
    } finally {
      client.release();
    }
  }

  private async lockAndRead(client: PoolClient, id: string): Promise<RawZoneRow | null> {
    const result = await client.query<RawZoneRow>(
      `SELECT ${ZONE_SELECT} FROM sensitive_zones z WHERE z.id = $1 FOR UPDATE`,
      [id],
    );
    return result.rows[0] ?? null;
  }
}
