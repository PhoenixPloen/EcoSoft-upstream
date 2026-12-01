-- 002_initial_schema.sql
-- Minimal D1 schema: identity + normative waste catalog.
--
-- D2 extends `users` (refresh_tokens, profile fields, auth constraints) and
-- D3 adds `reports`, `report_clusters`, `sensitive_zones`, status history and
-- everything PostGIS-related. This migration intentionally does NOT create
-- those tables so each deliverable owns its own schema evolution.
--
-- Immutable migration: never edit after it has been applied in an environment.

CREATE TYPE user_role AS ENUM ('citizen', 'municipal', 'admin');

CREATE OR REPLACE FUNCTION set_updated_at()
RETURNS trigger
LANGUAGE plpgsql
AS $$
BEGIN
  NEW.updated_at = now();
  RETURN NEW;
END;
$$;

CREATE TABLE users (
  id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
  email citext NOT NULL UNIQUE,
  password_hash text,
  google_sub text UNIQUE,
  display_name text NOT NULL,
  role user_role NOT NULL DEFAULT 'citizen',
  created_at timestamptz NOT NULL DEFAULT now(),
  updated_at timestamptz NOT NULL DEFAULT now()
);

CREATE TRIGGER users_set_updated_at
BEFORE UPDATE ON users
FOR EACH ROW
EXECUTE FUNCTION set_updated_at();

CREATE TABLE waste_streams (
  code citext PRIMARY KEY,
  name text NOT NULL,
  color_token text NOT NULL,
  sort_order integer NOT NULL DEFAULT 0
);

CREATE TABLE categories (
  id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
  code citext NOT NULL UNIQUE,
  name text NOT NULL,
  stream_code citext NOT NULL REFERENCES waste_streams (code),
  type_weight integer NOT NULL CHECK (type_weight BETWEEN 0 AND 100),
  examples text[] NOT NULL DEFAULT '{}',
  created_at timestamptz NOT NULL DEFAULT now()
);
