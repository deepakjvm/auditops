-- Allow null or default 'DRAFT' on completed.status
ALTER TABLE completed ALTER COLUMN status DROP NOT NULL;
ALTER TABLE completed ALTER COLUMN status SET DEFAULT 'DRAFT';
