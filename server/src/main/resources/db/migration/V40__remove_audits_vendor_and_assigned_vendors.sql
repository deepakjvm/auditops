-- Step 1: Backfill assigned_variables for any audit with vendor_id that lacks an assigned agent from that vendor
INSERT INTO assigned_variables (audit_id, variable_id)
SELECT a.id, (SELECT v.id FROM variables v WHERE v.vendor_id = a.vendor_id LIMIT 1)
FROM audits a
WHERE a.vendor_id IS NOT NULL
  AND NOT EXISTS (
    SELECT 1 FROM assigned_variables av
    JOIN variables var ON av.variable_id = var.id
    WHERE av.audit_id = a.id AND var.vendor_id = a.vendor_id
  )
  AND EXISTS (SELECT 1 FROM variables v WHERE v.vendor_id = a.vendor_id)
ON CONFLICT DO NOTHING;

-- Step 2: Drop table assigned_vendors
DROP TABLE IF EXISTS assigned_vendors CASCADE;

-- Step 3: Drop vendor_id column from audits
ALTER TABLE audits DROP CONSTRAINT IF EXISTS fk_audits_vendor;
ALTER TABLE audits DROP COLUMN IF EXISTS vendor_id;
