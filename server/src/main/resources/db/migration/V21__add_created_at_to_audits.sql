ALTER TABLE audits ADD COLUMN IF NOT EXISTS created_at DATE DEFAULT CURRENT_DATE;

UPDATE audits a
SET created_at = COALESCE(pi.creation_date, a.scheduled_at::date, a.scheduled_date, CURRENT_DATE)
FROM proforma_invoices pi
WHERE a.proforma_id = pi.id AND a.created_at IS NULL;

UPDATE audits SET created_at = CURRENT_DATE WHERE created_at IS NULL;
