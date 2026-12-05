package com.wedding.platform.shop.persistence;

import com.wedding.platform.platform.persistence.BaseBusinessEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;

/** 商城商品实体，对应数据表 shop_product。 */
@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "shop_product")
public class ShopProduct extends BaseBusinessEntity {

    @Column(nullable = false, length = 100)
    private String name;

    @Column(length = 80)
    private String subtitle;

    @Column(length = 300)
    private String summary;

    @Column(length = 4000)
    private String description;

    @Column(length = 120)
    private String specification;

    @Column(name = "usage_note", length = 500)
    private String usageNote;

    @Column(name = "image_path", length = 300)
    private String imagePath;

    @Column(name = "price", nullable = false, precision = 10, scale = 2)
    private BigDecimal price;

    @Column(nullable = false)
    private Integer stock;

    @Column(nullable = false, length = 32)
    private String status;

    @Column(name = "sort_order", nullable = false)
    private Integer sortOrder;

    @Column(name = "category_id")
    private Long categoryId;
}
