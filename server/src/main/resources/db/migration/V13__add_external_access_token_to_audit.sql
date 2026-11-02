-- Add external access token to audit for unauthenticated external auditor access
ALTER TABLE audits ADD COLUMN IF NOT EXISTS external_access_token VARCHAR(64);
UPDATE audits SET external_access_token = md5(random()::text || id::text) WHERE external_access_token IS NULL;
CREATE INDEX IF NOT EXISTS idx_audits_external_access_token ON audits(external_access_token);
