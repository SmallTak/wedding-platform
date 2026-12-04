package com.wedding.platform.shop.web;

import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

public final class ShopOrderDtos {
    private ShopOrderDtos() {}

    public record CreateOrderRequest(
            @NotEmpty @Size(max = 50) @Valid List<ShopInquiryDtos.CartItemRequest> items
    ) {}

    public record OrderResponse(
            Long id, String orderNo, Long userId, String customerName, String mobile, String contactPhone,
            List<ShopInquiryDtos.ItemSnapshot> items, BigDecimal totalAmount, int itemCount, String status,
            String transactionId, Instant paidAt, int pointsAwarded, String notifyStatus, Instant createdAt
    ) {}

    public record OrderStatusRequest(
            @Pattern(regexp = "COMPLETED|CANCELLED") String status
    ) {}

    public record PayConfigRequest(
            @Size(max = 32) String merchantId,
            @Size(max = 64) String merchantSerial,
            @Size(max = 64) String apiV3Key,
            @Size(max = 64) String publicKeyId,
            @Size(max = 200) String notifyBaseUrl
    ) {}

    public record PayConfigResponse(
            String merchantId, String merchantSerial, boolean apiV3KeySet, String apiV3KeyMasked,
            String publicKeyId, String notifyBaseUrl,
            boolean privateKeyConfigured, boolean publicKeyConfigured, boolean paymentReady,
            BigDecimal pointsPerYuan
    ) {}

    public record PointsRuleRequest(
            @NotNull @DecimalMin("0") @DecimalMax("100") BigDecimal pointsPerYuan
    ) {}
}
