import { Router, type Request } from 'express';
import { z } from 'zod';
import { AppError } from '../../lib/http-error.js';
import { parseRequest } from '../../lib/validation.js';
import { createRequireAuth } from '../auth/middleware.js';
import type { UsersRepository } from '../auth/users.repository.js';
import { DeviceRegistrationRequestSchema } from './notifications.schemas.js';
import {
  PgNotificationsRepository,
  type NotificationsRepository,
} from './notifications.repository.js';

export interface NotificationsRouterDeps {
  readonly users: UsersRepository;
  readonly jwtSecret: string;
  readonly repository?: NotificationsRepository;
}

function authenticatedId(req: Request): string {
  const user = req.authUser;
  if (user === undefined) {
    throw new AppError('UNAUTHORIZED', 'Missing bearer token.');
  }
  return user.id;
}

const ListQuerySchema = z.object({
  page: z.coerce.number().int().min(1).default(1),
  pageSize: z.coerce.number().int().min(1).max(100).default(20),
});

function firstParam(value: string | string[] | undefined): string {
  return Array.isArray(value) ? (value[0] ?? '') : (value ?? '');
}

/** D8 HTTP surface, mounted at `/v1` by `createApp`. */
export function createNotificationsRouter(deps: NotificationsRouterDeps): Router {
  const requireAuth = createRequireAuth({ users: deps.users, jwtSecret: deps.jwtSecret });
  const repository = deps.repository ?? new PgNotificationsRepository();

  const router = Router();

  router.post('/devices', requireAuth, async (req, res) => {
    const body = parseRequest(DeviceRegistrationRequestSchema, req.body);
    await repository.registerDevice(authenticatedId(req), {
      fcmToken: body.fcmToken,
      ...(body.platform === undefined ? {} : { platform: body.platform }),
    });
    res.status(204).end();
  });

  router.delete('/devices/:token', requireAuth, async (req, res) => {
    const token = firstParam(req.params.token);
    if (token.length < 10 || token.length > 4096) {
      throw new AppError('VALIDATION_ERROR', 'The device token is invalid.', {
        status: 422,
        errors: [{ path: 'token', message: 'must be between 10 and 4096 characters' }],
      });
    }
    await repository.deactivateDevice(authenticatedId(req), token);
    res.status(204).end();
  });

  router.get('/notifications', requireAuth, async (req, res) => {
    const query = parseRequest(ListQuerySchema, req.query);
    const result = await repository.list(authenticatedId(req), query.page, query.pageSize);
    res.status(200).json({
      items: result.items.map((item) => ({
        ...item,
        readAt: item.readAt?.toISOString() ?? null,
        createdAt: item.createdAt.toISOString(),
      })),
      page: result.page,
      pageSize: result.pageSize,
      total: result.total,
      unreadCount: result.unreadCount,
    });
  });

  router.patch('/notifications/:id/read', requireAuth, async (req, res) => {
    const parsed = z.uuid().safeParse(firstParam(req.params.id));
    if (!parsed.success) {
      throw new AppError('VALIDATION_ERROR', 'The notification id must be a UUID.', {
        status: 422,
        errors: [{ path: 'id', message: 'must be a UUID' }],
      });
    }
    const updated = await repository.markRead(authenticatedId(req), parsed.data);
    if (!updated) {
      throw new AppError('NOT_FOUND', 'The requested notification does not exist.');
    }
    res.status(204).end();
  });

  router.post('/notifications/read-all', requireAuth, async (req, res) => {
    await repository.markAllRead(authenticatedId(req));
    res.status(204).end();
  });

  router.get('/notifications/unread-count', requireAuth, async (req, res) => {
    const count = await repository.unreadCount(authenticatedId(req));
    res.status(200).json({ count });
  });

  return router;
}
