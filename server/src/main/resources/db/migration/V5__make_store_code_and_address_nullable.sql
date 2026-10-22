-- Make store code and address nullable in stores table
ALTER TABLE stores ALTER COLUMN code DROP NOT NULL;
ALTER TABLE stores ALTER COLUMN address DROP NOT NULL;
