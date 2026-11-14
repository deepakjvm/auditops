-- Remove employee constraint and column from completed
ALTER TABLE completed DROP CONSTRAINT IF EXISTS fk_completed_internal_auditor;
ALTER TABLE completed DROP COLUMN IF EXISTS internal_auditor_id;

-- Add tracking columns for document uploads
ALTER TABLE completed ADD COLUMN IF NOT EXISTS variance_report_uploaded_by_auditor BOOLEAN DEFAULT FALSE;
ALTER TABLE completed ADD COLUMN IF NOT EXISTS sign_off_copy_uploaded_by_auditor BOOLEAN DEFAULT FALSE;
ALTER TABLE completed ADD COLUMN IF NOT EXISTS variance_report_uploaded_at TIMESTAMP;
ALTER TABLE completed ADD COLUMN IF NOT EXISTS sign_off_copy_uploaded_at TIMESTAMP;
