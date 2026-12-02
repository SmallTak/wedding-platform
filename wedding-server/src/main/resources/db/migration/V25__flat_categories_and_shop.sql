-- 作品分类改为一级。子类保留原主键，作品仍挂在原来的分类上。
UPDATE content_category SET parent_id = NULL WHERE parent_id IS NOT NULL;

CREATE TABLE customer_point_account (
    user_id BIGINT PRIMARY KEY,
    balance INT NOT NULL,
    version BIGINT NOT NULL DEFAULT 0,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_point_account_user FOREIGN KEY (user_id) REFERENCES sys_user(id)
);

CREATE TABLE customer_point_ledger (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id BIGINT NOT NULL,
    delta INT NOT NULL,
    balance_after INT NOT NULL,
    reason VARCHAR(200) NOT NULL,
    operator_id BIGINT NOT NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_point_ledger_user FOREIGN KEY (user_id) REFERENCES sys_user(id)
);
CREATE INDEX idx_point_ledger_user ON customer_point_ledger(user_id, id);

CREATE TABLE shop_product (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    name VARCHAR(100) NOT NULL,
    image_path VARCHAR(300),
    points_price INT NOT NULL,
    stock INT NOT NULL,
    status VARCHAR(32) NOT NULL,
    sort_order INT NOT NULL,
    created_by BIGINT NOT NULL,
    updated_by BIGINT NOT NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    version BIGINT NOT NULL DEFAULT 0,
    is_deleted BOOLEAN NOT NULL DEFAULT FALSE,
    deleted_at TIMESTAMP NULL
);

CREATE TABLE shop_redemption (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    order_no VARCHAR(32) NOT NULL,
    pickup_code VARCHAR(8) NOT NULL,
    user_id BIGINT NOT NULL,
    product_id BIGINT NOT NULL,
    product_name VARCHAR(100) NOT NULL,
    points_cost INT NOT NULL,
    status VARCHAR(32) NOT NULL,
    redeemed_at TIMESTAMP NULL,
    redeemed_by BIGINT NULL,
    cancelled_at TIMESTAMP NULL,
    created_by BIGINT NOT NULL,
    updated_by BIGINT NOT NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    version BIGINT NOT NULL DEFAULT 0,
    is_deleted BOOLEAN NOT NULL DEFAULT FALSE,
    deleted_at TIMESTAMP NULL,
    CONSTRAINT uk_shop_redemption_no UNIQUE (order_no),
    CONSTRAINT uk_shop_redemption_code UNIQUE (pickup_code),
    CONSTRAINT fk_shop_redemption_user FOREIGN KEY (user_id) REFERENCES sys_user(id),
    CONSTRAINT fk_shop_redemption_product FOREIGN KEY (product_id) REFERENCES shop_product(id)
);
CREATE INDEX idx_shop_redemption_user ON shop_redemption(user_id, created_at);

INSERT INTO system_permission (name, resource, parent_id, sort_order)
VALUES ('积分商品', '/shop/products', NULL, 96);
INSERT INTO system_role_permission (role_id, permission_id)
SELECT r.id, p.id FROM system_role r, system_permission p
WHERE r.code = 'ADMIN' AND p.resource = '/shop/products';
