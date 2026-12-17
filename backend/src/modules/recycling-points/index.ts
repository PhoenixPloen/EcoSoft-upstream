import type { Router } from 'express';
import type { Logger } from '../../lib/logger.js';
import type { UsersRepository } from '../auth/users.repository.js';
import {
  createRecyclingPointsRouter,
  type RecyclingPointsRouterDeps,
} from './recycling-points.routes.js';
import type { RecyclingPointsRepository } from './recycling-points.repository.js';
import {
  createRecyclingPointsService,
  type RecyclingPointsService,
} from './recycling-points.service.js';

/** Injectable wiring; hermetic tests replace the router, service or repository. */
export interface RecyclingPointsDependencies {
  readonly router?: Router;
  readonly service?: RecyclingPointsService;
  readonly repository?: RecyclingPointsRepository;
}

export interface RecyclingPointsModuleContext {
  readonly users: UsersRepository;
  readonly jwtSecret: string;
  readonly logger: Logger;
  readonly dependencies?: RecyclingPointsDependencies;
}

/** Side-effect free: no background workers belong here. */
export function createRecyclingPointsModule(context: RecyclingPointsModuleContext): Router {
  const deps = context.dependencies ?? {};
  if (deps.router !== undefined) return deps.router;

  const routerDeps: RecyclingPointsRouterDeps = {
    users: context.users,
    jwtSecret: context.jwtSecret,
    logger: context.logger,
    service: deps.service ?? createRecyclingPointsService(deps.repository),
  };
  return createRecyclingPointsRouter(routerDeps);
}

export type { RecyclingPointsService, RecyclingPointsRepository };
