-- Make vendor and variable (vendor agent) phone_num nullable
ALTER TABLE vendors ALTER COLUMN phone_num DROP NOT NULL;
ALTER TABLE variables ALTER COLUMN phone_num DROP NOT NULL;
