-- Drop redundant date column from completed table (submitted_at / approved_at and audit_date track completion dates)
ALTER TABLE completed DROP COLUMN IF EXISTS date;
