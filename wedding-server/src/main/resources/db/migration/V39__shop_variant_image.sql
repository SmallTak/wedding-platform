-- 商品规格图（可选）：小程序详情选规格后轮播首图切到规格图
ALTER TABLE shop_product_variant ADD COLUMN image_path VARCHAR(300) NULL;
