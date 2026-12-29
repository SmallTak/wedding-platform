ALTER TABLE work_collection ADD COLUMN cover_focus_x DOUBLE;
ALTER TABLE work_collection ADD COLUMN cover_focus_y DOUBLE;
ALTER TABLE work_collection ADD COLUMN hero_photo_id BIGINT;
ALTER TABLE work_collection ADD CONSTRAINT fk_collection_hero_photo
    FOREIGN KEY (hero_photo_id) REFERENCES collection_photo (id);
