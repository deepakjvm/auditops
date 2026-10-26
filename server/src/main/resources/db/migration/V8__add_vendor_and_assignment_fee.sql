-- Add fee to vendors, assigned_vendors and assigned_freelancers
ALTER TABLE vendors ADD COLUMN IF NOT EXISTS fee INTEGER;
ALTER TABLE assigned_vendors ADD COLUMN IF NOT EXISTS fee INTEGER;
ALTER TABLE assigned_freelancers ADD COLUMN IF NOT EXISTS fee INTEGER;
