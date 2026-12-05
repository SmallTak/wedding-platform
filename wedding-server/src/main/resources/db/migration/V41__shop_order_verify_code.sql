-- 糖诗甄选线下核销：支付成功后生成唯一核销码，顾客到店出示、后台核销后订单变已核销。
ALTER TABLE shop_order ADD COLUMN verify_code VARCHAR(16) NULL;
ALTER TABLE shop_order ADD COLUMN redeemed_at TIMESTAMP NULL;
ALTER TABLE shop_order ADD COLUMN redeemed_by BIGINT NULL;
ALTER TABLE shop_order ADD CONSTRAINT uk_shop_order_verify_code UNIQUE (verify_code);
