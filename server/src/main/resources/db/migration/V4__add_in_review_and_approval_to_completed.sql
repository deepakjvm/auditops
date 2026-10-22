-- Add in-review and approval tracking columns to completed table
ALTER TABLE completed ADD COLUMN IF NOT EXISTS status VARCHAR(30) NOT NULL DEFAULT 'APPROVED';
ALTER TABLE completed ADD COLUMN IF NOT EXISTS submitted_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP;
ALTER TABLE completed ADD COLUMN IF NOT EXISTS approved_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP;
ALTER TABLE completed ADD COLUMN IF NOT EXISTS approved_by_id BIGINT;
ALTER TABLE completed ADD COLUMN IF NOT EXISTS approved_by_email VARCHAR(255);
ALTER TABLE completed ADD COLUMN IF NOT EXISTS approved_by_name VARCHAR(255);

ALTER TABLE completed DROP CONSTRAINT IF EXISTS fk_completed_approved_by;

CREATE INDEX IF NOT EXISTS idx_completed_status ON completed(status);
