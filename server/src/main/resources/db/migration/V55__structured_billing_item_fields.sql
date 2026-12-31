ALTER TABLE billing_requests
  ADD COLUMN IF NOT EXISTS food_amount INTEGER DEFAULT 0;

ALTER TABLE billing_items
  ADD COLUMN IF NOT EXISTS bill_provided BOOLEAN NOT NULL DEFAULT TRUE,
  ADD COLUMN IF NOT EXISTS advance_amount INTEGER NULL,
  ADD COLUMN IF NOT EXISTS shared_with_others BOOLEAN NOT NULL DEFAULT FALSE,
  ADD COLUMN IF NOT EXISTS travel_from VARCHAR(255) NULL,
  ADD COLUMN IF NOT EXISTS travel_to VARCHAR(255) NULL,
  ADD COLUMN IF NOT EXISTS vehicle VARCHAR(255) NULL,
  ADD COLUMN IF NOT EXISTS food_type VARCHAR(64) NULL,
  ADD COLUMN IF NOT EXISTS accommodation_name VARCHAR(255) NULL,
  ADD COLUMN IF NOT EXISTS accommodation_address TEXT NULL,
  ADD COLUMN IF NOT EXISTS product_service VARCHAR(255) NULL;

CREATE TABLE IF NOT EXISTS billing_item_shared_auditors (
  billing_item_id BIGINT NOT NULL REFERENCES billing_items(id) ON DELETE CASCADE,
  internal_auditor_id BIGINT NOT NULL REFERENCES internal_auditors(id) ON DELETE CASCADE,
  PRIMARY KEY (billing_item_id, internal_auditor_id)
);

CREATE INDEX IF NOT EXISTS idx_billing_item_shared_auditors_auditor_id
  ON billing_item_shared_auditors(internal_auditor_id);
