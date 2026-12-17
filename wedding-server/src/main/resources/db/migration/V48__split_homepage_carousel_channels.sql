ALTER TABLE homepage_carousel_item
    ADD COLUMN channel VARCHAR(16) NOT NULL DEFAULT 'WEB';

-- Rebind the photo FK so H2 does not retain the old unique index as its backing index.
ALTER TABLE homepage_carousel_item
    ADD CONSTRAINT uk_homepage_carousel_photo_channel UNIQUE (photo_id, channel);

ALTER TABLE homepage_carousel_item DROP FOREIGN KEY fk_homepage_carousel_photo;
ALTER TABLE homepage_carousel_item DROP INDEX uk_homepage_carousel_photo;
ALTER TABLE homepage_carousel_item
    ADD CONSTRAINT fk_homepage_carousel_photo FOREIGN KEY (photo_id) REFERENCES collection_photo (id);

INSERT INTO homepage_carousel_item
    (channel, photo_id, sort_order, focal_x, focal_y, status, created_by, updated_by)
SELECT 'MINIAPP', photo_id, sort_order, focal_x, focal_y, status, created_by, updated_by
FROM homepage_carousel_item
WHERE channel = 'WEB' AND status = 'ACTIVE' AND is_deleted = FALSE;
