ALTER TABLE customer_profile ADD COLUMN contact_phone VARCHAR(32) NULL;
ALTER TABLE customer_profile ADD COLUMN city VARCHAR(100) NULL;

CREATE TABLE customer_favorite (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id BIGINT NOT NULL,
    collection_id BIGINT NOT NULL,
    is_deleted BOOLEAN NOT NULL DEFAULT FALSE,
    created_at TIMESTAMP NOT NULL,
    updated_at TIMESTAMP NOT NULL,
    CONSTRAINT uk_customer_favorite UNIQUE (user_id, collection_id),
    CONSTRAINT fk_customer_favorite_user FOREIGN KEY (user_id) REFERENCES sys_user(id),
    CONSTRAINT fk_customer_favorite_collection FOREIGN KEY (collection_id) REFERENCES work_collection(id)
);
CREATE INDEX idx_customer_favorite_list ON customer_favorite(user_id, is_deleted, updated_at, id);
