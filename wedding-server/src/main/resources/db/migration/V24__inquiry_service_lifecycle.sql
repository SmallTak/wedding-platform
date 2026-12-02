CREATE TABLE inquiry_lifecycle (
 inquiry_id BIGINT PRIMARY KEY,
 version BIGINT NOT NULL,
 status VARCHAR(20) NOT NULL,
 current_quote_id BIGINT,
 accepted_quote_id BIGINT,
 schedule_status VARCHAR(20) NOT NULL,
 event_date DATE,
 location_text VARCHAR(300),
 schedule_note TEXT,
 schedule_confirmed_at DATETIME(6),
 execution_status VARCHAR(20) NOT NULL,
 scheduled_at DATETIME(6),
 arrangements TEXT,
 internal_note TEXT,
 completed_at DATETIME(6),
 updated_at DATETIME(6) NOT NULL,
 CONSTRAINT fk_inquiry_lifecycle_lead FOREIGN KEY (inquiry_id) REFERENCES consultation_lead(id)
);

CREATE TABLE inquiry_quote (
 id BIGINT AUTO_INCREMENT PRIMARY KEY,
 inquiry_id BIGINT NOT NULL,
 version_no INT NOT NULL,
 title VARCHAR(200) NOT NULL,
 scope TEXT NOT NULL,
 exclusions TEXT,
 total_fen INT NOT NULL,
 booking_fen INT NOT NULL,
 terms TEXT NOT NULL,
 valid_until DATETIME(6) NOT NULL,
 event_date DATE NOT NULL,
 location_text VARCHAR(300) NOT NULL,
 published_at DATETIME(6) NOT NULL,
 confirmed_at DATETIME(6),
 CONSTRAINT fk_inquiry_quote_lead FOREIGN KEY (inquiry_id) REFERENCES consultation_lead(id)
);

CREATE INDEX idx_inquiry_quote_lead ON inquiry_quote(inquiry_id, id);

CREATE TABLE inquiry_service_request (
 id BIGINT AUTO_INCREMENT PRIMARY KEY,
 inquiry_id BIGINT NOT NULL,
 type VARCHAR(20) NOT NULL,
 status VARCHAR(20) NOT NULL,
 reason TEXT NOT NULL,
 requested_date DATE,
 reply TEXT,
 created_at DATETIME(6) NOT NULL,
 handled_at DATETIME(6),
 CONSTRAINT fk_inquiry_service_request_lead FOREIGN KEY (inquiry_id) REFERENCES consultation_lead(id)
);

CREATE INDEX idx_inquiry_service_request_lead ON inquiry_service_request(inquiry_id, id);

CREATE TABLE inquiry_lifecycle_event (
 id BIGINT AUTO_INCREMENT PRIMARY KEY,
 inquiry_id BIGINT NOT NULL,
 type VARCHAR(40) NOT NULL,
 message TEXT NOT NULL,
 created_at DATETIME(6) NOT NULL,
 CONSTRAINT fk_inquiry_lifecycle_event_lead FOREIGN KEY (inquiry_id) REFERENCES consultation_lead(id)
);

CREATE INDEX idx_inquiry_lifecycle_event_lead ON inquiry_lifecycle_event(inquiry_id, id);

CREATE TABLE inquiry_lifecycle_command (
 id BIGINT AUTO_INCREMENT PRIMARY KEY,
 inquiry_id BIGINT NOT NULL,
 actor_id BIGINT NOT NULL,
 request_id VARCHAR(64) NOT NULL,
 request_hash VARCHAR(64) NOT NULL,
 result_order_no VARCHAR(64),
 created_at DATETIME(6) NOT NULL,
 CONSTRAINT fk_inquiry_lifecycle_command_lead FOREIGN KEY (inquiry_id) REFERENCES consultation_lead(id)
);

CREATE INDEX idx_inquiry_lifecycle_command_lead ON inquiry_lifecycle_command(inquiry_id, id);

CREATE UNIQUE INDEX uk_inquiry_quote_revision ON inquiry_quote(inquiry_id,version_no);

CREATE UNIQUE INDEX uk_inquiry_lifecycle_command ON inquiry_lifecycle_command(inquiry_id,actor_id,request_id);

ALTER TABLE reservation_order ADD COLUMN inquiry_id BIGINT NULL;

ALTER TABLE reservation_order ADD COLUMN quote_id BIGINT NULL;

ALTER TABLE reservation_order ADD COLUMN payment_stage VARCHAR(20) NULL;

CREATE INDEX idx_reservation_inquiry ON reservation_order(inquiry_id);
