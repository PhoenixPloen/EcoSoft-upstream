-- 005_zones_priority_jobs.sql
-- D3: sensitive zones and the asynchronous recomputation queue.
--
-- Deviations from the plan table, documented here:
--   * `priority_jobs.type` also accepts 'cluster_recompute' so peer
--     recomputation can be queued (the synchronous path covers the current
--     cluster; the job exists for repair/backfill and worker symmetry).
--   * `priority_jobs.cluster_id` references the cluster for that job type.
--   * `priority_jobs.attempts` enforces the 3-attempt retry budget.
--
-- Immutable migration: never edit after it has been applied in an environment.

CREATE TABLE sensitive_zones (
  id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
  name text NOT NULL CHECK (char_length(name) BETWEEN 3 AND 80),
  type text NOT NULL CHECK (type IN ('colegio', 'cuerpo_agua', 'centro_salud', 'otro')),
  center geography(Point, 4326) NOT NULL,
  radius_m int NOT NULL CHECK (radius_m BETWEEN 20 AND 500),
  weight numeric(3, 2) NOT NULL CHECK (weight >= 0 AND weight <= 1),
  is_active boolean NOT NULL DEFAULT true,
  created_by uuid NOT NULL REFERENCES users (id),
  created_at timestamptz NOT NULL DEFAULT now(),
  updated_at timestamptz NOT NULL DEFAULT now()
);

CREATE INDEX sensitive_zones_center_gix ON sensitive_zones USING gist (center);
CREATE INDEX sensitive_zones_active_idx ON sensitive_zones (is_active);

CREATE TRIGGER sensitive_zones_set_updated_at
BEFORE UPDATE ON sensitive_zones
FOR EACH ROW
EXECUTE FUNCTION set_updated_at();

COMMENT ON TABLE sensitive_zones IS
  'Sensitive receptors (schools, water bodies, health centres). Weight is derived from type by the server; clients never send it.';
COMMENT ON COLUMN sensitive_zones.weight IS
  'cuerpo_agua=1.00, colegio=0.90, centro_salud=0.80, otro=0.60. Server-owned.';

CREATE TABLE priority_jobs (
  id bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
  type text NOT NULL
    CHECK (type IN ('zone_recompute', 'cluster_recompute', 'nightly_recompute')),
  zone_id uuid REFERENCES sensitive_zones (id) ON DELETE SET NULL,
  cluster_id uuid REFERENCES report_clusters (id) ON DELETE SET NULL,
  status text NOT NULL DEFAULT 'pending'
    CHECK (status IN ('pending', 'running', 'done', 'failed')),
  affected_count int NOT NULL DEFAULT 0 CHECK (affected_count >= 0),
  attempts int NOT NULL DEFAULT 0 CHECK (attempts >= 0),
  error text,
  created_at timestamptz NOT NULL DEFAULT now(),
  started_at timestamptz,
  finished_at timestamptz
);

CREATE INDEX priority_jobs_pending_idx ON priority_jobs (status, created_at);
CREATE INDEX priority_jobs_zone_idx ON priority_jobs (zone_id);

COMMENT ON TABLE priority_jobs IS
  'Recomputation queue drained by the worker started in server.ts (never in createApp or tests). FOR UPDATE SKIP LOCKED + 3 attempts.';
