CREATE TABLE pdf_jobs (
    id VARCHAR(40) PRIMARY KEY,
    inspection_id VARCHAR(40) NOT NULL REFERENCES inspections(id) ON DELETE CASCADE,
    requested_by VARCHAR(40) NOT NULL REFERENCES users(id),
    status VARCHAR(20) NOT NULL DEFAULT 'PENDING',
    mark_completed BOOLEAN NOT NULL DEFAULT true,
    storage_key VARCHAR(512),
    file_size_bytes BIGINT,
    error_message VARCHAR(500),
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    started_at TIMESTAMPTZ,
    completed_at TIMESTAMPTZ
);

CREATE INDEX idx_pdf_jobs_inspection_created ON pdf_jobs (inspection_id, created_at DESC);