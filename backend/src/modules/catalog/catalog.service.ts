import type { PriorityConfig } from '../priority/priority.config.js';
import type { CatalogRepository } from './catalog.repository.js';
import { PgCatalogRepository } from './catalog.repository.js';
import {
  serializeCategory,
  serializeStream,
  type CategoryResponse,
  type StreamResponse,
} from '../reports/serializers.js';

/** Catalog read service (§4.1). Cached by clients together with the streams. */
export interface CatalogService {
  listCategories(): Promise<CategoryResponse[]>;
  listStreams(): Promise<StreamResponse[]>;
}

export function createCatalogService(
  config: PriorityConfig,
  repository: CatalogRepository = new PgCatalogRepository(),
): CatalogService {
  return {
    async listCategories() {
      const categories = await repository.listCategories();
      return categories.map((category) => serializeCategory(category, config));
    },
    async listStreams() {
      const streams = await repository.listStreams();
      return streams.map(serializeStream);
    },
  };
}
