-- Create Address table for Oyo Audits
CREATE TABLE addresses (
    id BIGSERIAL PRIMARY KEY,
    city_id BIGINT REFERENCES cities(id) ON DELETE SET NULL,
    cluster TEXT,
    hub TEXT,
    landmark TEXT,
    full_address TEXT,
    pin TEXT,
    map_link TEXT
);

-- Create Hotel table (equivalent to Store for Oyo)
CREATE TABLE hotels (
    id BIGSERIAL PRIMARY KEY,
    code TEXT,
    name TEXT NOT NULL,
    operator TEXT,
    room_cnt INTEGER,
    phone TEXT,
    note TEXT,
    created_at DATE NOT NULL DEFAULT CURRENT_DATE,
    external_access_token TEXT,
    address_id BIGINT REFERENCES addresses(id) ON DELETE SET NULL
);

-- Create Oyo Internal Auditors table
CREATE TABLE oyo_internal_auditors (
    id BIGSERIAL PRIMARY KEY,
    name TEXT NOT NULL,
    employee_code TEXT,
    phone_num TEXT,
    email TEXT UNIQUE NOT NULL,
    password TEXT,
    role TEXT DEFAULT 'ROLE_AUDITOR',
    avatar TEXT,
    location TEXT,
    vehicle TEXT,
    active BOOLEAN NOT NULL DEFAULT TRUE
);

-- Create Oyo Audits table
CREATE TABLE oyo_audits (
    id BIGSERIAL PRIMARY KEY,
    hotel_id BIGINT REFERENCES hotels(id) ON DELETE CASCADE,
    completed_date DATE,
    status TEXT NOT NULL DEFAULT 'DRAFT',
    submitted_at TIMESTAMP,
    approved_at TIMESTAMP,
    approved_by_id BIGINT,
    approved_by_name TEXT,
    approved_by_email TEXT,
    rejected_at TIMESTAMP,
    rejected_by_id BIGINT,
    rejected_by_name TEXT,
    rejected_by_email TEXT,
    rejection_reason TEXT,
    notes TEXT,
    created_at DATE NOT NULL DEFAULT CURRENT_DATE,
    assigned_at TIMESTAMP,
    external_access_token TEXT
);

-- Create Assigned Oyo Auditors table (supports multiple auditors per Oyo audit)
CREATE TABLE assigned_oyo_auditors (
    id BIGSERIAL PRIMARY KEY,
    audit_id BIGINT NOT NULL REFERENCES oyo_audits(id) ON DELETE CASCADE,
    auditor_id BIGINT NOT NULL REFERENCES oyo_internal_auditors(id) ON DELETE CASCADE,
    assigned_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

-- Create Oyo Audit Selfies table
CREATE TABLE oyo_audit_selfies (
    id BIGSERIAL PRIMARY KEY,
    audit_id BIGINT NOT NULL REFERENCES oyo_audits(id) ON DELETE CASCADE,
    type TEXT NOT NULL,
    selfie_url TEXT NOT NULL,
    uploader_id BIGINT NOT NULL,
    uploader_name TEXT,
    uploader_email TEXT,
    captured_at TIMESTAMP,
    latitude DOUBLE PRECISION,
    longitude DOUBLE PRECISION
);

-- Create Oyo Audit Room Photos table
CREATE TABLE oyo_audit_room_photos (
    id BIGSERIAL PRIMARY KEY,
    audit_id BIGINT NOT NULL REFERENCES oyo_audits(id) ON DELETE CASCADE,
    photo_url TEXT NOT NULL,
    original_filename TEXT,
    file_size_bytes BIGINT,
    uploader_id BIGINT,
    uploader_name TEXT,
    uploaded_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

-- Create Oyo Audit Post Completion Changes table
CREATE TABLE oyo_audit_post_completion_changes (
    id BIGSERIAL PRIMARY KEY,
    audit_id BIGINT NOT NULL REFERENCES oyo_audits(id) ON DELETE CASCADE,
    changed_by TEXT,
    field_changed TEXT,
    old_value TEXT,
    new_value TEXT,
    changed_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);
