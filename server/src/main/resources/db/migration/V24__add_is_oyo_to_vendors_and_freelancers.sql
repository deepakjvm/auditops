ALTER TABLE vendors ADD COLUMN is_oyo BOOLEAN NOT NULL DEFAULT FALSE;
ALTER TABLE freelancers ADD COLUMN is_oyo BOOLEAN NOT NULL DEFAULT FALSE;

-- Backfill: mark existing vendors and freelancers created by Oyo PMs as is_oyo = TRUE
UPDATE vendors SET is_oyo = TRUE WHERE created_by_email IN (
    SELECT email FROM project_managers WHERE is_oyo = TRUE
);
UPDATE freelancers SET is_oyo = TRUE WHERE created_by_email IN (
    SELECT email FROM project_managers WHERE is_oyo = TRUE
);
