-- Add active boolean to PMs, IAs, vendors, freelancers and clients
ALTER TABLE project_managers ADD COLUMN active BOOLEAN NOT NULL DEFAULT true;
ALTER TABLE internal_auditors ADD COLUMN active BOOLEAN NOT NULL DEFAULT true;
ALTER TABLE vendors ADD COLUMN active BOOLEAN NOT NULL DEFAULT true;
ALTER TABLE freelancers ADD COLUMN active BOOLEAN NOT NULL DEFAULT true;
ALTER TABLE clients ADD COLUMN active BOOLEAN NOT NULL DEFAULT true;
