-- 妆前妆后对比图：作品集图片增加对比组与角色（现有图片为空，不影响老流程）
ALTER TABLE collection_photo ADD COLUMN compare_group INT NULL;
ALTER TABLE collection_photo ADD COLUMN compare_role VARCHAR(16) NULL;
CREATE INDEX idx_collection_photo_compare ON collection_photo(collection_id, compare_group);
