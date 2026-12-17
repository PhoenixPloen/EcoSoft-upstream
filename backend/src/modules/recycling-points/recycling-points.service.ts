import {
  PgRecyclingPointsRepository,
  type CreateRecyclingPointInput,
  type RecyclingPointListFilter,
  type RecyclingPointRecord,
  type RecyclingPointType,
  type RecyclingPointsRepository,
  type UpdateRecyclingPointInput,
} from './recycling-points.repository.js';

/** Recycling point API shape (camelCase, ISO-8601 UTC timestamps). */
export interface RecyclingPointResponse {
  readonly id: string;
  readonly name: string;
  readonly type: RecyclingPointType;
  readonly location: { readonly latitude: number; readonly longitude: number };
  readonly address: string | null;
  readonly schedule: string | null;
  readonly acceptedStreams: readonly string[];
  readonly acceptedCategoryIds: readonly number[];
  readonly isActive: boolean;
  readonly sourceUrl?: string;
  readonly createdAt: string;
  readonly updatedAt: string;
}

export interface CreateRecyclingPointCommand {
  readonly name: string;
  readonly type: RecyclingPointType;
  readonly latitude: number;
  readonly longitude: number;
  readonly address?: string | null;
  readonly schedule?: string | null;
  readonly acceptedStreams: readonly string[];
  readonly acceptedCategoryIds: readonly number[];
}

export interface UpdateRecyclingPointCommand {
  readonly name?: string;
  readonly type?: RecyclingPointType;
  readonly latitude?: number;
  readonly longitude?: number;
  readonly address?: string | null;
  readonly schedule?: string | null;
  readonly acceptedStreams?: readonly string[];
  readonly acceptedCategoryIds?: readonly number[];
}

export interface RecyclingPointsService {
  list(filter: RecyclingPointListFilter): Promise<RecyclingPointResponse[]>;
  create(actorId: string, input: CreateRecyclingPointCommand): Promise<RecyclingPointResponse>;
  update(id: string, input: UpdateRecyclingPointCommand): Promise<RecyclingPointResponse>;
  remove(id: string): Promise<RecyclingPointResponse>;
}

function dedupe<T>(values: readonly T[]): T[] {
  return [...new Set(values)];
}

export function serializeRecyclingPoint(point: RecyclingPointRecord): RecyclingPointResponse {
  return {
    id: point.id,
    name: point.name,
    type: point.type,
    location: { latitude: point.latitude, longitude: point.longitude },
    address: point.address,
    schedule: point.schedule,
    acceptedStreams: [...point.acceptedStreams],
    acceptedCategoryIds: [...point.acceptedCategoryIds],
    isActive: point.isActive,
    ...(point.sourceUrl === undefined ? {} : { sourceUrl: point.sourceUrl }),
    createdAt: point.createdAt.toISOString(),
    updatedAt: point.updatedAt.toISOString(),
  };
}

/**
 * Pure service: normalizes material arrays (dedupe, preserve order) before
 * handing the write to the repository. There is no weight, queue or priority
 * job anywhere in this module.
 */
export function createRecyclingPointsService(
  repository: RecyclingPointsRepository = new PgRecyclingPointsRepository(),
): RecyclingPointsService {
  return {
    async list(filter) {
      return (await repository.list(filter)).map(serializeRecyclingPoint);
    },
    async create(actorId, input) {
      const create: CreateRecyclingPointInput = {
        name: input.name,
        type: input.type,
        latitude: input.latitude,
        longitude: input.longitude,
        address: input.address ?? null,
        schedule: input.schedule ?? null,
        acceptedStreams: dedupe(input.acceptedStreams),
        acceptedCategoryIds: dedupe(input.acceptedCategoryIds),
        createdBy: actorId,
      };
      return serializeRecyclingPoint(await repository.create(create));
    },
    async update(id, input) {
      const patch: UpdateRecyclingPointInput = {
        ...(input.name === undefined ? {} : { name: input.name }),
        ...(input.type === undefined ? {} : { type: input.type }),
        ...(input.latitude === undefined ? {} : { latitude: input.latitude }),
        ...(input.longitude === undefined ? {} : { longitude: input.longitude }),
        ...(input.address === undefined ? {} : { address: input.address }),
        ...(input.schedule === undefined ? {} : { schedule: input.schedule }),
        ...(input.acceptedStreams === undefined
          ? {}
          : { acceptedStreams: dedupe(input.acceptedStreams) }),
        ...(input.acceptedCategoryIds === undefined
          ? {}
          : { acceptedCategoryIds: dedupe(input.acceptedCategoryIds) }),
      };
      return serializeRecyclingPoint(await repository.update(id, patch));
    },
    async remove(id) {
      return serializeRecyclingPoint(await repository.softDelete(id));
    },
  };
}
