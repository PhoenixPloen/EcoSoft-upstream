import type { z } from 'zod';
import { AppError, type ProblemFieldError } from './http-error.js';

/**
 * Parses a request body/query with a Zod schema and maps failures to a 422
 * `VALIDATION_ERROR` problem (the D3 contract). Auth keeps its own copy for
 * historical reasons; both produce the same shape.
 */
export function parseRequest<T extends z.ZodType>(
  schema: T,
  value: unknown,
  detail = 'The request payload or parameters are invalid.',
): z.output<T> {
  const result = schema.safeParse(value);
  if (!result.success) {
    const errors: ProblemFieldError[] = result.error.issues.map((issue) => ({
      path: issue.path.map((segment) => String(segment)).join('.'),
      message: issue.message,
      code: issue.code,
    }));
    throw new AppError('VALIDATION_ERROR', detail, { status: 422, errors });
  }
  return result.data;
}
