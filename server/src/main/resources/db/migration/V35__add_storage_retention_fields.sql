-- V35__add_storage_retention_fields.sql

-- Add retention fields to audit_qc_media
ALTER TABLE audit_qc_media
  ADD COLUMN IF NOT EXISTS storage_purged BOOLEAN NOT NULL DEFAULT FALSE,
  ADD COLUMN IF NOT EXISTS purged_at TIMESTAMP;

ALTER TABLE audit_qc_media ALTER COLUMN media_url DROP NOT NULL;

CREATE INDEX IF NOT EXISTS idx_audit_qc_media_retention ON audit_qc_media(media_type, created_at, storage_purged);

-- Add retention fields to audit_selfies
ALTER TABLE audit_selfies
  ADD COLUMN IF NOT EXISTS storage_purged BOOLEAN NOT NULL DEFAULT FALSE,
  ADD COLUMN IF NOT EXISTS purged_at TIMESTAMP;

ALTER TABLE audit_selfies ALTER COLUMN selfie_url DROP NOT NULL;

CREATE INDEX IF NOT EXISTS idx_audit_selfies_retention ON audit_selfies(created_at, storage_purged);

-- Add retention fields to oyo_audit_selfies
ALTER TABLE oyo_audit_selfies
  ADD COLUMN IF NOT EXISTS storage_purged BOOLEAN NOT NULL DEFAULT FALSE,
  ADD COLUMN IF NOT EXISTS purged_at TIMESTAMP;

ALTER TABLE oyo_audit_selfies ALTER COLUMN selfie_url DROP NOT NULL;

-- Add retention fields to completed
ALTER TABLE completed
  ADD COLUMN IF NOT EXISTS storage_purged BOOLEAN NOT NULL DEFAULT FALSE,
  ADD COLUMN IF NOT EXISTS purged_at TIMESTAMP;
