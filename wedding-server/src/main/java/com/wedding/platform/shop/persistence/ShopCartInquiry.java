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

import java.math.BigDecimal;

/** 商城购物车咨询实体，对应数据表 shop_cart_inquiry。 */
@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "shop_cart_inquiry")
public class ShopCartInquiry extends BaseBusinessEntity {

    /** 状态枚举。 */
    public enum Status { PENDING, CONTACTED, DONE, CANCELLED }

    /** 通知状态枚举。 */
    public enum NotifyStatus { SKIPPED, SENT, FAILED }

    @Column(name = "order_no", nullable = false, unique = true, length = 32)
    private String orderNo;

    @Column(name = "user_id", nullable = false)
    private Long userId;

    @Column(name = "items_json", nullable = false, columnDefinition = "LONGTEXT")
    private String itemsJson;

    @Column(name = "total_amount", nullable = false, precision = 12, scale = 2)
    private BigDecimal totalAmount;

    @Column(name = "item_count", nullable = false)
    private Integer itemCount;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 32)
    private Status status;

    @Enumerated(EnumType.STRING)
    @Column(name = "notify_status", nullable = false, length = 32)
    private NotifyStatus notifyStatus;
}
