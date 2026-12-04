package com.wedding.platform.shop.web;

import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

public final class ShopDtos {
    private ShopDtos() {}

    public record CategoryRequest(
            @NotBlank @Size(max = 50) String name,
            @NotNull @PositiveOrZero @Max(999_999) Integer sortOrder,
            @Pattern(regexp = "ACTIVE|DISABLED") String status,
            @PositiveOrZero Long version
    ) {}

    public record CategoryResponse(
            Long id, String name, int sortOrder, String status, long productCount, long version
    ) {}

    public record VariantRequest(
            @Positive Long id,
            @NotBlank @Size(max = 100) String name,
            @NotNull @DecimalMin("0.01") @Digits(integer = 8, fraction = 2) BigDecimal price,
            @NotNull @PositiveOrZero @Max(1_000_000) Integer stock,
            @PositiveOrZero @Max(999_999) Integer sortOrder,
            @Pattern(regexp = "ACTIVE|DISABLED") String status,
            @Size(max = 300) String imagePath
    ) {}

    public record VariantResponse(
            Long id, String name, BigDecimal price, int stock, int sortOrder, String status, String imagePath
    ) {}

    public record ProductRequest(
            @NotBlank @Size(max = 100) String name,
            @Size(max = 80) String subtitle,
            @Size(max = 300) String summary,
            @Size(max = 4000) String description,
            @Size(max = 120) String specification,
            @Size(max = 500) String usageNote,
            @Size(max = 300) String imagePath,
            @Valid List<@Size(max = 300) String> imagePaths,
            @Valid List<@Size(max = 300) String> detailImagePaths,
            @Positive Long categoryId,
            @Valid List<VariantRequest> variants,
            @NotNull @DecimalMin("0.01") @Digits(integer = 8, fraction = 2) BigDecimal price,
            @NotNull @PositiveOrZero @Max(1_000_000) Integer stock,
            @NotNull @PositiveOrZero @Max(999_999) Integer sortOrder,
            @Pattern(regexp = "ACTIVE|DISABLED") String status,
            @PositiveOrZero Long version
    ) {}

    public record ProductResponse(
            Long id, String name, String subtitle, String summary, String description,
            String specification, String usageNote, String imagePath, List<String> imagePaths,
            List<String> detailImagePaths, Long categoryId, String categoryName,
            List<VariantResponse> variants,
            BigDecimal price, int stock, String status, int sortOrder, long version
    ) {}

    public record ProductStatusRequest(
            @NotNull @Pattern(regexp = "ACTIVE|DISABLED") String status,
            @PositiveOrZero Long version
    ) {}

    public record ImageResponse(String path) {}

    public record BirthdayConfigRequest(
            @Size(max = 64) String templateId,
            @Size(max = 200) String blessing
    ) {}

    public record BirthdayConfigResponse(String templateId, String blessing) {}

    public record BirthdaySendResponse(boolean sent, String message) {}

    public record AdjustRequest(
            @NotNull Integer delta,
            @NotBlank @Size(max = 200) String reason,
            @Size(max = 300) String voucherPath
    ) {}

    public record BalanceResponse(Long userId, int balance) {}

    public record LedgerEntry(Long id, int delta, int balanceAfter, String reason, String voucherPath, Instant createdAt) {}

    public record AdminLedgerEntry(
            Long id, Long userId, String customerName, String mobile, String avatarPath,
            int delta, int balanceAfter, String reason, String voucherPath, Instant createdAt
    ) {}

    public record RedeemRequest(@NotNull @Positive Long productId) {}

    public record RedemptionResponse(
            Long id, String orderNo, String pickupCode, Long userId, String customerName,
            Long productId, String productName, int pointsCost, String status,
            Instant createdAt, Instant redeemedAt
    ) {}
}
