import { describe, expect, it } from 'vitest';
import { statusNotificationCopy } from '../src/modules/notifications/notifications.copy.js';
import { MAX_ATTEMPTS, backoffSeconds } from '../src/modules/notifications/notifications.jobs.js';
import { createFirebaseSender } from '../src/modules/notifications/fcm.sender.js';

describe('status notification copy', () => {
  it('uses the civic copy per status and category', () => {
    expect(statusNotificationCopy('en_atencion', 'Escombros')).toEqual({
      title: 'Tu reporte está en atención',
      body: 'Tu reporte de Escombros pasó a En atención.',
    });
    expect(statusNotificationCopy('resuelto', 'Papel y cartón')).toEqual({
      title: 'Tu reporte fue resuelto',
      body: 'Gracias por reportar. El punto de Papel y cartón fue atendido.',
    });
    expect(statusNotificationCopy('pendiente', 'Pilas')).toEqual({
      title: 'Tu reporte volvió a pendiente',
      body: 'Tu reporte de Pilas está nuevamente pendiente de atención.',
    });
  });

  it('never leaks coordinates or address-like content', () => {
    for (const status of ['pendiente', 'en_atencion', 'resuelto'] as const) {
      const copy = statusNotificationCopy(status, 'Escombros');
      expect(copy.body).not.toMatch(/\d+\.\d+/);
      expect(copy.body.toLowerCase()).not.toContain('calle');
    }
  });
});

describe('outbox backoff', () => {
  it('follows 30s/1m/5m/15m and gives up at MAX_ATTEMPTS', () => {
    expect(backoffSeconds(1)).toBe(30);
    expect(backoffSeconds(2)).toBe(60);
    expect(backoffSeconds(3)).toBe(300);
    expect(backoffSeconds(4)).toBe(900);
    expect(backoffSeconds(MAX_ATTEMPTS)).toBeNull();
    expect(backoffSeconds(MAX_ATTEMPTS + 3)).toBeNull();
  });
});

describe('firebase sender', () => {
  it('is disabled without a parseable service account', () => {
    expect(createFirebaseSender('')).toBeNull();
    expect(createFirebaseSender('not-json')).toBeNull();
    expect(createFirebaseSender('{}')).toBeNull();
    expect(
      createFirebaseSender(JSON.stringify({ project_id: 'p', client_email: 'a@b.c' })),
    ).toBeNull();
  });

  it('accepts a structurally valid service account', () => {
    const sender = createFirebaseSender(
      JSON.stringify({
        project_id: 'ecosoft',
        client_email: 'push@ecosoft.iam.gserviceaccount.com',
        private_key: '-----BEGIN PRIVATE KEY-----\nMII\n-----END PRIVATE KEY-----\n',
      }),
    );
    expect(sender).not.toBeNull();
    // Sending without valid credentials fails and maps to AUTH/RETRYABLE; the
    // worker treats both as non-token errors, so we only assert no throw.
  });
});
