ALTER TABLE consultation_lead ADD COLUMN customer_id BIGINT NULL;
ALTER TABLE consultation_lead ADD COLUMN client_request_id VARCHAR(64) NULL;
ALTER TABLE consultation_lead ADD COLUMN client_request_hash VARCHAR(64) NULL;
ALTER TABLE consultation_lead ADD COLUMN service_id VARCHAR(64) NULL;
ALTER TABLE consultation_lead ADD COLUMN references_json TEXT NULL;
ALTER TABLE consultation_lead ADD COLUMN customer_requirements TEXT NULL;
ALTER TABLE consultation_lead ADD COLUMN next_follow_up_at DATETIME(6) NULL;
ALTER TABLE consultation_lead ADD COLUMN next_action VARCHAR(1000) NULL;
ALTER TABLE consultation_lead ADD COLUMN customer_message VARCHAR(2000) NULL;
CREATE UNIQUE INDEX uk_inquiry_customer_request ON consultation_lead(customer_id, client_request_id);
CREATE INDEX idx_inquiry_customer_created ON consultation_lead(customer_id, is_deleted, created_at);
CREATE INDEX idx_inquiry_owner_followup ON consultation_lead(assigned_admin_id, is_deleted, next_follow_up_at);
CREATE TABLE inquiry_customer_event (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    inquiry_id BIGINT NOT NULL,
    follow_status VARCHAR(32) NOT NULL,
    message VARCHAR(2000) NOT NULL,
    created_at TIMESTAMP(6) NOT NULL,
    CONSTRAINT fk_inquiry_event_lead FOREIGN KEY (inquiry_id) REFERENCES consultation_lead(id)
);
CREATE INDEX idx_inquiry_event_created ON inquiry_customer_event(inquiry_id, created_at, id);
