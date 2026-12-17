import type { NextFunction, Request, Response } from 'express';
import { ZodError } from 'zod';
import type { Logger } from './logger.js';

export const ERROR_CODES = [
  'VALIDATION_ERROR',
  'UNAUTHORIZED',
  'FORBIDDEN',
  'NOT_FOUND',
  'CONFLICT',
  'RATE_LIMITED',
  'INTERNAL',
  // D2 — authentication and session errors.
  'EMAIL_TAKEN',
  'INVALID_CREDENTIALS',
  'ACCOUNT_DISABLED',
  'ACCOUNT_LINK_REQUIRED',
  'TOKEN_REUSED',
  'SESSION_EXPIRED',
  'INVALID_REFRESH_TOKEN',
  'INVALID_GOOGLE_TOKEN',
  'EMAIL_NOT_VERIFIED',
  // D3 — reports, media, zones and priority.
  'INVALID_IMAGE_KEY',
  'IMAGE_NOT_FOUND',
  'INVALID_IMAGE',
  'CATEGORY_INACTIVE',
  'CATEGORY_CONFLICT',
  'STATUS_CONFLICT',
  'INVALID_TRANSITION',
  'ZONE_NOT_FOUND',
  'RECYCLING_POINT_NOT_FOUND',
  'UPLOAD_TOO_LARGE',
  'UNSUPPORTED_MEDIA_TYPE',
] as const;

export type ErrorCode = (typeof ERROR_CODES)[number];

const STATUS_BY_CODE: Record<ErrorCode, number> = {
  VALIDATION_ERROR: 400,
  UNAUTHORIZED: 401,
  FORBIDDEN: 403,
  NOT_FOUND: 404,
  CONFLICT: 409,
  RATE_LIMITED: 429,
  INTERNAL: 500,
  EMAIL_TAKEN: 409,
  INVALID_CREDENTIALS: 401,
  ACCOUNT_DISABLED: 403,
  ACCOUNT_LINK_REQUIRED: 409,
  TOKEN_REUSED: 401,
  SESSION_EXPIRED: 401,
  INVALID_REFRESH_TOKEN: 401,
  INVALID_GOOGLE_TOKEN: 401,
  EMAIL_NOT_VERIFIED: 401,
  INVALID_IMAGE_KEY: 400,
  IMAGE_NOT_FOUND: 404,
  INVALID_IMAGE: 422,
  CATEGORY_INACTIVE: 422,
  CATEGORY_CONFLICT: 409,
  STATUS_CONFLICT: 409,
  INVALID_TRANSITION: 422,
  ZONE_NOT_FOUND: 404,
  RECYCLING_POINT_NOT_FOUND: 404,
  UPLOAD_TOO_LARGE: 413,
  UNSUPPORTED_MEDIA_TYPE: 415,
};

const TITLE_BY_CODE: Record<ErrorCode, string> = {
  VALIDATION_ERROR: 'Validation error',
  UNAUTHORIZED: 'Unauthorized',
  FORBIDDEN: 'Forbidden',
  NOT_FOUND: 'Not found',
  CONFLICT: 'Conflict',
  RATE_LIMITED: 'Too many requests',
  INTERNAL: 'Internal server error',
  EMAIL_TAKEN: 'Email already taken',
  INVALID_CREDENTIALS: 'Invalid credentials',
  ACCOUNT_DISABLED: 'Account disabled',
  ACCOUNT_LINK_REQUIRED: 'Account link required',
  TOKEN_REUSED: 'Token reuse detected',
  SESSION_EXPIRED: 'Session expired',
  INVALID_REFRESH_TOKEN: 'Invalid refresh token',
  INVALID_GOOGLE_TOKEN: 'Invalid Google token',
  EMAIL_NOT_VERIFIED: 'Email not verified',
  INVALID_IMAGE_KEY: 'Invalid image key',
  IMAGE_NOT_FOUND: 'Image not found',
  INVALID_IMAGE: 'Invalid image',
  CATEGORY_INACTIVE: 'Category inactive',
  CATEGORY_CONFLICT: 'Category conflict',
  STATUS_CONFLICT: 'Status conflict',
  INVALID_TRANSITION: 'Invalid transition',
  ZONE_NOT_FOUND: 'Zone not found',
  RECYCLING_POINT_NOT_FOUND: 'Recycling point not found',
  UPLOAD_TOO_LARGE: 'Upload too large',
  UNSUPPORTED_MEDIA_TYPE: 'Unsupported media type',
};

const PROBLEM_TYPE_BASE = 'https://ecosoft.app/problems';

export interface ProblemFieldError {
  readonly path: string;
  readonly message: string;
  readonly code?: string;
}

export interface ProblemDetails {
  readonly type: string;
  readonly title: string;
  readonly status: number;
  readonly detail: string;
  readonly code: ErrorCode;
  readonly traceId: string;
  readonly errors?: readonly ProblemFieldError[];
}

export interface AppErrorOptions {
  status?: number;
  errors?: readonly ProblemFieldError[];
  cause?: unknown;
}

/**
 * An expected, client-safe error. Anything that is not an `AppError` becomes
 * an opaque `INTERNAL` problem so implementation details never leak.
 */
export class AppError extends Error {
  readonly code: ErrorCode;
  readonly status: number;
  readonly errors?: readonly ProblemFieldError[];

  constructor(code: ErrorCode, detail: string, options: AppErrorOptions = {}) {
    super(detail, options.cause === undefined ? undefined : { cause: options.cause });
    this.name = 'AppError';
    this.code = code;
    this.status = options.status ?? STATUS_BY_CODE[code];
    this.errors = options.errors;
  }
}

export function problemType(code: ErrorCode): string {
  return `${PROBLEM_TYPE_BASE}/${code.toLowerCase().replaceAll('_', '-')}`;
}

export function toProblem(
  input: {
    code: ErrorCode;
    status?: number;
    detail: string;
    errors?: readonly ProblemFieldError[];
  },
  traceId: string,
): ProblemDetails {
  return {
    type: problemType(input.code),
    title: TITLE_BY_CODE[input.code],
    status: input.status ?? STATUS_BY_CODE[input.code],
    detail: input.detail,
    code: input.code,
    traceId,
    ...(input.errors && input.errors.length > 0 ? { errors: input.errors } : {}),
  };
}

export function validationProblem(error: ZodError, traceId: string): ProblemDetails {
  const errors: ProblemFieldError[] = error.issues.map((issue) => ({
    path: issue.path.map((segment) => String(segment)).join('.'),
    message: issue.message,
    code: issue.code,
  }));

  return toProblem(
    {
      code: 'VALIDATION_ERROR',
      detail: 'The request payload or parameters are invalid.',
      errors,
    },
    traceId,
  );
}

interface BodyParserError {
  type: string;
  status: number;
  message: string;
}

function isBodyParserError(error: unknown): error is BodyParserError {
  if (typeof error !== 'object' || error === null) {
    return false;
  }
  const candidate = error as Record<string, unknown>;
  return typeof candidate.type === 'string' && typeof candidate.status === 'number';
}

function traceIdOf(req: Request): string {
  return typeof req.id === 'string' && req.id.length > 0 ? req.id : 'unknown';
}

/**
 * Express error middleware. Converts known errors to RFC 9457 problem
 * documents and never includes stack traces in responses.
 */
export function createErrorHandler(logger: Logger) {
  return (error: unknown, req: Request, res: Response, next: NextFunction): void => {
    if (res.headersSent) {
      next(error);
      return;
    }

    const traceId = traceIdOf(req);

    if (error instanceof AppError) {
      if (error.status >= 500) {
        logger.error({ err: error, traceId }, 'request failed with application error');
      } else {
        logger.debug({ code: error.code, traceId }, 'request failed with application error');
      }
      sendProblem(
        res,
        toProblem(
          {
            code: error.code,
            status: error.status,
            detail: error.message,
            errors: error.errors,
          },
          traceId,
        ),
      );
      return;
    }

    if (error instanceof ZodError) {
      logger.debug({ traceId }, 'request validation failed');
      sendProblem(res, validationProblem(error, traceId));
      return;
    }

    if (isBodyParserError(error) && error.type === 'entity.parse.failed') {
      logger.debug({ traceId }, 'malformed JSON body');
      sendProblem(
        res,
        toProblem(
          { code: 'VALIDATION_ERROR', status: 400, detail: 'Malformed JSON request body.' },
          traceId,
        ),
      );
      return;
    }

    if (isBodyParserError(error) && error.type === 'entity.too.large') {
      logger.debug({ traceId }, 'request body too large');
      sendProblem(
        res,
        toProblem(
          {
            code: 'VALIDATION_ERROR',
            status: 413,
            detail: 'Request body exceeds the 1 MB limit.',
          },
          traceId,
        ),
      );
      return;
    }

    logger.error({ err: error, traceId }, 'unhandled request error');
    sendProblem(
      res,
      toProblem({ code: 'INTERNAL', detail: 'An unexpected error occurred.' }, traceId),
    );
  };
}

function sendProblem(res: Response, problem: ProblemDetails): void {
  res.status(problem.status).type('application/problem+json').json(problem);
}
