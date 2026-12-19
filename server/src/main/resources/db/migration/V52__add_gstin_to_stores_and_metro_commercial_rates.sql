-- Add GSTIN column to stores table
ALTER TABLE stores
    ADD COLUMN IF NOT EXISTS gstin TEXT;

-- Add metro / non-metro pricing columns to commercials table for fixed and mandays-based rates
ALTER TABLE commercials
    ADD COLUMN IF NOT EXISTS fixed_price_metro DOUBLE PRECISION,
    ADD COLUMN IF NOT EXISTS fixed_price_non_metro DOUBLE PRECISION,
    ADD COLUMN IF NOT EXISTS per_auditor_price_metro DOUBLE PRECISION,
    ADD COLUMN IF NOT EXISTS per_auditor_price_non_metro DOUBLE PRECISION;

-- Backfill existing fixed_price and per_auditor_price into both metro and non-metro columns
UPDATE commercials
SET fixed_price_metro = COALESCE(fixed_price_metro, fixed_price),
    fixed_price_non_metro = COALESCE(fixed_price_non_metro, fixed_price)
WHERE fixed_price IS NOT NULL;

UPDATE commercials
SET per_auditor_price_metro = COALESCE(per_auditor_price_metro, per_auditor_price),
    per_auditor_price_non_metro = COALESCE(per_auditor_price_non_metro, per_auditor_price)
WHERE per_auditor_price IS NOT NULL;
