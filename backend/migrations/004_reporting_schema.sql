-- 004_reporting_schema.sql
-- D3 (Reportes, zonas y priorización): normative catalog + reporting schema.
--
-- Two orthogonal axes are kept:
--   * waste_streams — where the waste goes (DL 1278 + NTP 900.058:2019 colors)
--   * categories    — what the residue is and how urgent it is (operational)
--
-- `categories.type_weight` is an operational, server-owned judgement (health and
-- environmental risk, leachates/vectors, volume/obstruction, recyclability),
-- NOT a value taken from the norm. Clients never send it. It is versioned with
-- the priority engine (PRIORITY_CONFIG_VERSION).
--
-- Immutable migration: never edit after it has been applied in an environment.

-- ---------------------------------------------------------------------------
-- Normative streams: keep code/name/color_token/sort_order and add the fields
-- the citizen catalog needs.
-- ---------------------------------------------------------------------------

ALTER TABLE waste_streams
  ADD COLUMN color_label text NOT NULL DEFAULT '',
  ADD COLUMN description text NOT NULL DEFAULT '',
  ADD COLUMN examples text[] NOT NULL DEFAULT '{}';

ALTER TABLE waste_streams ALTER COLUMN color_label DROP DEFAULT;
ALTER TABLE waste_streams ALTER COLUMN description DROP DEFAULT;

-- D1 seeded the hyphenated spelling; the normative code uses an underscore.
DELETE FROM waste_streams WHERE code = 'no-aprovechable';

INSERT INTO waste_streams (code, name, color_label, color_token, description, examples, sort_order)
VALUES
  (
    'aprovechable',
    'Aprovechables',
    'verde',
    'stream-green',
    'Residuos que pueden reincorporarse a un ciclo productivo mediante reciclaje o valorización.',
    ARRAY['Papel y cartón', 'Vidrio', 'Plástico', 'Textiles', 'Madera', 'Cuero', 'Metales como latas'],
    1
  ),
  (
    'no_aprovechable',
    'No aprovechables',
    'negro',
    'stream-black',
    'Residuos que no tienen un circuito de valorización y se disponen en relleno sanitario.',
    ARRAY['Papel encerado o metalizado', 'Cerámicos', 'Colillas', 'Residuos sanitarios como pañales'],
    2
  ),
  (
    'organico',
    'Orgánicos',
    'marrón',
    'stream-brown',
    'Restos de alimentos y de poda que pueden compostarse o valorizarse.',
    ARRAY['Restos de alimentos', 'Restos de poda', 'Hojarasca'],
    3
  ),
  (
    'peligroso',
    'Peligrosos',
    'rojo',
    'stream-red',
    'Residuos con riesgo para la salud o el ambiente que exigen un manejo diferenciado.',
    ARRAY['Pilas', 'Lámparas y luminarias', 'Medicinas vencidas', 'Envases de plaguicidas'],
    4
  ),
  (
    'especial',
    'Manejo especial',
    'neutro',
    'stream-special',
    'RCD, voluminosos y RAEE: el DL 1278 les da un manejo distinto al circuito municipal de cuatro colores. La NTP 900.058 no les asigna color; la UI usa el token neutro.',
    ARRAY['Residuos de construcción y demolición (RCD)', 'Voluminosos', 'RAEE'],
    5
  )
ON CONFLICT (code) DO UPDATE
  SET name = EXCLUDED.name,
      color_label = EXCLUDED.color_label,
      color_token = EXCLUDED.color_token,
      description = EXCLUDED.description,
      examples = EXCLUDED.examples,
      sort_order = EXCLUDED.sort_order;

ALTER TABLE waste_streams
  ADD CONSTRAINT waste_streams_code_check
  CHECK (code IN ('aprovechable', 'no_aprovechable', 'organico', 'peligroso', 'especial'));

COMMENT ON TABLE waste_streams IS
  'Normative segregation streams. Colors follow DL 1278 and NTP 900.058:2019. `especial` has no NTP color (neutral token).';
COMMENT ON COLUMN waste_streams.color_label IS
  'Human-readable NTP color (verde/negro/marrón/rojo/neutro). Never the only carrier of meaning in the UI.';
COMMENT ON COLUMN waste_streams.examples IS
  'Examples taken from the norm, shown to the citizen as guidance.';

-- ---------------------------------------------------------------------------
-- Operational categories. D1's uuid/code shape is replaced by the D3 smallint
-- identity because report rows and clients reference stable numeric ids.
-- No dependent tables exist yet (categories is dropped before reports exist).
-- ---------------------------------------------------------------------------

DROP TABLE categories;

CREATE TABLE categories (
  id smallint PRIMARY KEY GENERATED ALWAYS AS IDENTITY,
  slug text NOT NULL UNIQUE,
  name text NOT NULL,
  description text NOT NULL,
  examples text[] NOT NULL DEFAULT '{}',
  stream citext NOT NULL REFERENCES waste_streams (code),
  icon_key text NOT NULL,
  default_severity smallint NOT NULL CHECK (default_severity BETWEEN 1 AND 3),
  type_weight smallint NOT NULL CHECK (type_weight BETWEEN 0 AND 100),
  handling_note text,
  sort_order smallint NOT NULL DEFAULT 0,
  is_active boolean NOT NULL DEFAULT true
);

COMMENT ON TABLE categories IS
  'Operational waste categories. The two-axis model keeps the normative stream separate from the operational urgency weight.';
COMMENT ON COLUMN categories.type_weight IS
  'Operational, server-owned severity of the residue type (0-100). Not from DL 1278/NTP 900.058:2019; reviewed with the municipality and versioned with PRIORITY_CONFIG_VERSION. Clients cannot send it.';
COMMENT ON COLUMN categories.default_severity IS
  'Suggested severity shown to the citizen (RF-05); the citizen may correct it.';
COMMENT ON COLUMN categories.handling_note IS
  'Special handling instruction for hazardous, RAEE and RCD categories.';

-- Explicit ids keep seeds, tests and examples stable.
INSERT INTO categories
  (id, slug, name, description, examples, stream, icon_key, default_severity, type_weight, handling_note, sort_order)
OVERRIDING SYSTEM VALUE
VALUES
  (
    1, 'peligrosos', 'Residuos peligrosos',
    'Residuos con riesgo para la salud o el ambiente que exigen manejo diferenciado.',
    ARRAY['Pilas', 'Lámparas y luminarias', 'Medicinas vencidas', 'Envases de plaguicidas'],
    'peligroso', 'warning', 3, 100,
    'No lo mezcles con otros residuos. Llévalo a un punto de acopio autorizado.', 1
  ),
  (
    2, 'electronicos', 'Electrónicos (RAEE)',
    'Aparatos eléctricos y electrónicos en desuso con componentes recuperables y sustancias de riesgo.',
    ARRAY['Celulares', 'Computadoras', 'Cables', 'Televisores'],
    'especial', 'devices', 3, 90,
    'No lo arrojes a la basura común. Entrégalo en un punto RAEE autorizado.', 2
  ),
  (
    3, 'escombros', 'Escombros y construcción',
    'Restos de obra, demolición y remodelación que no van al circuito municipal de cuatro colores.',
    ARRAY['Restos de obra', 'Cemento', 'Ladrillo', 'Concreto'],
    'especial', 'construction', 3, 85,
    'Coordina su retiro con el servicio de manejo de RCD; no lo dejes en la vía pública.', 3
  ),
  (
    4, 'voluminosos', 'Voluminosos',
    'Muebles, colchones y objetos de gran tamaño que requieren recolección especial.',
    ARRAY['Colchones', 'Muebles', 'Llantas'],
    'especial', 'chair', 3, 70,
    'Solicita la recolección especial; no los abandones en la calle.', 4
  ),
  (
    5, 'sanitarios', 'Residuos sanitarios',
    'Residuos de higiene personal y atención de salud que no son reciclables.',
    ARRAY['Pañales', 'Toallas higiénicas', 'Colillas', 'Guantes', 'Mascarillas'],
    'no_aprovechable', 'sanitizer', 2, 65,
    'Emparéjalos y deposítalos en la bolsa negra; nunca los mezcles con aprovechables.', 5
  ),
  (
    6, 'organicos', 'Orgánicos',
    'Restos de alimentos y de poda que pueden compostarse.',
    ARRAY['Restos de comida', 'Poda', 'Hojarasca'],
    'organico', 'compost', 2, 60,
    'Sepáralos en la bolsa marrón y evita mezclarlos con plásticos.', 6
  ),
  (
    7, 'mixtos', 'Residuos mixtos',
    'Mezclas de residuos sin separar o materiales que no tienen un circuito claro.',
    ARRAY['Mezcla sin separar', 'Cerámicos', 'Papel encerado o metalizado'],
    'no_aprovechable', 'delete_sweep', 2, 55,
    'Si puedes, separa antes de depositar; la mezcla reduce la recuperación.', 7
  ),
  (
    8, 'plasticos', 'Plásticos y envases',
    'Envases y objetos plásticos recuperables.',
    ARRAY['Botellas', 'Envases', 'Bolsas', 'Empaques compuestos'],
    'aprovechable', 'recycling', 2, 40,
    'Límpialos y compáctalos para facilitar su reciclaje.', 8
  ),
  (
    9, 'vidrio', 'Vidrio',
    'Botellas y frascos de vidrio recuperables.',
    ARRAY['Botellas', 'Frascos'],
    'aprovechable', 'glass', 2, 35,
    'Manipúlalos con cuidado; no mezcles vidrio roto con otros residuos.', 9
  ),
  (
    10, 'metales', 'Metales y latas',
    'Latas y piezas metálicas recuperables.',
    ARRAY['Latas', 'Alambre', 'Piezas metálicas'],
    'aprovechable', 'hardware', 2, 30,
    'Enjuaga las latas y compáctalas.', 10
  ),
  (
    11, 'textiles_madera', 'Textiles, madera y cuero',
    'Ropa, textiles, madera limpia y cuero recuperables.',
    ARRAY['Ropa', 'Trapos', 'Madera limpia', 'Cuero'],
    'aprovechable', 'dry_cleaning', 1, 25,
    'Dona lo que esté en buen estado; la madera debe estar libre de pinturas.', 11
  ),
  (
    12, 'papel', 'Papel y cartón',
    'Papel y cartón limpios y secos.',
    ARRAY['Periódico', 'Cartón', 'Cuadernos', 'Papel de oficina'],
    'aprovechable', 'description', 1, 20,
    'Mantén el papel seco y plegado; no lo mezcles con residuos orgánicos.', 12
  );

ALTER TABLE categories ALTER COLUMN id RESTART WITH 13;

CREATE INDEX categories_stream_idx ON categories (stream);
CREATE INDEX categories_active_sort_idx ON categories (is_active, sort_order);

-- ---------------------------------------------------------------------------
-- Clusters (RF-10b): reports at the same physical point, regardless of category.
-- ---------------------------------------------------------------------------

CREATE TABLE report_clusters (
  id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
  centroid geography(Point, 4326) NOT NULL,
  radius_m int NOT NULL DEFAULT 75 CHECK (radius_m > 0),
  first_seen_at timestamptz NOT NULL,
  last_seen_at timestamptz NOT NULL,
  report_count int NOT NULL DEFAULT 0 CHECK (report_count >= 0),
  active_count int NOT NULL DEFAULT 0 CHECK (active_count >= 0)
);

CREATE INDEX report_clusters_last_seen_idx ON report_clusters (last_seen_at);

-- ---------------------------------------------------------------------------
-- Reports (§2.2)
-- ---------------------------------------------------------------------------

CREATE TABLE reports (
  id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
  user_id uuid NOT NULL REFERENCES users (id),
  client_uuid uuid NOT NULL,
  category_id smallint NOT NULL REFERENCES categories (id),
  image_key text NOT NULL,
  thumb_key text NOT NULL,
  image_width int NOT NULL CHECK (image_width > 0),
  image_height int NOT NULL CHECK (image_height > 0),
  image_bytes int NOT NULL CHECK (image_bytes > 0),
  geom geography(Point, 4326) NOT NULL,
  accuracy_m real,
  captured_at timestamptz NOT NULL,
  severity smallint NOT NULL CHECK (severity BETWEEN 1 AND 3),
  notes text CHECK (char_length(notes) <= 280),
  ai_labels jsonb NOT NULL DEFAULT '[]'::jsonb,
  ai_suggested boolean NOT NULL DEFAULT false,
  status text NOT NULL DEFAULT 'pendiente'
    CHECK (status IN ('pendiente', 'en_atencion', 'resuelto')),
  priority_score numeric(5, 2) NOT NULL DEFAULT 0,
  priority_level text NOT NULL DEFAULT 'baja'
    CHECK (priority_level IN ('alta', 'media', 'baja')),
  priority_breakdown jsonb NOT NULL DEFAULT '{}'::jsonb,
  cluster_id uuid REFERENCES report_clusters (id),
  created_at timestamptz NOT NULL DEFAULT now(),
  updated_at timestamptz NOT NULL DEFAULT now(),
  resolved_at timestamptz,
  UNIQUE (user_id, client_uuid)
);

CREATE INDEX reports_geom_gix ON reports USING gist (geom);
CREATE INDEX reports_status_priority_idx ON reports (status, priority_score DESC);
CREATE INDEX reports_created_at_idx ON reports (created_at DESC);
CREATE INDEX reports_category_idx ON reports (category_id);
CREATE INDEX reports_cluster_idx ON reports (cluster_id);
CREATE INDEX reports_user_created_idx ON reports (user_id, created_at DESC);

CREATE TRIGGER reports_set_updated_at
BEFORE UPDATE ON reports
FOR EACH ROW
EXECUTE FUNCTION set_updated_at();

COMMENT ON TABLE reports IS
  'Citizen reports. Priority is computed and persisted in the same transaction that creates or changes the row; priority_breakdown keeps the auditable component values and configVersion.';
COMMENT ON COLUMN reports.client_uuid IS
  'Client-generated idempotency key. UNIQUE (user_id, client_uuid) makes offline retries safe.';

-- ---------------------------------------------------------------------------
-- Audit trail (§2.4)
-- ---------------------------------------------------------------------------

CREATE TABLE report_status_history (
  id bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
  report_id uuid NOT NULL REFERENCES reports (id) ON DELETE CASCADE,
  from_status text,
  to_status text NOT NULL,
  changed_by uuid NOT NULL REFERENCES users (id),
  note text CHECK (char_length(note) <= 280),
  created_at timestamptz NOT NULL DEFAULT now()
);

CREATE INDEX report_status_history_report_idx
  ON report_status_history (report_id, created_at);
