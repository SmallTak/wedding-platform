package com.wedding.platform.shop.persistence;

import com.wedding.platform.platform.persistence.BaseBusinessEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;

/** 商城商品规格实体，对应数据表 shop_product_variant。 */
@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "shop_product_variant")
public class ShopProductVariant extends BaseBusinessEntity {

    @Column(name = "product_id", nullable = false)
    private Long productId;

    @Column(nullable = false, length = 100)
    private String name;

    @Column(name = "price", nullable = false, precision = 10, scale = 2)
    private BigDecimal price;

    @Column(nullable = false)
    private Integer stock;

    @Column(name = "sort_order", nullable = false)
    private Integer sortOrder;

    @Column(nullable = false, length = 32)
    private String status;

    @Column(name = "image_path", length = 300)
    private String imagePath;
}
