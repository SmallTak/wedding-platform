ALTER TABLE shop_product ADD COLUMN subtitle VARCHAR(80) NULL;
ALTER TABLE shop_product ADD COLUMN summary VARCHAR(300) NULL;
ALTER TABLE shop_product ADD COLUMN description VARCHAR(4000) NULL;
ALTER TABLE shop_product ADD COLUMN specification VARCHAR(120) NULL;
ALTER TABLE shop_product ADD COLUMN usage_note VARCHAR(500) NULL;

CREATE TABLE shop_product_image (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    product_id BIGINT NOT NULL,
    image_path VARCHAR(300) NOT NULL,
    sort_order INT NOT NULL,
    CONSTRAINT fk_shop_product_image_product FOREIGN KEY (product_id) REFERENCES shop_product(id)
);
CREATE INDEX idx_shop_product_image_product ON shop_product_image(product_id, sort_order, id);

INSERT INTO shop_product_image (product_id, image_path, sort_order)
SELECT id, image_path, 0 FROM shop_product
WHERE image_path IS NOT NULL AND image_path <> '';
