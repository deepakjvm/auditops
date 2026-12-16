-- Move is_metro from cities to audits, backfilling existing audits from their location's city
ALTER TABLE audits
    ADD COLUMN IF NOT EXISTS is_metro BOOLEAN;

UPDATE audits a
SET is_metro = COALESCE(
    (SELECT c.is_metro
     FROM stores s
     JOIN cities c ON s.city_id = c.id
     WHERE s.id = a.store_id),
    (SELECT c.is_metro
     FROM hotels h
     JOIN addresses addr ON h.address_id = addr.id
     JOIN cities c ON addr.city_id = c.id
     WHERE h.id = a.hotel_id),
    FALSE
)
WHERE a.is_metro IS NULL;

ALTER TABLE audits
    ALTER COLUMN is_metro SET NOT NULL,
    ALTER COLUMN is_metro SET DEFAULT FALSE;

ALTER TABLE cities
    DROP COLUMN IF EXISTS is_metro;
