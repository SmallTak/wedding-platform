-- 糖诗甄选商品功能补齐：分类、规格、库存扣减、详情图集、上下架与排序
CREATE TABLE shop_category (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    name VARCHAR(50) NOT NULL,
    sort_order INT NOT NULL DEFAULT 0,
    status VARCHAR(32) NOT NULL DEFAULT 'ACTIVE',
    created_by BIGINT NOT NULL,
    updated_by BIGINT NOT NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    version BIGINT NOT NULL DEFAULT 0,
    is_deleted BOOLEAN NOT NULL DEFAULT FALSE,
    deleted_at TIMESTAMP NULL
);
INSERT INTO shop_category (name, sort_order, status, created_by, updated_by)
VALUES ('默认分类', 0, 'ACTIVE', 1, 1);

ALTER TABLE shop_product ADD COLUMN category_id BIGINT NULL;
UPDATE shop_product SET category_id = (SELECT id FROM shop_category WHERE name = '默认分类' LIMIT 1)
WHERE category_id IS NULL;
ALTER TABLE shop_product ADD CONSTRAINT fk_shop_product_category FOREIGN KEY (category_id) REFERENCES shop_category(id);
CREATE INDEX idx_shop_product_category ON shop_product(category_id, sort_order, id);

-- 现有商品库存统一给大数，避免历史数据被库存拦截；后续在后台按真实库存维护
UPDATE shop_product SET stock = 999 WHERE is_deleted = FALSE;

-- 图片区分主图轮播与详情长图，存量图片默认主图
ALTER TABLE shop_product_image ADD COLUMN image_type VARCHAR(16) NOT NULL DEFAULT 'MAIN';

CREATE TABLE shop_product_variant (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    product_id BIGINT NOT NULL,
    name VARCHAR(100) NOT NULL,
    price DECIMAL(10,2) NOT NULL,
    stock INT NOT NULL DEFAULT 0,
    sort_order INT NOT NULL DEFAULT 0,
    status VARCHAR(32) NOT NULL DEFAULT 'ACTIVE',
    created_by BIGINT NOT NULL,
    updated_by BIGINT NOT NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    version BIGINT NOT NULL DEFAULT 0,
    is_deleted BOOLEAN NOT NULL DEFAULT FALSE,
    deleted_at TIMESTAMP NULL,
    CONSTRAINT fk_shop_variant_product FOREIGN KEY (product_id) REFERENCES shop_product(id)
);
CREATE INDEX idx_shop_variant_product ON shop_product_variant(product_id, sort_order, id);

-- 支付成功扣库存的幂等标记
ALTER TABLE shop_order ADD COLUMN stock_deducted_at TIMESTAMP NULL;

-- 模块改名：糖诗甄选商品 → 糖诗甄选
UPDATE system_permission SET name = '糖诗甄选' WHERE resource = '/shop/products';
