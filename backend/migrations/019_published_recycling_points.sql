-- Published stations, with the pin at the host premises. Collection conditions
-- and hours can change. OpenStreetMap data © contributors (ODbL).
ALTER TABLE recycling_points ALTER COLUMN created_by DROP NOT NULL;
ALTER TABLE recycling_points ADD COLUMN source_url text;
ALTER TABLE recycling_points ADD CONSTRAINT recycling_points_actor_or_source
  CHECK (created_by IS NOT NULL OR (source_url IS NOT NULL AND source_url LIKE 'https://%'));

WITH sources AS (
  SELECT
    'https://reciclaconsciente.pe/unete/' AS operator,
    'https://sinia.minam.gob.pe/sites/default/files/archivos/public/docs/ilovepdf_merged%20%2864%29.pdf#page=172' AS mml
)
INSERT INTO recycling_points
  (id, name, type, location, address, schedule, accepted_category_ids, source_url)
VALUES
  -- OSM node 3875137557. Materials documented at https://reciclaconsciente.pe/.
  ('7d160a82-1810-4ca1-aed0-865ac72be8f0', 'Estación Recicla Consciente · Promart', 'centro_acopio',
   ST_SetSRID(ST_MakePoint(-77.0952786, -12.0629708), 4326)::geography,
   'Av. República de Venezuela 5415', 'Papel y cartón limpios, PET, plástico duro, vidrio, latas y electrónicos pequeños. Consulta la fuente antes de ir.',
   ARRAY[2,8,9,10,12], (SELECT operator FROM sources)),
  -- OSM way 396817822 (host premises).
  ('9f996f4d-7187-4777-a9cc-3cb10aa99f9d', 'Estación Recicla Consciente · Makro Callao', 'centro_acopio',
   ST_SetSRID(ST_MakePoint(-77.0990587, -12.0509462), 4326)::geography,
   'Makro Callao, avenida Argentina', 'Papel y cartón limpios, PET, plástico duro, vidrio, latas y electrónicos pequeños. Consulta la fuente antes de ir.',
   ARRAY[2,8,9,10,12], 'https://reciclaconsciente.pe/'),
  -- OSM node 4677193745 and way 445813251. The municipal list specifies RAEE.
  ('38f7ce3c-d290-4540-b3cb-cc09a2692935', 'Acopio de electrónicos · Mercado Unidad Vecinal 3', 'centro_acopio',
   ST_SetSRID(ST_MakePoint(-77.0814096, -12.0517054), 4326)::geography,
   'Av. Óscar R. Benavides 6121', 'Aparatos eléctricos y electrónicos pequeños. Consulta las condiciones con el mercado.',
   ARRAY[2], (SELECT mml FROM sources)),
  ('5b975efe-50de-4578-b451-7efa3969fac1', 'Acopio de electrónicos · Mercado Venezuela', 'centro_acopio',
   ST_SetSRID(ST_MakePoint(-77.0761052, -12.0589124), 4326)::geography,
   'Av. República de Venezuela 3176', 'Aparatos eléctricos y electrónicos pequeños. Consulta las condiciones con el mercado.',
   ARRAY[2], (SELECT mml FROM sources))
ON CONFLICT (id) DO NOTHING;
