-- Lock each retail audit to the Brand's commercial active at import time
ALTER TABLE audits
    ADD COLUMN IF NOT EXISTS commercial_id BIGINT REFERENCES commercials(id) ON DELETE SET NULL;

CREATE INDEX IF NOT EXISTS idx_audits_commercial_id ON audits(commercial_id);

UPDATE audits
SET commercial_id = (
    SELECT b.current_commercial_id
    FROM stores s
    JOIN brands b ON s.brand_id = b.id
    WHERE s.id = audits.store_id
)
WHERE store_id IS NOT NULL
  AND commercial_id IS NULL;
