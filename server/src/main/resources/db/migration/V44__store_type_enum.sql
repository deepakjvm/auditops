-- V44__store_type_enum.sql
-- Convert store_types lookup table + type_id FK into a PostgreSQL enum column store_type on stores.
-- Oyo is not a store type; Oyo stores have store_type = NULL.

DO $$
BEGIN
  IF NOT EXISTS (SELECT 1 FROM pg_type WHERE typname = 'store_type') THEN
    CREATE TYPE store_type AS ENUM ('STORE', 'DISTRIBUTOR', 'WAREHOUSE');
  END IF;
END
$$;

ALTER TABLE stores
  ADD COLUMN IF NOT EXISTS store_type store_type;

UPDATE stores s
SET store_type = CASE LOWER(TRIM(st.name))
  WHEN 'store' THEN 'STORE'::store_type
  WHEN 'store scanning' THEN 'STORE'::store_type
  WHEN 'distributor' THEN 'DISTRIBUTOR'::store_type
  WHEN 'distributer' THEN 'DISTRIBUTOR'::store_type
  WHEN 'db' THEN 'DISTRIBUTOR'::store_type
  WHEN 'warehouse' THEN 'WAREHOUSE'::store_type
  WHEN 'wh' THEN 'WAREHOUSE'::store_type
  WHEN 'inventory physical' THEN 'WAREHOUSE'::store_type
  WHEN 'oyo' THEN NULL
  ELSE NULL
END
FROM store_types st
WHERE s.type_id = st.id;

ALTER TABLE stores DROP CONSTRAINT IF EXISTS fk_stores_type;
ALTER TABLE stores DROP COLUMN IF EXISTS type_id;
DROP TABLE IF EXISTS store_types;
