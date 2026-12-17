-- 013_recycling_points.sql
-- Recycling points: municipal-managed collection sites, citizen-visible on the
-- map. Materials reuse the existing catalog (waste stream codes and category
-- ids); there is no free-text material and no effect on priority.
--
-- Immutable migration: never edit after it has been applied in an environment.

CREATE TABLE recycling_points (
  id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
  name text NOT NULL CHECK (char_length(name) BETWEEN 3 AND 80),
  type text NOT NULL CHECK (type IN ('contenedor','centro_acopio','punto_movil')),
  location geography(Point, 4326) NOT NULL,
  address text CHECK (char_length(address) <= 200),
  schedule text CHECK (char_length(schedule) <= 200),
  accepted_streams text[] NOT NULL DEFAULT '{}',
  accepted_category_ids int[] NOT NULL DEFAULT '{}',
  is_active boolean NOT NULL DEFAULT true,
  created_by uuid NOT NULL REFERENCES users(id),
  created_at timestamptz NOT NULL DEFAULT now(),
  updated_at timestamptz NOT NULL DEFAULT now(),
  CONSTRAINT recycling_points_has_material
    CHECK (cardinality(accepted_streams) + cardinality(accepted_category_ids) > 0)
);

CREATE INDEX recycling_points_location_gix ON recycling_points USING gist (location);
CREATE INDEX recycling_points_active_idx ON recycling_points (is_active);
CREATE INDEX recycling_points_streams_gin ON recycling_points USING gin (accepted_streams);
CREATE INDEX recycling_points_categories_gin ON recycling_points USING gin (accepted_category_ids);

CREATE TRIGGER recycling_points_set_updated_at BEFORE UPDATE ON recycling_points
  FOR EACH ROW EXECUTE FUNCTION set_updated_at();

COMMENT ON TABLE recycling_points IS
  'Recycling points managed by the municipality. Read-only for citizens; no priority recomputation is enqueued.';
COMMENT ON COLUMN recycling_points.accepted_streams IS
  'Subset of the five normative waste_streams codes (non-free text).';
COMMENT ON COLUMN recycling_points.accepted_category_ids IS
  'Subset of the active operational category ids; validated in the write transaction.';
