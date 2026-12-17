package com.wedding.platform.operations.site.persistence.entity;

import com.wedding.platform.platform.persistence.BaseBusinessEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;

@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(
        name = "homepage_carousel_item",
        uniqueConstraints = @UniqueConstraint(
                name = "uk_homepage_carousel_photo_channel",
                columnNames = {"photo_id", "channel"}
        )
)
/** 首页轮播图项实体，对应数据表 homepage_carousel_item。 */
public class HomepageCarouselItem extends BaseBusinessEntity {

    public enum Channel { WEB, MINIAPP }

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16)
    private Channel channel;

    @Column(name = "photo_id", nullable = false)
    private Long photoId;

    @Column(name = "sort_order", nullable = false)
    private Integer sortOrder;

    @Column(name = "focal_x", nullable = false, precision = 5, scale = 2)
    private BigDecimal focalX;

    @Column(name = "focal_y", nullable = false, precision = 5, scale = 2)
    private BigDecimal focalY;

    @Column(nullable = false, length = 32)
    private String status;
}
