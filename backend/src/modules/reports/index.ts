import type { Router } from 'express';
import type { AppConfig } from '../../config/env.js';
import type { Logger } from '../../lib/logger.js';
import type { UsersRepository } from '../auth/users.repository.js';
import { PgCatalogRepository } from '../catalog/catalog.repository.js';
import { createCatalogService, type CatalogService } from '../catalog/catalog.service.js';
import { createPriorityService } from '../priority/priority.service.js';
import { createReportsRouter } from './reports.routes.js';
import { createReportsService, type ReportsService } from './reports.service.js';
import {
  createMediaService,
  createUploadsService,
  type MediaService,
  type UploadsService,
} from './media.service.js';
import { createStorageService, type StorageService } from './storage.service.js';
import type { ZonesService } from '../zones/zones.service.js';
import { createZonesService } from '../zones/zones.service.js';
import { PgZonesRepository } from '../zones/zones.repository.js';

/**
 * Injectable D3 wiring. Every part defaults to its PostgreSQL/MinIO
 * implementation; hermetic tests replace the whole router or individual
 * services with fakes.
 */
export interface ReportsDependencies {
  /** Replaces the complete D3 router mounted at `/v1`. */
  readonly router?: Router;
  readonly catalog?: CatalogService;
  readonly uploads?: UploadsService;
  readonly reports?: ReportsService;
  readonly zones?: ZonesService;
  readonly media?: MediaService;
  readonly storage?: StorageService;
}

export interface ReportsModuleContext {
  readonly config: AppConfig;
  readonly logger: Logger;
  readonly users: UsersRepository;
  readonly jwtSecret: string;
  readonly dependencies?: ReportsDependencies;
}

export function createReportsModule(context: ReportsModuleContext): Router {
  const deps = context.dependencies ?? {};
  if (deps.router !== undefined) return deps.router;

  const priority = createPriorityService(context.config.priority);
  const storage = deps.storage ?? createStorageService(context.config);
  const catalogRepository = new PgCatalogRepository();

  const catalog = deps.catalog ?? createCatalogService(context.config.priority, catalogRepository);
  const reports =
    deps.reports ??
    createReportsService({
      catalog: catalogRepository,
      storage,
      priority,
      logger: context.logger,
    });
  const zones = deps.zones ?? createZonesService(context.config.priority, new PgZonesRepository());

  return createReportsRouter({
    config: context.config,
    logger: context.logger,
    users: context.users,
    jwtSecret: context.jwtSecret,
    catalog,
    uploads: deps.uploads ?? createUploadsService(storage),
    reports,
    zones,
    media: deps.media ?? createMediaService(storage),
  });
}

export type { ReportsService, ZonesService, CatalogService, UploadsService, MediaService };
