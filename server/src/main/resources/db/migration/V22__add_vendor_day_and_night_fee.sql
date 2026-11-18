-- Add day_fee and night_fee to vendors and assigned_vendors
ALTER TABLE vendors ADD COLUMN IF NOT EXISTS day_fee INTEGER;
ALTER TABLE vendors ADD COLUMN IF NOT EXISTS night_fee INTEGER;

ALTER TABLE assigned_vendors ADD COLUMN IF NOT EXISTS day_fee INTEGER;
ALTER TABLE assigned_vendors ADD COLUMN IF NOT EXISTS night_fee INTEGER;

-- Initialize day_fee from fee if fee exists
UPDATE vendors SET day_fee = fee WHERE day_fee IS NULL AND fee IS NOT NULL;
UPDATE assigned_vendors SET day_fee = fee WHERE day_fee IS NULL AND fee IS NOT NULL;
