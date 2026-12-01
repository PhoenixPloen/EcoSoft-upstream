import { Writable } from 'node:stream';
import { describe, expect, it } from 'vitest';
import { createLogger } from '../src/lib/logger.js';

function captureLogs(): { stream: Writable; lines: string[] } {
  const lines: string[] = [];
  const stream = new Writable({
    write(chunk: Buffer, _encoding, callback) {
      lines.push(chunk.toString());
      callback();
    },
  });
  return { stream, lines };
}

describe('logger', () => {
  it('redacts authorization headers, passwords and tokens', () => {
    const { stream, lines } = captureLogs();
    const logger = createLogger({ nodeEnv: 'test', logLevel: 'info' }, stream);

    logger.info(
      {
        req: { headers: { authorization: 'Bearer super-secret-token', cookie: 'session=abc' } },
        password: 'hunter2',
        token: 'raw-token-value',
        nested: { accessToken: 'nested-secret' },
      },
      'redaction check',
    );

    const output = lines.join('');
    expect(output).toContain('[REDACTED]');
    expect(output).not.toContain('super-secret-token');
    expect(output).not.toContain('hunter2');
    expect(output).not.toContain('raw-token-value');
    expect(output).not.toContain('nested-secret');
    expect(output).not.toContain('session=abc');
  });

  it('emits JSON in non-development environments', () => {
    const { stream, lines } = captureLogs();
    const logger = createLogger({ nodeEnv: 'production', logLevel: 'info' }, stream);

    logger.info({ port: 3000 }, 'starting');

    const entry = JSON.parse(lines.join('')) as Record<string, unknown>;
    expect(entry).toMatchObject({ msg: 'starting', port: 3000, level: 30 });
  });
});
