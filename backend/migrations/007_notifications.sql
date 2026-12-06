-- 007_notifications.sql
-- D8: device tokens, in-app notifications and the FCM outbox.
--
-- The aviso (notifications row) is created inside the same transaction that
-- changes a report status; the outbox row is drained by the worker started
-- from server.ts. Immutable migration: never edit after it has been applied.

CREATE TABLE device_tokens (
  id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
  user_id uuid NOT NULL REFERENCES users (id) ON DELETE CASCADE,
  fcm_token text NOT NULL UNIQUE,
  platform text NOT NULL DEFAULT 'android' CHECK (platform IN ('android')),
  created_at timestamptz NOT NULL DEFAULT now(),
  last_seen_at timestamptz NOT NULL DEFAULT now(),
  is_active boolean NOT NULL DEFAULT true
);

CREATE INDEX device_tokens_user_active_idx ON device_tokens (user_id) WHERE is_active;

COMMENT ON TABLE device_tokens IS
  'FCM registration tokens per user/device. Upsert by fcm_token; a token is reassigned when a different user logs in on the same device.';

CREATE TABLE notifications (
  id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
  user_id uuid NOT NULL REFERENCES users (id) ON DELETE CASCADE,
  report_id uuid REFERENCES reports (id) ON DELETE CASCADE,
  type text NOT NULL CHECK (type IN ('report_status')),
  title text NOT NULL,
  body text NOT NULL,
  data jsonb NOT NULL DEFAULT '{}'::jsonb,
  read_at timestamptz,
  created_at timestamptz NOT NULL DEFAULT now()
);

CREATE INDEX notifications_user_recent_idx ON notifications (user_id, created_at DESC);
CREATE INDEX notifications_user_unread_idx ON notifications (user_id) WHERE read_at IS NULL;

COMMENT ON TABLE notifications IS
  'In-app notification inbox. Content is civic and generic: never coordinates, exact address or municipal identity.';

CREATE TABLE notification_outbox (
  id bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
  notification_id uuid NOT NULL REFERENCES notifications (id) ON DELETE CASCADE,
  status text NOT NULL DEFAULT 'pending' CHECK (status IN ('pending', 'sent', 'failed')),
  attempts int NOT NULL DEFAULT 0 CHECK (attempts >= 0),
  next_attempt_at timestamptz NOT NULL DEFAULT now(),
  error text,
  created_at timestamptz NOT NULL DEFAULT now(),
  sent_at timestamptz
);

CREATE INDEX notification_outbox_due_idx ON notification_outbox (status, next_attempt_at);

COMMENT ON TABLE notification_outbox IS
  'Transactional outbox drained by the FCM worker. Push failures never roll back the status change that created the notification.';
