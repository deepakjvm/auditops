-- 1. Merge non-null selfie/checkin data into the earliest row for duplicate assignments
UPDATE assigned_employees target
SET 
  reached_selfie_url = COALESCE(target.reached_selfie_url, src.reached_selfie_url),
  reached_at = COALESCE(target.reached_at, src.reached_at),
  leaving_selfie_url = COALESCE(target.leaving_selfie_url, src.leaving_selfie_url),
  leaving_at = COALESCE(target.leaving_at, src.leaving_at)
FROM (
  SELECT 
    audit_id, 
    internal_auditor_id,
    MIN(id) AS min_id,
    MAX(reached_selfie_url) FILTER (WHERE reached_selfie_url IS NOT NULL) AS reached_selfie_url,
    MAX(reached_at) FILTER (WHERE reached_at IS NOT NULL) AS reached_at,
    MAX(leaving_selfie_url) FILTER (WHERE leaving_selfie_url IS NOT NULL) AS leaving_selfie_url,
    MAX(leaving_at) FILTER (WHERE leaving_at IS NOT NULL) AS leaving_at
  FROM assigned_employees
  GROUP BY audit_id, internal_auditor_id
  HAVING COUNT(*) > 1
) src
WHERE target.id = src.min_id;

-- 2. Delete duplicate rows, keeping only the earliest row (min_id)
DELETE FROM assigned_employees
WHERE id NOT IN (
  SELECT MIN(id)
  FROM assigned_employees
  GROUP BY audit_id, internal_auditor_id
);

-- 3. Add unique constraint if not already exists
DO $$
BEGIN
  IF NOT EXISTS (
    SELECT 1 FROM pg_constraint WHERE conname = 'uq_assigned_employees_audit_internal_auditor'
  ) THEN
    ALTER TABLE assigned_employees
    ADD CONSTRAINT uq_assigned_employees_audit_internal_auditor
    UNIQUE (audit_id, internal_auditor_id);
  END IF;
END $$;
