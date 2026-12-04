-- 糖诗甄选订单：购物车结算后建单，走微信支付（APIv3 JSAPI），支付成功按金额赠积分。
CREATE TABLE shop_order (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    order_no VARCHAR(32) NOT NULL,
    user_id BIGINT NOT NULL,
    items_json LONGTEXT NOT NULL,
    total_amount DECIMAL(12,2) NOT NULL,
    item_count INT NOT NULL,
    status VARCHAR(32) NOT NULL,
    transaction_id VARCHAR(64) NULL,
    paid_at TIMESTAMP NULL,
    points_awarded INT NOT NULL DEFAULT 0,
    points_awarded_at TIMESTAMP NULL,
    notify_status VARCHAR(32) NOT NULL DEFAULT 'SKIPPED',
    created_by BIGINT NOT NULL,
    updated_by BIGINT NOT NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    version BIGINT NOT NULL DEFAULT 0,
    is_deleted BOOLEAN NOT NULL DEFAULT FALSE,
    deleted_at TIMESTAMP NULL,
    CONSTRAINT uk_shop_order_no UNIQUE (order_no),
    CONSTRAINT fk_shop_order_user FOREIGN KEY (user_id) REFERENCES sys_user(id)
);
CREATE INDEX idx_shop_order_user ON shop_order(user_id, created_at);
CREATE INDEX idx_shop_order_status ON shop_order(status, created_at);

-- 微信支付商户配置（单行，后台可配；私钥/公钥文件放服务器安全路径，库里只存路径）。
CREATE TABLE shop_pay_config (
    id BIGINT PRIMARY KEY,
    merchant_id VARCHAR(32) NULL,
    merchant_serial VARCHAR(64) NULL,
    api_v3_key VARCHAR(64) NULL,
    private_key_path VARCHAR(300) NULL,
    public_key_path VARCHAR(300) NULL,
    public_key_id VARCHAR(64) NULL,
    notify_base_url VARCHAR(200) NULL,
    points_per_yuan DECIMAL(8,4) NOT NULL DEFAULT 1.0000,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);
INSERT INTO shop_pay_config (id, points_per_yuan) VALUES (1, 1.0000);
