-- Add is_oyo to project_managers
ALTER TABLE project_managers ADD COLUMN is_oyo BOOLEAN NOT NULL DEFAULT FALSE;

-- Add Oyo store/hotel properties to stores table
ALTER TABLE stores ADD COLUMN hotel_name TEXT;
ALTER TABLE stores ADD COLUMN operator TEXT;
ALTER TABLE stores ADD COLUMN total_rooms INTEGER;
ALTER TABLE stores ADD COLUMN cluster TEXT;
ALTER TABLE stores ADD COLUMN hub TEXT;
ALTER TABLE stores ADD COLUMN landmark TEXT;
ALTER TABLE stores ADD COLUMN pin TEXT;
ALTER TABLE stores ADD COLUMN map_link TEXT;

-- Make brand_id, type_id, and shift nullable in stores table for Oyo properties
ALTER TABLE stores ALTER COLUMN brand_id DROP NOT NULL;
ALTER TABLE stores ALTER COLUMN type_id DROP NOT NULL;
ALTER TABLE stores ALTER COLUMN shift DROP NOT NULL;
