-- WeChat customers have no verified mobile until explicitly bound. Never invent a phone number.
ALTER TABLE sys_user MODIFY COLUMN mobile VARCHAR(32) NULL;
CREATE TABLE wechat_identity (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id BIGINT NOT NULL,
    app_id VARCHAR(64) NOT NULL,
    open_id VARCHAR(128) NOT NULL,
    CONSTRAINT uk_wechat_identity UNIQUE (app_id, open_id),
    CONSTRAINT uk_wechat_user UNIQUE (app_id, user_id),
    CONSTRAINT fk_wechat_user FOREIGN KEY (user_id) REFERENCES sys_user(id)
);
CREATE TABLE reservation_settings (
    id BIGINT PRIMARY KEY,
    enabled BOOLEAN NOT NULL DEFAULT FALSE,
    amount_fen INT NOT NULL DEFAULT 0,
    payment_label VARCHAR(40) NOT NULL,
    terms TEXT NOT NULL,
    version BIGINT NOT NULL DEFAULT 0
);
INSERT INTO reservation_settings (id, enabled, amount_fen, payment_label, terms)
VALUES (1, FALSE, 0, '预约款', '');
CREATE TABLE reservation_order (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    order_no VARCHAR(32) NOT NULL UNIQUE,
    customer_id BIGINT NOT NULL,
    request_id VARCHAR(64) NOT NULL,
    request_hash VARCHAR(64) NOT NULL,
    service_id VARCHAR(64) NOT NULL,
    service_label VARCHAR(100) NOT NULL,
    contact_name VARCHAR(100) NOT NULL,
    contact_phone VARCHAR(32) NOT NULL,
    event_date DATE NOT NULL,
    location_text VARCHAR(300) NOT NULL,
    requirements TEXT NOT NULL,
    references_json TEXT NOT NULL,
    amount_fen INT NOT NULL,
    payment_label VARCHAR(40) NOT NULL,
    terms TEXT NOT NULL,
    settings_version BIGINT NOT NULL,
    status VARCHAR(32) NOT NULL,
    progress VARCHAR(32) NOT NULL,
    progress_note VARCHAR(1000) NOT NULL DEFAULT '',
    refund_reason VARCHAR(500),
    refund_review_note VARCHAR(500),
    refund_no VARCHAR(32) UNIQUE,
    transaction_id VARCHAR(64) UNIQUE,
    payment_started BOOLEAN NOT NULL DEFAULT FALSE,
    expires_at TIMESTAMP NOT NULL,
    paid_at TIMESTAMP NULL,
    refunded_at TIMESTAMP NULL,
    created_by BIGINT NOT NULL,
    updated_by BIGINT NOT NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    version BIGINT NOT NULL DEFAULT 0,
    is_deleted BOOLEAN NOT NULL DEFAULT FALSE,
    deleted_at TIMESTAMP NULL,
    CONSTRAINT uk_reservation_request UNIQUE (customer_id, request_id),
    CONSTRAINT fk_reservation_customer FOREIGN KEY (customer_id) REFERENCES sys_user(id)
);
CREATE INDEX idx_reservation_customer ON reservation_order(customer_id, created_at);
CREATE INDEX idx_reservation_state ON reservation_order(status, expires_at);
INSERT INTO system_permission (name, resource, parent_id, sort_order)
VALUES ('预约收款', '/operations/reservations', NULL, 95);
INSERT INTO system_role_permission (role_id, permission_id)
SELECT r.id, p.id FROM system_role r, system_permission p
WHERE r.code = 'ADMIN' AND p.resource = '/operations/reservations';
