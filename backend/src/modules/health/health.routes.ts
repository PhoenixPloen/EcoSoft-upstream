import { Router } from 'express';
import { safeCheck, toComponentHealth, type ComponentCheck } from '../../lib/health.js';

export interface HealthCheckers {
  checkDatabase: () => Promise<ComponentCheck>;
  checkStorage: () => Promise<ComponentCheck>;
}

/** Operational endpoints: liveness and dependency readiness. */
export function createHealthRouter(checkers: HealthCheckers): Router {
  const router = Router();

  router.get('/healthz', (_req, res) => {
    res.status(200).json({ status: 'ok' });
  });

  router.get('/readyz', async (_req, res) => {
    const [database, storage] = await Promise.all([
      safeCheck(checkers.checkDatabase),
      safeCheck(checkers.checkStorage),
    ]);

    const ready = database.ok && storage.ok;
    res.status(ready ? 200 : 503).json({
      status: ready ? 'ok' : 'degraded',
      checks: {
        database: toComponentHealth(database),
        storage: toComponentHealth(storage),
      },
    });
  });

  return router;
}
