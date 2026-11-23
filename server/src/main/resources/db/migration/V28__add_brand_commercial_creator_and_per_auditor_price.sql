ALTER TABLE brands
ADD COLUMN IF NOT EXISTS per_auditor_price DOUBLE PRECISION,
ADD COLUMN IF NOT EXISTS commercial_created_by_name TEXT,
ADD COLUMN IF NOT EXISTS commercial_created_by_email TEXT,
ADD COLUMN IF NOT EXISTS commercial_created_at TIMESTAMP;

ALTER TABLE brand_commercial_histories
ADD COLUMN IF NOT EXISTS per_auditor_price DOUBLE PRECISION,
ADD COLUMN IF NOT EXISTS commercial_created_by_name TEXT,
ADD COLUMN IF NOT EXISTS commercial_created_by_email TEXT,
ADD COLUMN IF NOT EXISTS commercial_created_at TIMESTAMP;
