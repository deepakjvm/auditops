-- Drop unused password column from freelancers table as freelancers do not authenticate/login
ALTER TABLE freelancers DROP COLUMN IF EXISTS password;
