package com.wedding.platform.shop.persistence;

import com.wedding.platform.platform.persistence.BaseBusinessEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;

/** 商城兑换实体，对应数据表 shop_redemption。 */
@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "shop_redemption")
public class ShopRedemption extends BaseBusinessEntity {

    /** 状态枚举。 */
    public enum Status { PENDING_PICKUP, REDEEMED, CANCELLED }

    @Column(name = "order_no", nullable = false, unique = true, length = 32)
    private String orderNo;

    @Column(name = "pickup_code", nullable = false, unique = true, length = 8)
    private String pickupCode;

    @Column(name = "user_id", nullable = false)
    private Long userId;

    @Column(name = "product_id", nullable = false)
    private Long productId;

    @Column(name = "product_name", nullable = false, length = 100)
    private String productName;

    @Column(name = "points_cost", nullable = false)
    private Integer pointsCost;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 32)
    private Status status;

    @Column(name = "redeemed_at")
    private Instant redeemedAt;

    @Column(name = "redeemed_by")
    private Long redeemedBy;

    @Column(name = "cancelled_at")
    private Instant cancelledAt;
}
