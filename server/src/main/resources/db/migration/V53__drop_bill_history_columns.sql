ALTER TABLE billing_items
  DROP COLUMN IF EXISTS is_discarded,
  DROP COLUMN IF EXISTS re_amounted;
