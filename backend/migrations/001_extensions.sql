-- 001_extensions.sql
-- Required PostgreSQL extensions for EcoSoft.
-- Immutable migration: never edit after it has been applied in an environment.

CREATE EXTENSION IF NOT EXISTS postgis;
CREATE EXTENSION IF NOT EXISTS pgcrypto;
CREATE EXTENSION IF NOT EXISTS citext;
