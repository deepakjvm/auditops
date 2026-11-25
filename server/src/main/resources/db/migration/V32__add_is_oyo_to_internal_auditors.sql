-- Add is_oyo to internal_auditors
ALTER TABLE internal_auditors ADD COLUMN IF NOT EXISTS is_oyo BOOLEAN NOT NULL DEFAULT FALSE;

-- Backfill: mark internal auditors synced from Oyo PMs as is_oyo = TRUE
UPDATE internal_auditors SET is_oyo = TRUE WHERE email IN (
    SELECT email FROM project_managers WHERE is_oyo = TRUE
);

-- Distribute demo/seed internal auditors so both Retail and Oyo pools have active auditors
UPDATE internal_auditors SET is_oyo = TRUE WHERE id IN (2, 4, 6, 8, 10, 12, 14);
