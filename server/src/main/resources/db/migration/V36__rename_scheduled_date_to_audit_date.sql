-- V36__rename_scheduled_date_to_audit_date.sql
-- Rename scheduled_date column to audit_date in audits table to match Audit entity property auditDate

DO $$
BEGIN
  IF EXISTS (
    SELECT 1 FROM information_schema.columns
    WHERE table_name = 'audits' AND column_name = 'scheduled_date'
  ) AND NOT EXISTS (
    SELECT 1 FROM information_schema.columns
    WHERE table_name = 'audits' AND column_name = 'audit_date'
  ) THEN
    ALTER TABLE audits RENAME COLUMN scheduled_date TO audit_date;
  END IF;
END $$;
