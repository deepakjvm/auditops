-- V30: Add physical stock quantity and physical stock value to audits and completed tables
ALTER TABLE audits
ADD COLUMN IF NOT EXISTS physical_stock_qty INTEGER,
ADD COLUMN IF NOT EXISTS physical_stock_value DOUBLE PRECISION;

ALTER TABLE completed
ADD COLUMN IF NOT EXISTS physical_stock_qty INTEGER,
ADD COLUMN IF NOT EXISTS physical_stock_value DOUBLE PRECISION;
