package com.wedding.platform.shop.web;

import com.fasterxml.jackson.annotation.JsonAlias;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

public final class ShopInquiryDtos {
    private ShopInquiryDtos() {}

    public record CartItemRequest(
            @NotNull @Positive Long productId,
            @Positive Long variantId,
            @NotNull @Min(1) @Max(99) Integer quantity
    ) {}

    public record CreateInquiryRequest(
            @NotEmpty @Size(max = 50) @Valid List<CartItemRequest> items
    ) {}

    public record ItemSnapshot(
            Long productId, String productName, String imagePath, @JsonAlias("pointsPrice") BigDecimal price, int quantity, BigDecimal subtotal,
            Long variantId, String variantName
    ) {}

    public record InquiryResponse(
            Long id, String orderNo, Long userId, String customerName, String mobile, String contactPhone,
            List<ItemSnapshot> items, BigDecimal totalAmount, int itemCount, String status, String notifyStatus,
            Instant createdAt
    ) {}

    public record StatusRequest(
            @jakarta.validation.constraints.Pattern(regexp = "PENDING|CONTACTED|DONE|CANCELLED") String status
    ) {}

    public record SubscribeRequest(
            @jakarta.validation.constraints.NotBlank @Size(max = 32) String bindCode
    ) {}

    public record SubscribeResponse(boolean subscribed, String templateId) {}

    public record SubscriptionResponse(boolean subscribed, String templateId) {}

    public record NotifyTemplateResponse(String templateId) {}

    public record NotifyConfigRequest(
            @Size(max = 64) String templateId,
            @Size(max = 32) String bindCode
    ) {}

    public record NotifyConfigResponse(String templateId, String bindCode, int receiverCount) {}

    public record ReceiverResponse(Long id, Long userId, String displayName, Instant createdAt) {}
}
