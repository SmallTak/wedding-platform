ALTER TABLE content_category ADD COLUMN parent_id BIGINT NULL;
ALTER TABLE content_category ADD CONSTRAINT fk_content_category_parent
    FOREIGN KEY (parent_id) REFERENCES content_category(id);
CREATE INDEX idx_content_category_parent ON content_category(parent_id, is_deleted, sort_order);
