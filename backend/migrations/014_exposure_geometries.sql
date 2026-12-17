-- Optional report extent and imported sensitive-zone footprints.
ALTER TABLE reports
  ADD COLUMN extent geography(LineString, 4326),
  ADD COLUMN footprint geography
    GENERATED ALWAYS AS (COALESCE(extent::geography, geom::geography)) STORED;
CREATE INDEX reports_footprint_gix ON reports USING gist (footprint);

ALTER TABLE sensitive_zones
  ADD COLUMN footprint geography(MultiPolygon, 4326),
  ADD COLUMN source_ref text UNIQUE;
CREATE INDEX sensitive_zones_footprint_gix ON sensitive_zones USING gist (footprint)
  WHERE is_active AND footprint IS NOT NULL;

-- A manually configured zone keeps its original centre and radius.
CREATE FUNCTION ecosoft_zone_within(
  subject geography, area geography, centre geography, radius_m integer, influence_m integer
) RETURNS boolean LANGUAGE sql IMMUTABLE PARALLEL SAFE AS $$
  SELECT CASE WHEN area IS NULL THEN ST_DWithin(subject, centre, radius_m + influence_m)
              ELSE ST_DWithin(subject, area, influence_m) END
$$;
