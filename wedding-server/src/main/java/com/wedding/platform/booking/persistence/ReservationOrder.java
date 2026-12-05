package com.wedding.platform.booking.persistence;
import com.wedding.platform.platform.persistence.BaseBusinessEntity;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;
import java.time.*;
/** 预约订单实体，对应数据表 reservation_order。 */
@Getter @Setter @Entity @Table(name = "reservation_order")
public class ReservationOrder extends BaseBusinessEntity {
    @Column(name = "order_no", nullable = false, length = 32)
    private String orderNo;
    @Column(name = "customer_id", nullable = false)
    private Long customerId;
    @Column(name = "inquiry_id")
    private Long inquiryId;
    @Column(name = "quote_id")
    private Long quoteId;
    @Column(name = "payment_stage", length = 20)
    private String paymentStage;
    @Column(name = "request_id", nullable = false, length = 64)
    private String requestId;
    @Column(name = "request_hash", nullable = false, length = 64)
    private String requestHash;
    @Column(name = "service_id", nullable = false, length = 64)
    private String serviceId;
    @Column(name = "service_label", nullable = false, length = 100)
    private String serviceLabel;
    @Column(name = "contact_name", nullable = false, length = 100)
    private String contactName;
    @Column(name = "contact_phone", nullable = false, length = 32)
    private String contactPhone;
    @Column(name = "event_date", nullable = false)
    private LocalDate eventDate;
    @Column(name = "location_text", nullable = false, length = 300)
    private String locationText;
    @Column(name = "requirements", nullable = false, columnDefinition = "TEXT")
    private String requirements;
    @Column(name = "references_json", nullable = false, columnDefinition = "TEXT")
    private String referencesJson;
    @Column(name = "amount_fen", nullable = false)
    private Integer amountFen;
    @Column(name = "payment_label", nullable = false, length = 40)
    private String paymentLabel;
    @Column(name = "terms", nullable = false, columnDefinition = "TEXT")
    private String terms;
    @Column(name = "settings_version", nullable = false)
    private Long settingsVersion;
    @Column(name = "status", nullable = false, length = 32)
    private String status;
    @Column(name = "progress", nullable = false, length = 32)
    private String progress;
    @Column(name = "progress_note", nullable = false, length = 1000)
    private String progressNote;
    @Column(name = "refund_reason", nullable = true, length = 500)
    private String refundReason;
    @Column(name = "refund_review_note", nullable = true, length = 500)
    private String refundReviewNote;
    @Column(name = "refund_no", nullable = true, length = 32)
    private String refundNo;
    @Column(name = "transaction_id", nullable = true, length = 64)
    private String transactionId;
    @Column(name = "payment_started", nullable = false)
    private Boolean paymentStarted;
    @Column(name = "expires_at", nullable = false)
    private Instant expiresAt;
    @Column(name = "paid_at", nullable = true)
    private Instant paidAt;
    @Column(name = "refunded_at", nullable = true)
    private Instant refundedAt;
}
