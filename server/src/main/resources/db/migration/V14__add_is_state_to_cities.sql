-- V14: Add is_state column to cities table and insert/update all Indian states and Union Territories

ALTER TABLE cities ADD COLUMN IF NOT EXISTS is_state BOOLEAN DEFAULT FALSE;

-- Mark existing entries for Goa and Delhi in cities table as states
UPDATE cities SET is_state = TRUE WHERE LOWER(name) IN ('goa', 'delhi');

-- Insert Indian States and Union Territories if not already present
INSERT INTO cities (name, state, zone, is_metro, is_state)
SELECT v.name, v.state, v.zone, v.is_metro, TRUE
FROM (
  VALUES
    ('Andhra Pradesh', 'Andhra Pradesh', 'South', false),
    ('Arunachal Pradesh', 'Arunachal Pradesh', 'North East', false),
    ('Assam', 'Assam', 'East', false),
    ('Bihar', 'Bihar', 'East', false),
    ('Chhattisgarh', 'Chhattisgarh', 'Central', false),
    ('Goa', 'Goa', 'West', false),
    ('Gujarat', 'Gujarat', 'West', false),
    ('Haryana', 'Haryana', 'North', false),
    ('Himachal Pradesh', 'Himachal Pradesh', 'North', false),
    ('Jharkhand', 'Jharkhand', 'East', false),
    ('Karnataka', 'Karnataka', 'South', false),
    ('Kerala', 'Kerala', 'South', false),
    ('Madhya Pradesh', 'Madhya Pradesh', 'Central', false),
    ('Maharashtra', 'Maharashtra', 'West', false),
    ('Manipur', 'Manipur', 'North East', false),
    ('Meghalaya', 'Meghalaya', 'North East', false),
    ('Mizoram', 'Mizoram', 'North East', false),
    ('Nagaland', 'Nagaland', 'North East', false),
    ('Odisha', 'Odisha', 'East', false),
    ('Punjab', 'Punjab', 'North', false),
    ('Rajasthan', 'Rajasthan', 'North', false),
    ('Sikkim', 'Sikkim', 'North East', false),
    ('Tamil Nadu', 'Tamil Nadu', 'South', false),
    ('Telangana', 'Telangana', 'South', false),
    ('Tripura', 'Tripura', 'North East', false),
    ('Uttar Pradesh', 'Uttar Pradesh', 'North', false),
    ('Uttarakhand', 'Uttarakhand', 'North', false),
    ('West Bengal', 'West Bengal', 'East', false),
    ('Delhi', 'Delhi', 'North', true),
    ('Andaman and Nicobar Islands', 'Andaman and Nicobar Islands', 'South', false),
    ('Chandigarh', 'Chandigarh', 'North', false),
    ('Dadra and Nagar Haveli and Daman and Diu', 'Dadra and Nagar Haveli and Daman and Diu', 'West', false),
    ('Jammu and Kashmir', 'Jammu and Kashmir', 'North', false),
    ('Ladakh', 'Ladakh', 'North', false),
    ('Lakshadweep', 'Lakshadweep', 'South', false),
    ('Puducherry', 'Puducherry', 'South', false)
) AS v(name, state, zone, is_metro)
WHERE NOT EXISTS (
  SELECT 1 FROM cities c
  WHERE LOWER(c.name) = LOWER(v.name)
);

-- Ensure all state rows have is_state = TRUE
UPDATE cities
SET is_state = TRUE
WHERE LOWER(name) IN (
  'andhra pradesh', 'arunachal pradesh', 'assam', 'bihar', 'chhattisgarh',
  'goa', 'gujarat', 'haryana', 'himachal pradesh', 'jharkhand',
  'karnataka', 'kerala', 'madhya pradesh', 'maharashtra', 'manipur',
  'meghalaya', 'mizoram', 'nagaland', 'odisha', 'orissa', 'punjab',
  'rajasthan', 'sikkim', 'tamil nadu', 'telangana', 'tripura',
  'uttar pradesh', 'uttarakhand', 'west bengal', 'delhi',
  'andaman and nicobar islands', 'chandigarh',
  'dadra and nagar haveli and daman and diu', 'jammu and Kashmir',
  'ladakh', 'lakshadweep', 'puducherry'
);
