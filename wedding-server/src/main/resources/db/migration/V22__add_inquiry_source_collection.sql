ALTER TABLE consultation_lead ADD COLUMN source_collection_id BIGINT NULL;
ALTER TABLE consultation_lead ADD COLUMN source_collection_title VARCHAR(200) NULL;
ALTER TABLE consultation_lead ADD COLUMN source_category_name VARCHAR(100) NULL;
