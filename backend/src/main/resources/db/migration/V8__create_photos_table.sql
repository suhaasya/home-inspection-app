CREATE TABLE photos (
    id VARCHAR(40) PRIMARY KEY,
    inspection_id VARCHAR(40) NOT NULL REFERENCES inspections(id) ON DELETE CASCADE,
    defect_id VARCHAR(40) REFERENCES defects(id) ON DELETE CASCADE,
    item_id VARCHAR(40) REFERENCES inspection_items(id) ON DELETE CASCADE,
    storage_key VARCHAR(512) NOT NULL,
    caption VARCHAR(250),
    sort_order INTEGER NOT NULL DEFAULT 0,
    file_size_bytes BIGINT NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT photos_target_check CHECK (
        (defect_id IS NOT NULL AND item_id IS NULL) OR (defect_id IS NULL AND item_id IS NOT NULL)
    )
);

CREATE INDEX idx_photos_inspection ON photos (inspection_id, id DESC);
CREATE INDEX idx_photos_defect ON photos (defect_id, sort_order);
CREATE INDEX idx_photos_item ON photos (item_id, sort_order);