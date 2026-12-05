package com.wedding.platform.shop.persistence;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** 商城商品图片实体，对应数据表 shop_product_image。 */
@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "shop_product_image")
public class ShopProductImage {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "product_id", nullable = false)
    private Long productId;

    @Column(name = "image_path", nullable = false, length = 300)
    private String imagePath;

    @Column(name = "sort_order", nullable = false)
    private Integer sortOrder;

    /** MAIN 主图轮播 / DETAIL 详情长图 */
    @Column(name = "image_type", nullable = false, length = 16)
    private String imageType = "MAIN";
}
