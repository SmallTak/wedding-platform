CREATE TABLE photo_upload_job (
    id VARCHAR(36) PRIMARY KEY,
    request_id VARCHAR(36) NOT NULL,
    collection_id BIGINT NOT NULL,
    operator_id BIGINT NOT NULL,
    original_name VARCHAR(255) NOT NULL,
    file_size BIGINT NOT NULL,
    content_type VARCHAR(64) NOT NULL,
    content_md5 VARCHAR(24) NOT NULL,
    staging_path VARCHAR(255) NOT NULL,
    status VARCHAR(20) NOT NULL,
    photo_id BIGINT NULL,
    failure_message VARCHAR(255) NULL,
    worker_token VARCHAR(36) NULL,
    lease_until TIMESTAMP NULL,
    attempts INT NOT NULL DEFAULT 0,
    staging_cleaned BOOLEAN NOT NULL DEFAULT FALSE,
    created_at TIMESTAMP NOT NULL,
    updated_at TIMESTAMP NOT NULL,
    expires_at TIMESTAMP NOT NULL,
    ip_address VARCHAR(64) NULL,
    CONSTRAINT uk_photo_upload_request UNIQUE (operator_id, request_id),
    CONSTRAINT fk_photo_upload_collection FOREIGN KEY (collection_id) REFERENCES work_collection(id),
    CONSTRAINT fk_photo_upload_operator FOREIGN KEY (operator_id) REFERENCES sys_user(id),
    CONSTRAINT fk_photo_upload_photo FOREIGN KEY (photo_id) REFERENCES collection_photo(id)
);
CREATE INDEX idx_photo_upload_queue ON photo_upload_job (status, lease_until, created_at);
CREATE INDEX idx_photo_upload_owner ON photo_upload_job (collection_id, operator_id, created_at);
CREATE INDEX idx_photo_upload_cleanup ON photo_upload_job (staging_cleaned, expires_at);
