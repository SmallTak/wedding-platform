-- 积分商品购物车咨询单：客户加购后提交（不支付、不扣积分），后端存明细快照并通知管理员。
CREATE TABLE shop_cart_inquiry (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    order_no VARCHAR(32) NOT NULL,
    user_id BIGINT NOT NULL,
    items_json LONGTEXT NOT NULL,
    total_points INT NOT NULL,
    item_count INT NOT NULL,
    status VARCHAR(32) NOT NULL,
    notify_status VARCHAR(32) NOT NULL DEFAULT 'SKIPPED',
    created_by BIGINT NOT NULL,
    updated_by BIGINT NOT NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    version BIGINT NOT NULL DEFAULT 0,
    is_deleted BOOLEAN NOT NULL DEFAULT FALSE,
    deleted_at TIMESTAMP NULL,
    CONSTRAINT uk_shop_cart_inquiry_no UNIQUE (order_no),
    CONSTRAINT fk_shop_cart_inquiry_user FOREIGN KEY (user_id) REFERENCES sys_user(id)
);
CREATE INDEX idx_shop_cart_inquiry_user ON shop_cart_inquiry(user_id, created_at);

-- 微信订阅消息配置（单行）：模板 ID 由管理员在公众平台申请后在后台填写；绑定码用于管理员在小程序里登记接收人。
CREATE TABLE wechat_notify_config (
    id BIGINT PRIMARY KEY,
    template_id VARCHAR(64) NULL,
    bind_code VARCHAR(32) NULL,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);
INSERT INTO wechat_notify_config (id, template_id, bind_code) VALUES (1, NULL, NULL);

-- 订阅消息接收人：管理员本人在小程序里用绑定码登记后，保存其 openid。
CREATE TABLE wechat_notify_receiver (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id BIGINT NOT NULL,
    open_id VARCHAR(128) NOT NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uk_wechat_notify_receiver_user UNIQUE (user_id),
    CONSTRAINT fk_wechat_notify_receiver_user FOREIGN KEY (user_id) REFERENCES sys_user(id)
);
