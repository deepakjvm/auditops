-- Add rejection tracking columns to completed table
ALTER TABLE completed ADD COLUMN IF NOT EXISTS rejection_reason TEXT;
ALTER TABLE completed ADD COLUMN IF NOT EXISTS rejected_at TIMESTAMP;
ALTER TABLE completed ADD COLUMN IF NOT EXISTS rejected_by_id BIGINT;
ALTER TABLE completed ADD COLUMN IF NOT EXISTS rejected_by_email VARCHAR(255);
ALTER TABLE completed ADD COLUMN IF NOT EXISTS rejected_by_name VARCHAR(255);
