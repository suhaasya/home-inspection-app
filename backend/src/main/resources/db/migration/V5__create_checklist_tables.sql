CREATE TABLE inspection_sections (
    id VARCHAR(40) PRIMARY KEY,
    inspection_id VARCHAR(40) NOT NULL REFERENCES inspections(id),
    section_key VARCHAR(60) NOT NULL,
    title VARCHAR(120) NOT NULL,
    sort_order INTEGER NOT NULL,
    descriptor_schema_json JSONB NOT NULL DEFAULT '[]'::jsonb,
    descriptors_json JSONB NOT NULL DEFAULT '{}'::jsonb,
    notes TEXT,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    UNIQUE (inspection_id, section_key)
);

CREATE INDEX idx_inspection_sections_inspection ON inspection_sections (inspection_id, sort_order);

CREATE TABLE inspection_items (
    id VARCHAR(40) PRIMARY KEY,
    section_id VARCHAR(40) NOT NULL REFERENCES inspection_sections(id),
    title VARCHAR(160) NOT NULL,
    sort_order INTEGER NOT NULL,
    status VARCHAR(20),
    not_inspected_reason VARCHAR(500),
    is_custom BOOLEAN NOT NULL DEFAULT false,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE INDEX idx_inspection_items_section ON inspection_items (section_id, sort_order);