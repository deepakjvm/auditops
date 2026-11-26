-- Add is_project_manager column to internal_auditors
ALTER TABLE internal_auditors ADD COLUMN IF NOT EXISTS is_project_manager BOOLEAN NOT NULL DEFAULT FALSE;

-- Mark internal auditors that correspond to project managers
UPDATE internal_auditors
SET is_project_manager = TRUE
WHERE email IN (SELECT email FROM project_managers WHERE email IS NOT NULL AND email != '')
   OR location = 'Project Manager';
