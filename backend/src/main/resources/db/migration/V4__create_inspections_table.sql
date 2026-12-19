CREATE TABLE inspections (
    id VARCHAR(40) PRIMARY KEY,
    inspector_id VARCHAR(40) NOT NULL REFERENCES users(id),
    status VARCHAR(20) NOT NULL DEFAULT 'DRAFT',
    property_address VARCHAR(300) NOT NULL,
    property_type VARCHAR(30),
    year_built INTEGER,
    sq_ft INTEGER,
    cover_photo_storage_key VARCHAR(512),
    inspection_date DATE NOT NULL,
    weather VARCHAR(120),
    utilities_json JSONB NOT NULL DEFAULT '{"water":"ON","gas":"ON","electric":"ON"}'::jsonb,
    client_name VARCHAR(120) NOT NULL,
    client_email VARCHAR(255),
    client_phone VARCHAR(40),
    agent_name VARCHAR(120),
    agent_email VARCHAR(255),
    agent_phone VARCHAR(40),
    pdf_storage_key VARCHAR(512),
    pdf_generated_at TIMESTAMPTZ,
    deleted_at TIMESTAMPTZ,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE INDEX idx_inspections_inspector_active ON inspections (inspector_id, id DESC) WHERE deleted_at IS NULL;
CREATE INDEX idx_inspections_status_active ON inspections (status, id DESC) WHERE deleted_at IS NULL;