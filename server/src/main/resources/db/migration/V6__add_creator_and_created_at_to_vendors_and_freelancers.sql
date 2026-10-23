-- Add creator details and creation timestamp to vendors and freelancers
ALTER TABLE vendors ADD COLUMN created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP;
ALTER TABLE vendors ADD COLUMN created_by_name TEXT;
ALTER TABLE vendors ADD COLUMN created_by_email TEXT;

ALTER TABLE freelancers ADD COLUMN created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP;
ALTER TABLE freelancers ADD COLUMN created_by_name TEXT;
ALTER TABLE freelancers ADD COLUMN created_by_email TEXT;
