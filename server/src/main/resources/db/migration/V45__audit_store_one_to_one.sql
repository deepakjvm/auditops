-- V45__audit_store_one_to_one.sql
-- Enforce a 1-to-1 relationship between audits and stores (one store per audit).

DELETE FROM stores s
WHERE NOT EXISTS (SELECT 1 FROM audits a WHERE a.store_id = s.id);

DO $$
DECLARE
  rec RECORD;
  new_store_id BIGINT;
BEGIN
  FOR rec IN
    SELECT a.id AS audit_id, a.store_id
    FROM (
      SELECT id, store_id, ROW_NUMBER() OVER (PARTITION BY store_id ORDER BY id) AS rn
      FROM audits
      WHERE store_id IS NOT NULL
    ) a
    WHERE a.rn > 1
  LOOP
    INSERT INTO stores (
      brand_id, city_id, store_type, name, code, phone_num, email,
      stockist_type, address, shift, hotel_name, operator, total_rooms,
      cluster, hub, landmark, pin, map_link
    )
    SELECT
      brand_id, city_id, store_type, name, code, phone_num, email,
      stockist_type, address, shift, hotel_name, operator, total_rooms,
      cluster, hub, landmark, pin, map_link
    FROM stores
    WHERE id = rec.store_id
    RETURNING id INTO new_store_id;

    UPDATE audits
    SET store_id = new_store_id
    WHERE id = rec.audit_id;
  END LOOP;
END
$$;

ALTER TABLE audits
  DROP CONSTRAINT IF EXISTS uk_audits_store_id;

ALTER TABLE audits
  ADD CONSTRAINT uk_audits_store_id UNIQUE (store_id);
