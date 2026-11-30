-- V37__client_creator_fk.sql
-- Add foreign key columns to project_managers and business_heads for client creator

ALTER TABLE clients
ADD COLUMN IF NOT EXISTS created_by_pm_id BIGINT REFERENCES project_managers(id) ON DELETE SET NULL,
ADD COLUMN IF NOT EXISTS created_by_bh_id BIGINT REFERENCES business_heads(id) ON DELETE SET NULL;

UPDATE clients c
SET created_by_pm_id = (
  SELECT pm.id FROM project_managers pm
  WHERE LOWER(TRIM(c.created_by_email)) = LOWER(TRIM(pm.email))
  LIMIT 1
)
WHERE c.created_by_email IS NOT NULL;

UPDATE clients c
SET created_by_bh_id = (
  SELECT bh.id FROM business_heads bh
  WHERE LOWER(TRIM(c.created_by_email)) = LOWER(TRIM(bh.email))
  LIMIT 1
)
WHERE c.created_by_email IS NOT NULL AND c.created_by_pm_id IS NULL;

ALTER TABLE clients DROP COLUMN IF EXISTS created_by_name;
ALTER TABLE clients DROP COLUMN IF EXISTS created_by_email;
