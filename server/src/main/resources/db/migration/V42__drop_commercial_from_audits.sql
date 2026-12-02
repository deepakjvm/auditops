-- Drop commercial column from audits table as it is derived from brand's commercial
ALTER TABLE audits DROP COLUMN IF EXISTS commercial;
