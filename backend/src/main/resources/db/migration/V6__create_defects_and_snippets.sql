CREATE TABLE defects (
    id VARCHAR(40) PRIMARY KEY,
    item_id VARCHAR(40) NOT NULL REFERENCES inspection_items(id) ON DELETE CASCADE,
    severity VARCHAR(20) NOT NULL,
    title VARCHAR(160) NOT NULL,
    location VARCHAR(160),
    description TEXT NOT NULL,
    recommendation TEXT NOT NULL,
    sort_order INTEGER NOT NULL DEFAULT 0,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE INDEX idx_defects_item ON defects (item_id, sort_order);

CREATE TABLE comment_snippets (
    id VARCHAR(40) PRIMARY KEY,
    section_key VARCHAR(60) NOT NULL,
    title VARCHAR(160) NOT NULL,
    default_severity VARCHAR(20) NOT NULL,
    description TEXT NOT NULL,
    recommendation TEXT NOT NULL,
    created_by VARCHAR(40) REFERENCES users(id),
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE INDEX idx_comment_snippets_section ON comment_snippets (section_key, id DESC);