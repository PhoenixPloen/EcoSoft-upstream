import { describe, expect, it } from 'vitest';
import { loadConfig, parseConfig, resetConfigCache } from '../src/config/env.js';

function validEnv(): Record<string, string> {
  return {
    NODE_ENV: 'test',
    DATABASE_URL: 'postgresql://ecosoft:ecosoft@localhost:5432/ecosoft',
    JWT_SECRET: 'a'.repeat(32),
    S3_ENDPOINT: 'http://localhost:9000',
    S3_REGION: 'us-east-1',
    S3_ACCESS_KEY: 'access',
    S3_SECRET_KEY: 'secret',
    S3_BUCKET: 'ecosoft-dev',
  };
}

describe('parseConfig', () => {
  it('applies development-safe defaults', () => {
    const config = parseConfig(validEnv());

    expect(config.port).toBe(3000);
    expect(config.nodeEnv).toBe('test');
    expect(config.publicBaseUrl).toBe('http://localhost:3000');
    expect(config.corsOrigins).toEqual(['http://localhost:3000']);
    expect(config.logLevel).toBe('info');
    expect(config.s3.region).toBe('us-east-1');
    expect(config.isProduction).toBe(false);
  });

  it('normalizes a comma-separated CORS allowlist', () => {
    const config = parseConfig({
      ...validEnv(),
      CORS_ORIGINS: 'http://localhost:3000, https://admin.ecosoft.app ',
    });

    expect(config.corsOrigins).toEqual(['http://localhost:3000', 'https://admin.ecosoft.app']);
  });

  it('fails fast when required variables are missing', () => {
    const env = validEnv();
    delete env.JWT_SECRET;

    expect(() => parseConfig(env)).toThrowError(/Missing required variables: JWT_SECRET/);
  });

  it('rejects a JWT secret shorter than 32 characters', () => {
    expect(() => parseConfig({ ...validEnv(), JWT_SECRET: 'too-short' })).toThrowError(
      /JWT_SECRET must be at least 32 characters/,
    );
  });

  it('rejects an invalid PUBLIC_BASE_URL', () => {
    expect(() => parseConfig({ ...validEnv(), PUBLIC_BASE_URL: 'not-a-url' })).toThrowError(
      /PUBLIC_BASE_URL/,
    );
  });

  it('rejects a non-numeric PORT', () => {
    expect(() => parseConfig({ ...validEnv(), PORT: 'abc' })).toThrowError(/PORT/);
  });

  it('rejects a non-postgres DATABASE_URL', () => {
    expect(() =>
      parseConfig({ ...validEnv(), DATABASE_URL: 'mysql://localhost:3306/ecosoft' }),
    ).toThrowError(/DATABASE_URL must be a postgres/);
  });

  it('rejects wildcard CORS origins', () => {
    expect(() => parseConfig({ ...validEnv(), CORS_ORIGINS: '*' })).toThrowError(/wildcard/);
  });
});

describe('loadConfig', () => {
  it('reads process.env and caches the validated result', () => {
    resetConfigCache();
    const first = loadConfig();
    const second = loadConfig();

    expect(first.jwtSecret.length).toBeGreaterThanOrEqual(32);
    expect(second).toBe(first);
  });
});
