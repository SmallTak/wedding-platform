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
import java.time.Instant;

/** 商城订单实体，对应数据表 shop_order。 */
@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "shop_order")
public class ShopOrder extends BaseBusinessEntity {

    /** 状态枚举：待支付→已支付待核销→已核销；已支付→部分退款→已全额退款；已取消/已全额退款为终态；COMPLETED 为历史已完成状态保留。 */
    public enum Status { UNPAID, PAID, PARTIALLY_REFUNDED, REDEEMED, COMPLETED, REFUNDED, CANCELLED }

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

    @Column(name = "transaction_id", length = 64)
    private String transactionId;

    @Column(name = "paid_at")
    private Instant paidAt;

    @Column(name = "points_awarded", nullable = false)
    private Integer pointsAwarded = 0;

    @Column(name = "points_awarded_at")
    private Instant pointsAwardedAt;

    @Enumerated(EnumType.STRING)
    @Column(name = "notify_status", nullable = false, length = 32)
    private NotifyStatus notifyStatus = NotifyStatus.SKIPPED;

    @Column(name = "stock_deducted_at")
    private Instant stockDeductedAt;

    /** 线下核销码：支付成功后生成，唯一且不可猜，未支付为 null。 */
    @Column(name = "verify_code", unique = true, length = 16)
    private String verifyCode;

    /** 核销时间，未核销为 null。 */
    @Column(name = "redeemed_at")
    private Instant redeemedAt;

    /** 核销管理员用户ID，未核销为 null。 */
    @Column(name = "redeemed_by")
    private Long redeemedBy;

    /** 累计已成功退款金额（退款中金额由退款记录占用，不计入此字段）。 */
    @Column(name = "refunded_amount", nullable = false, precision = 12, scale = 2)
    private BigDecimal refundedAmount = BigDecimal.ZERO;

    /** 退款累计已扣回的赠送积分。 */
    @Column(name = "points_clawed_back", nullable = false)
    private Integer pointsClawedBack = 0;
}
