import type { PriorityConfig } from '../priority/priority.config.js';
import { zoneWeightFor, type BBox, type ZoneRecord, type ZoneType } from '../reports/types.js';
import {
  PgZonesRepository,
  type ZoneListFilter,
  type ZoneMutation,
  type ZonesRepository,
} from './zones.repository.js';

/** Zone API shape (§4.7). */
export interface ZoneResponse {
  readonly id: string;
  readonly name: string;
  readonly type: ZoneType;
  readonly center: { readonly latitude: number; readonly longitude: number };
  readonly radiusM: number;
  readonly footprint?: ZoneRecord['footprint'];
  readonly sourceRef?: string;
  readonly weight: number;
  readonly isActive: boolean;
  readonly createdAt: string;
  readonly updatedAt: string;
}

export interface ZoneMutationResponse extends ZoneResponse {
  readonly recompute?: { readonly queued: true; readonly estimatedReports: number };
}

export interface CreateZoneCommand {
  readonly name: string;
  readonly type: ZoneType;
  readonly latitude: number;
  readonly longitude: number;
  readonly radiusM: number;
}

export interface UpdateZoneCommand {
  readonly name?: string;
  readonly type?: ZoneType;
  readonly latitude?: number;
  readonly longitude?: number;
  readonly radiusM?: number;
}

export interface ZonesService {
  list(filter: ZoneListFilter): Promise<ZoneResponse[]>;
  create(actorId: string, input: CreateZoneCommand): Promise<ZoneMutationResponse>;
  update(id: string, input: UpdateZoneCommand): Promise<ZoneMutationResponse>;
  remove(id: string): Promise<ZoneMutationResponse>;
}

export function serializeZone(zone: ZoneRecord): ZoneResponse {
  return {
    id: zone.id,
    name: zone.name,
    type: zone.type,
    center: { latitude: zone.latitude, longitude: zone.longitude },
    radiusM: zone.radiusM,
    ...(zone.footprint === undefined ? {} : { footprint: zone.footprint }),
    ...(zone.sourceRef === undefined ? {} : { sourceRef: zone.sourceRef }),
    weight: zone.weight,
    isActive: zone.isActive,
    createdAt: zone.createdAt.toISOString(),
    updatedAt: zone.updatedAt.toISOString(),
  };
}

function serializeMutation(mutation: ZoneMutation): ZoneMutationResponse {
  return {
    ...serializeZone(mutation.zone),
    ...(mutation.recompute === undefined ? {} : { recompute: mutation.recompute }),
  };
}

export function createZonesService(
  config: PriorityConfig,
  repository: ZonesRepository = new PgZonesRepository(),
): ZonesService {
  const influenceM = config.zoneInfluenceM;
  return {
    async list(filter: ZoneListFilter) {
      return (await repository.list(filter)).map(serializeZone);
    },
    async create(actorId, input) {
      const mutation = await repository.create(
        {
          name: input.name,
          type: input.type,
          latitude: input.latitude,
          longitude: input.longitude,
          radiusM: input.radiusM,
          // Weight is ALWAYS derived from the type; a client value is ignored.
          weight: zoneWeightFor(input.type),
          createdBy: actorId,
        },
        influenceM,
      );
      return serializeMutation(mutation);
    },
    async update(id, input) {
      const patch = {
        ...(input.name === undefined ? {} : { name: input.name }),
        ...(input.type === undefined
          ? {}
          : { type: input.type, weight: zoneWeightFor(input.type) }),
        ...(input.latitude === undefined ? {} : { latitude: input.latitude }),
        ...(input.longitude === undefined ? {} : { longitude: input.longitude }),
        ...(input.radiusM === undefined ? {} : { radiusM: input.radiusM }),
      };
      return serializeMutation(await repository.update(id, patch, influenceM));
    },
    async remove(id) {
      return serializeMutation(await repository.softDelete(id, influenceM));
    },
  };
}

export type { BBox };
