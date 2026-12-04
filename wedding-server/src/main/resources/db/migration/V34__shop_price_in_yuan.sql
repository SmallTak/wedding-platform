-- 糖诗甄选商品改金额定价（元）：原积分价数值直接转成金额数值；积分本身保留，改为线下兑换。
ALTER TABLE shop_product ADD COLUMN price DECIMAL(10,2) NOT NULL DEFAULT 0.00;
UPDATE shop_product SET price = points_price;
ALTER TABLE shop_product DROP COLUMN points_price;

ALTER TABLE shop_cart_inquiry ADD COLUMN total_amount DECIMAL(12,2) NOT NULL DEFAULT 0.00;
UPDATE shop_cart_inquiry SET total_amount = total_points;
ALTER TABLE shop_cart_inquiry DROP COLUMN total_points;

UPDATE system_permission SET name = '糖诗甄选商品' WHERE resource = '/shop/products';
