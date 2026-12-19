CREATE TABLE idempotency_keys (
    id VARCHAR(40) PRIMARY KEY,
    actor_key VARCHAR(80) NOT NULL,
    idempotency_key VARCHAR(255) NOT NULL,
    http_method VARCHAR(10) NOT NULL,
    request_path VARCHAR(255) NOT NULL,
    request_hash VARCHAR(64) NOT NULL,
    status_code INTEGER,
    response_body TEXT,
    response_content_type VARCHAR(120),
    locked_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    expires_at TIMESTAMPTZ NOT NULL,
    CONSTRAINT uq_idempotency_actor_key UNIQUE (actor_key, idempotency_key)
);

CREATE INDEX idx_idempotency_keys_expires_at ON idempotency_keys (expires_at);
