-- 甄选订单退款：累计已退金额与积分扣回记在订单上，每次退款一行记录（支持部分/多次退款）。
ALTER TABLE shop_order ADD COLUMN refunded_amount DECIMAL(12,2) NOT NULL DEFAULT 0.00;
ALTER TABLE shop_order ADD COLUMN points_clawed_back INT NOT NULL DEFAULT 0;

CREATE TABLE shop_order_refund (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    order_id BIGINT NOT NULL,
    refund_no VARCHAR(64) NOT NULL,
    idempotency_key VARCHAR(64) NOT NULL,
    amount DECIMAL(12,2) NOT NULL,
    status VARCHAR(32) NOT NULL,
    reason VARCHAR(200) NULL,
    operator_id BIGINT NOT NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    finished_at TIMESTAMP NULL,
    CONSTRAINT uk_shop_refund_no UNIQUE (refund_no),
    CONSTRAINT uk_shop_refund_idempotency UNIQUE (idempotency_key),
    CONSTRAINT fk_shop_refund_order FOREIGN KEY (order_id) REFERENCES shop_order(id)
);
CREATE INDEX idx_shop_refund_order ON shop_order_refund(order_id, created_at);
