-- Add end_date column to audits table to persist multi-day audit end dates (To Date)
ALTER TABLE audits
    ADD COLUMN IF NOT EXISTS end_date DATE;
