ALTER TABLE brands
ADD COLUMN IF NOT EXISTS commercial_slabs TEXT;

ALTER TABLE brand_commercial_histories
ADD COLUMN IF NOT EXISTS commercial_slabs TEXT;
