import type { AppConfig } from '../../src/config/env.js';
import { DEFAULT_PRIORITY_CONFIG } from '../../src/modules/priority/priority.config.js';

/** A fully valid configuration for app-level tests. Never talks to a real server. */
export function buildTestConfig(overrides: Partial<AppConfig> = {}): AppConfig {
  return {
    nodeEnv: 'test',
    port: 3000,
    databaseUrl: 'postgresql://ecosoft:ecosoft@127.0.0.1:5432/ecosoft_test',
    jwtSecret: 'test-only-jwt-secret-with-32-plus-characters',
    s3: {
      endpoint: 'http://127.0.0.1:9000',
      region: 'us-east-1',
      accessKey: 'test-access-key',
      secretKey: 'test-secret-key',
      bucket: 'ecosoft-test',
    },
    publicBaseUrl: 'http://localhost:3000',
    logLevel: 'silent',
    corsOrigins: ['http://localhost:3000'],
    googleWebClientId: 'test-google-web-client-id',
    firebaseServiceAccountJson: '',
    pushDisabled: true,
    priority: DEFAULT_PRIORITY_CONFIG,
    isDevelopment: false,
    isTest: true,
    isProduction: false,
    ...overrides,
  };
}
