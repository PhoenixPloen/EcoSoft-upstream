import { pino, type DestinationStream, type Logger } from 'pino';
import type { AppConfig } from '../config/env.js';

export type { Logger };

const REDACT_PATHS = [
  'req.headers.authorization',
  'req.headers.cookie',
  'res.headers["set-cookie"]',
  'authorization',
  'password',
  'passwordHash',
  'token',
  'accessToken',
  'refreshToken',
  'idToken',
  '*.authorization',
  '*.password',
  '*.passwordHash',
  '*.token',
  '*.accessToken',
  '*.refreshToken',
  '*.idToken',
];

/**
 * Creates the application logger.
 *
 * Pretty output and pretty error serializers are development-only; production
 * writes newline-delimited JSON for log aggregation. Sensitive fields are
 * always redacted.
 */
export function createLogger(
  config: Pick<AppConfig, 'nodeEnv' | 'logLevel'>,
  destination?: DestinationStream,
): Logger {
  const baseOptions = {
    level: config.logLevel,
    base: { service: 'ecosoft-api' },
    redact: { paths: REDACT_PATHS, censor: '[REDACTED]' },
  };

  const options =
    destination === undefined && config.nodeEnv === 'development'
      ? {
          ...baseOptions,
          transport: {
            target: 'pino-pretty',
            options: {
              colorize: true,
              translateTime: 'SYS:standard',
              ignore: 'pid,hostname,service',
            },
          },
        }
      : baseOptions;

  return destination === undefined ? pino(options) : pino(options, destination);
}

/** A logger that discards everything. Useful for tests with injected deps. */
export function silentLogger(): Logger {
  return pino({ level: 'silent' });
}
