ALTER TABLE properties
  ADD COLUMN IF NOT EXISTS county TEXT,
  ADD COLUMN IF NOT EXISTS town TEXT,
  ADD COLUMN IF NOT EXISTS address_line TEXT,
  ADD COLUMN IF NOT EXISTS updated_at TIMESTAMPTZ NOT NULL DEFAULT now();

UPDATE properties
SET county = COALESCE(NULLIF(county, ''), 'Kiambu')
WHERE county IS NULL OR county = '';

UPDATE properties
SET town = COALESCE(NULLIF(town, ''), 'Thika')
WHERE town IS NULL OR town = '';

ALTER TABLE properties
  ALTER COLUMN county SET NOT NULL,
  ALTER COLUMN town SET NOT NULL;

CREATE INDEX IF NOT EXISTS idx_properties_owner_id
  ON properties (owner_id);
