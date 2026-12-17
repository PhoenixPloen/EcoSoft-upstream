import { readFile } from 'node:fs/promises';
import { z } from 'zod';
import { closePool, getPool } from './pool.js';
import { zoneWeightFor, type ZoneType } from '../modules/reports/types.js';

const position = z.tuple([z.number().min(-180).max(180), z.number().min(-90).max(90)]);
const ring = z.array(position).min(4);
const polygon = z.array(ring).min(1);
const footprint = z.discriminatedUnion('type', [
  z.object({ type: z.literal('Polygon'), coordinates: polygon }),
  z.object({ type: z.literal('MultiPolygon'), coordinates: z.array(polygon).min(1) }),
]);
const properties = z.object({
  '@id': z.string().optional(),
  name: z.string().optional(),
  amenity: z.string().optional(),
  healthcare: z.string().optional(),
  natural: z.string().optional(),
  water: z.string().optional(),
  waterway: z.string().optional(),
});
const collection = z.object({
  type: z.literal('FeatureCollection'),
  features: z
    .array(
      z.object({
        type: z.literal('Feature'),
        id: z.union([z.string(), z.number()]).optional(),
        properties: z.unknown(),
        geometry: z.unknown(),
      }),
    )
    .max(5_000),
});

function classify(tags: z.infer<typeof properties>): ZoneType | undefined {
  if (tags.amenity === 'school' || tags.amenity === 'kindergarten') return 'colegio';
  if (['clinic', 'hospital', 'doctors'].includes(tags.amenity ?? tags.healthcare ?? ''))
    return 'centro_salud';
  if (tags.natural === 'water' || tags.water !== undefined || tags.waterway === 'riverbank')
    return 'cuerpo_agua';
  return undefined;
}

const names: Record<ZoneType, string> = {
  colegio: 'Centro educativo',
  cuerpo_agua: 'Cuerpo de agua',
  centro_salud: 'Centro de salud',
  otro: 'Zona sensible',
};

async function main(): Promise<void> {
  const [, , file, actorEmail, extra] = process.argv;
  if (!file || !actorEmail || extra) {
    throw new Error('Uso: npm run db:import-zones -- archivo.geojson correo-municipal');
  }
  const { features } = collection.parse(JSON.parse(await readFile(file, 'utf8')));
  const client = await getPool().connect();
  try {
    await client.query('BEGIN');
    const actor = (
      await client.query<{ id: string }>(
        `SELECT id FROM users WHERE email = $1 AND role = 'municipal'`,
        [actorEmail],
      )
    ).rows[0];
    if (!actor) throw new Error('Usa el correo de una cuenta municipal existente.');
    let imported = 0;
    let skipped = 0;
    for (const feature of features) {
      const tags = properties.safeParse(feature.properties);
      const geometry = footprint.safeParse(feature.geometry);
      if (!tags.success || !geometry.success) {
        skipped += 1;
        continue;
      }
      const type = classify(tags.data);
      const ref = tags.data['@id'] ?? String(feature.id ?? '');
      if (!type || !/^(way|relation)\/\d+$/.test(ref)) {
        skipped += 1;
        continue;
      }
      const source = `osm:${ref}`;
      const name = Array.from(tags.data.name?.trim() || names[type])
        .slice(0, 80)
        .join('');
      const result = await client.query(
        `WITH input AS (
           SELECT ST_ForcePolygonCCW(ST_Multi(ST_SetSRID(ST_GeomFromGeoJSON($1::json), 4326))) AS geom
         )
         INSERT INTO sensitive_zones (name, type, center, radius_m, weight, created_by, footprint, source_ref)
         SELECT $2, $3, ST_PointOnSurface(geom)::geography, 20, $4, $5, geom::geography, $6
         FROM input
         WHERE ST_IsValid(geom) AND NOT ST_IsEmpty(geom) AND ST_Area(geom::geography) > 0
         ON CONFLICT (source_ref) DO UPDATE SET
           name = EXCLUDED.name, type = EXCLUDED.type, center = EXCLUDED.center,
           weight = EXCLUDED.weight, footprint = EXCLUDED.footprint
         WHERE (sensitive_zones.name, sensitive_zones.type, sensitive_zones.footprint)
           IS DISTINCT FROM (EXCLUDED.name, EXCLUDED.type, EXCLUDED.footprint)`,
        [
          JSON.stringify(geometry.data),
          name.length < 3 ? names[type] : name,
          type,
          zoneWeightFor(type),
          actor.id,
          source,
        ],
      );
      imported += result.rowCount ?? 0;
    }
    if (imported > 0) {
      await client.query(`INSERT INTO priority_jobs (type) VALUES ('nightly_recompute')`);
    }
    await client.query('COMMIT');
    console.log(
      `${imported} zonas nuevas o actualizadas. ${skipped} entidades sin geometría o categoría compatible.`,
    );
  } catch (error) {
    await client.query('ROLLBACK');
    throw error;
  } finally {
    client.release();
  }
}

main()
  .catch((error: unknown) => {
    console.error(error instanceof Error ? error.message : String(error));
    process.exitCode = 1;
  })
  .finally(closePool);
