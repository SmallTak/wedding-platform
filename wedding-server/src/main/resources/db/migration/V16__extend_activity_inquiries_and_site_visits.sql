ALTER TABLE consultation_lead ADD COLUMN activity_type VARCHAR(32) NULL;
ALTER TABLE consultation_lead ADD COLUMN guest_count INT NULL;
ALTER TABLE consultation_lead ADD COLUMN budget_range VARCHAR(32) NULL;
ALTER TABLE consultation_lead ADD COLUMN venue_address VARCHAR(300) NULL;
ALTER TABLE consultation_lead ADD COLUMN site_visit_required BOOLEAN NULL;
ALTER TABLE consultation_lead ADD COLUMN preferred_visit_date DATE NULL;
ALTER TABLE consultation_lead ADD COLUMN site_visit_status VARCHAR(32) NOT NULL DEFAULT 'NOT_REQUESTED';
ALTER TABLE consultation_lead ADD COLUMN site_visit_at DATETIME NULL;
ALTER TABLE consultation_lead ADD COLUMN site_visit_address VARCHAR(300) NULL;
ALTER TABLE consultation_lead ADD COLUMN site_visit_assignee VARCHAR(100) NULL;
ALTER TABLE consultation_lead ADD COLUMN site_visit_note VARCHAR(2000) NULL;

CREATE INDEX idx_consultation_lead_activity
    ON consultation_lead (activity_type, is_deleted, created_at);
CREATE INDEX idx_consultation_lead_site_visit
    ON consultation_lead (site_visit_status, is_deleted, site_visit_at);
