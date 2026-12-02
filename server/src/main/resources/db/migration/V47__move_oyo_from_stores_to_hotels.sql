-- V47__move_oyo_from_stores_to_hotels.sql
-- Move Oyo hotel fields out of stores into dedicated addresses + hotels tables
-- and link Hotel directly to Audit.

ALTER TABLE hotels
  ADD COLUMN IF NOT EXISTS oyo_name TEXT;

ALTER TABLE hotels
  ALTER COLUMN name DROP NOT NULL;

ALTER TABLE audits
  ADD COLUMN IF NOT EXISTS hotel_id BIGINT REFERENCES hotels(id);

ALTER TABLE audits
  ALTER COLUMN store_id DROP NOT NULL;

ALTER TABLE audits
  DROP CONSTRAINT IF EXISTS uk_audits_hotel_id;

ALTER TABLE audits
  ADD CONSTRAINT uk_audits_hotel_id UNIQUE (hotel_id);

DO $$
DECLARE
  rec RECORD;
  new_address_id BIGINT;
  new_hotel_id BIGINT;
BEGIN
  FOR rec IN
    SELECT
      a.id AS audit_id,
      a.created_at AS audit_created_at,
      a.external_access_token AS audit_token,
      s.id AS store_id,
      s.city_id,
      s.cluster,
      s.hub,
      s.landmark,
      s.address,
      s.pin,
      s.map_link,
      s.code,
      s.name AS store_name,
      s.hotel_name,
      s.operator,
      s.total_rooms,
      s.phone_num
    FROM audits a
    JOIN stores s ON a.store_id = s.id
    LEFT JOIN brands b ON s.brand_id = b.id
    LEFT JOIN clients c ON b.client_id = c.id
    LEFT JOIN proforma_invoices pi ON a.proforma_id = pi.id
    LEFT JOIN project_managers pm ON pi.project_manager_id = pm.id
    WHERE a.hotel_id IS NULL
      AND (
        s.hotel_name IS NOT NULL
        OR s.operator IS NOT NULL
        OR s.total_rooms IS NOT NULL
        OR s.cluster IS NOT NULL
        OR s.hub IS NOT NULL
        OR s.landmark IS NOT NULL
        OR s.pin IS NOT NULL
        OR s.map_link IS NOT NULL
        OR LOWER(TRIM(COALESCE(c.name, ''))) = 'oyo'
        OR COALESCE(pm.is_oyo, FALSE) = TRUE
      )
  LOOP
    INSERT INTO addresses (
      city_id, cluster, hub, landmark, full_address, pin, map_link
    )
    VALUES (
      rec.city_id, rec.cluster, rec.hub, rec.landmark, rec.address, rec.pin, rec.map_link
    )
    RETURNING id INTO new_address_id;

    INSERT INTO hotels (
      code, oyo_name, name, operator, room_cnt, phone, created_at, external_access_token, address_id
    )
    VALUES (
      rec.code,
      rec.store_name,
      rec.hotel_name,
      rec.operator,
      rec.total_rooms,
      rec.phone_num,
      COALESCE(rec.audit_created_at, CURRENT_DATE),
      rec.audit_token,
      new_address_id
    )
    RETURNING id INTO new_hotel_id;

    UPDATE audits
    SET hotel_id = new_hotel_id,
        store_id = NULL
    WHERE id = rec.audit_id;

    DELETE FROM stores s
    WHERE s.id = rec.store_id
      AND NOT EXISTS (
        SELECT 1 FROM audits a WHERE a.store_id = s.id
      );
  END LOOP;
END
$$;

ALTER TABLE stores
  DROP COLUMN IF EXISTS hotel_name,
  DROP COLUMN IF EXISTS operator,
  DROP COLUMN IF EXISTS total_rooms,
  DROP COLUMN IF EXISTS cluster,
  DROP COLUMN IF EXISTS hub,
  DROP COLUMN IF EXISTS landmark,
  DROP COLUMN IF EXISTS pin,
  DROP COLUMN IF EXISTS map_link;
