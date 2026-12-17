CREATE TABLE idempotency_requests (
    id BIGSERIAL PRIMARY KEY,
    request_scope VARCHAR(150) NOT NULL,
    idempotency_key VARCHAR(100) NOT NULL,
    request_hash VARCHAR(64) NOT NULL,
    response_body TEXT,
    http_status INTEGER,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT uq_idempotency_scope_key
        UNIQUE (request_scope, idempotency_key)
);

CREATE INDEX idx_idempotency_created_at
ON idempotency_requests(created_at);