-- Drop redundant/unused role columns from entity tables (base roles are determined by entity table)
ALTER TABLE business_heads DROP COLUMN IF EXISTS role;
ALTER TABLE project_managers DROP COLUMN IF EXISTS role;
ALTER TABLE internal_auditors DROP COLUMN IF EXISTS role;
ALTER TABLE oyo_internal_auditors DROP COLUMN IF EXISTS role;
ALTER TABLE variables DROP COLUMN IF EXISTS role;
ALTER TABLE freelancers DROP COLUMN IF EXISTS role;
