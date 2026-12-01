-- 003_refresh_tokens.sql
-- D2 (Identidad y acceso): authentication support schema.
--
-- Adds `users.is_active` (account deactivation) and the `refresh_tokens` table
-- backing opaque rotating refresh tokens. Only SHA-256 hashes of refresh
-- tokens are stored (`token_hash` bytea) — never the plaintext token.
--
-- Immutable migration: never edit after it has been applied in an environment.

ALTER TABLE users ADD COLUMN is_active boolean NOT NULL DEFAULT true;

CREATE TABLE refresh_tokens (
  id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
  user_id uuid NOT NULL REFERENCES users (id) ON DELETE CASCADE,
  token_hash bytea NOT NULL,
  family_id uuid NOT NULL,
  expires_at timestamptz NOT NULL,
  revoked_at timestamptz,
  replaced_by uuid REFERENCES refresh_tokens (id),
  user_agent text,
  created_at timestamptz NOT NULL DEFAULT now()
);

CREATE UNIQUE INDEX refresh_tokens_token_hash_uq ON refresh_tokens (token_hash);
CREATE INDEX refresh_tokens_user_expires_idx ON refresh_tokens (user_id, expires_at);
CREATE INDEX refresh_tokens_family_idx ON refresh_tokens (family_id);
