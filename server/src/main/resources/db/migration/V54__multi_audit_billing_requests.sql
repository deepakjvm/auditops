-- Support one BillingRequest covering multiple audits (and draft billing + per-PM approvals)

CREATE TABLE IF NOT EXISTS billing_request_audits (
  billing_request_id BIGINT NOT NULL REFERENCES billing_requests(id) ON DELETE CASCADE,
  audit_id BIGINT NOT NULL UNIQUE REFERENCES audits(id) ON DELETE CASCADE,
  PRIMARY KEY (billing_request_id, audit_id)
);

CREATE INDEX IF NOT EXISTS idx_billing_request_audits_audit_id
  ON billing_request_audits(audit_id);

INSERT INTO billing_request_audits (billing_request_id, audit_id)
SELECT id, audit_id
FROM billing_requests
WHERE audit_id IS NOT NULL
ON CONFLICT DO NOTHING;

CREATE TABLE IF NOT EXISTS billing_request_approvals (
  id BIGSERIAL PRIMARY KEY,
  billing_request_id BIGINT NOT NULL REFERENCES billing_requests(id) ON DELETE CASCADE,
  project_manager_id BIGINT NOT NULL REFERENCES project_managers(id) ON DELETE CASCADE,
  status VARCHAR(32) NOT NULL DEFAULT 'PENDING',
  approved_at TIMESTAMP NULL,
  remarks TEXT NULL,
  UNIQUE (billing_request_id, project_manager_id)
);

INSERT INTO billing_request_approvals (billing_request_id, project_manager_id, status, approved_at)
SELECT id,
       project_manager_id,
       CASE WHEN UPPER(COALESCE(status, '')) = 'APPROVED' THEN 'APPROVED' ELSE 'PENDING' END,
       CASE WHEN UPPER(COALESCE(status, '')) = 'APPROVED' THEN approved_at ELSE NULL END
FROM billing_requests
WHERE project_manager_id IS NOT NULL
ON CONFLICT DO NOTHING;
