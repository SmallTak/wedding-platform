package com.wedding.platform.shop.web;

import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

/** 商城数据传输对象定义，包含商城接口的请求与响应结构。 */
public final class ShopDtos {
    private ShopDtos() {}

    /**
     * 分类请求记录。
     *
     * @param name 名称
     * @param sortOrder 排序号
     * @param status 状态
     * @param version 版本号
     */
    public record CategoryRequest(
            @NotBlank @Size(max = 50) String name,
            @NotNull @PositiveOrZero @Max(999_999) Integer sortOrder,
            @Pattern(regexp = "ACTIVE|DISABLED") String status,
            @PositiveOrZero Long version
    ) {}

    /**
     * 分类响应记录。
     *
     * @param id ID
     * @param name 名称
     * @param sortOrder 排序号
     * @param status 状态
     * @param productCount 商品数量
     * @param version 版本号
     */
    public record CategoryResponse(
            Long id, String name, int sortOrder, String status, long productCount, long version
    ) {}

    /**
     * 规格请求记录。
     *
     * @param id ID
     * @param name 名称
     * @param price 价格
     * @param stock 库存
     * @param sortOrder 排序号
     * @param status 状态
     * @param imagePath 图片路径
     */
    public record VariantRequest(
            @Positive Long id,
            @NotBlank @Size(max = 100) String name,
            @NotNull @DecimalMin("0.01") @Digits(integer = 8, fraction = 2) BigDecimal price,
            @NotNull @PositiveOrZero @Max(1_000_000) Integer stock,
            @PositiveOrZero @Max(999_999) Integer sortOrder,
            @Pattern(regexp = "ACTIVE|DISABLED") String status,
            @Size(max = 300) String imagePath
    ) {}

    /**
     * 规格响应记录。
     *
     * @param id ID
     * @param name 名称
     * @param price 价格
     * @param stock 库存
     * @param sortOrder 排序号
     * @param status 状态
     * @param imagePath 图片路径
     */
    public record VariantResponse(
            Long id, String name, BigDecimal price, int stock, int sortOrder, String status, String imagePath
    ) {}

    /**
     * 商品请求记录。
     *
     * @param name 名称
     * @param subtitle 字符串
     * @param summary 汇总
     * @param description 描述
     * @param specification 查询规格
     * @param usageNote usage备注
     * @param imagePath 图片路径
     * @param imagePaths 图片Paths
     * @param detailImagePaths 详情图片Paths
     * @param categoryId 分类ID
     * @param variants 规格
     * @param price 价格
     * @param stock 库存
     * @param sortOrder 排序号
     * @param status 状态
     * @param version 版本号
     */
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

    /**
     * 商品响应记录。
     *
     * @param id ID
     * @param name 名称
     * @param subtitle 字符串
     * @param summary 汇总
     * @param description 描述
     * @param specification 查询规格
     * @param usageNote usage备注
     * @param imagePath 图片路径
     * @param imagePaths 图片Paths
     * @param detailImagePaths 详情图片Paths
     * @param categoryId 分类ID
     * @param categoryName 分类名称
     * @param variants 规格
     * @param price 价格
     * @param stock 库存
     * @param status 状态
     * @param sortOrder 排序号
     * @param version 版本号
     */
    public record ProductResponse(
            Long id, String name, String subtitle, String summary, String description,
            String specification, String usageNote, String imagePath, List<String> imagePaths,
            List<String> detailImagePaths, Long categoryId, String categoryName,
            List<VariantResponse> variants,
            BigDecimal price, int stock, String status, int sortOrder, long version
    ) {}

    /**
     * 商品状态请求记录。
     *
     * @param status 状态
     * @param version 版本号
     */
    public record ProductStatusRequest(
            @NotNull @Pattern(regexp = "ACTIVE|DISABLED") String status,
            @PositiveOrZero Long version
    ) {}

    /**
     * 图片响应记录。
     *
     * @param path 路径
     */
    public record ImageResponse(String path) {}

    /**
     * 生日配置请求记录。
     *
     * @param templateId 模板ID
     * @param blessing 祝福语，空则首页用默认句
     * @param points 生日赠送积分，缺省表示不修改
     * @param gift 赠送的东西，空表示首页改按积分写
     */
    public record BirthdayConfigRequest(
            @Size(max = 64) String templateId,
            @Size(max = 200) String blessing,
            @Min(0) @Max(10000) Integer points,
            @Size(max = 80) String gift
    ) {}

    /**
     * 生日配置响应记录。
     *
     * @param templateId 模板ID
     * @param blessing 祝福语
     * @param points 生日赠送积分
     * @param gift 赠送的东西，未配置时为空字符串
     */
    public record BirthdayConfigResponse(String templateId, String blessing, int points, String gift) {}

    /**
     * 生日发送响应记录。
     *
     * @param sent 是否已发送
     * @param message 消息
     */
    public record BirthdaySendResponse(boolean sent, String message) {}

    /**
     * 调整请求记录。
     *
     * @param delta 整型数值
     * @param reason 原因说明
     * @param voucherPath 凭证路径
     */
    public record AdjustRequest(
            @NotNull Integer delta,
            @NotBlank @Size(max = 200) String reason,
            @Size(max = 300) String voucherPath
    ) {}

    /**
     * 余额响应记录。
     *
     * @param userId 用户ID
     * @param balance 余额
     */
    public record BalanceResponse(Long userId, int balance) {}

    /**
     * 流水Entry记录。
     *
     * @param id ID
     * @param delta 整型数值
     * @param balanceAfter 变动后余额
     * @param reason 原因说明
     * @param voucherPath 凭证路径
     * @param createdAt 创建时间
     */
    public record LedgerEntry(Long id, int delta, int balanceAfter, String reason, String voucherPath, Instant createdAt) {}

    /**
     * 管理端流水Entry记录。
     *
     * @param id ID
     * @param userId 用户ID
     * @param customerName 客户名称
     * @param mobile 手机号
     * @param avatarPath 头像路径
     * @param delta 整型数值
     * @param balanceAfter 变动后余额
     * @param reason 原因说明
     * @param voucherPath 凭证路径
     * @param createdAt 创建时间
     */
    public record AdminLedgerEntry(
            Long id, Long userId, String customerName, String mobile, String avatarPath,
            int delta, int balanceAfter, String reason, String voucherPath, Instant createdAt
    ) {}

    /**
     * 兑换请求记录。
     *
     * @param productId 商品ID
     */
    public record RedeemRequest(@NotNull @Positive Long productId) {}

    /**
     * 兑换响应记录。
     *
     * @param id ID
     * @param orderNo 订单编号
     * @param pickupCode pickup编码
     * @param userId 用户ID
     * @param customerName 客户名称
     * @param productId 商品ID
     * @param productName 商品名称
     * @param pointsCost 积分Cost
     * @param status 状态
     * @param createdAt 创建时间
     * @param redeemedAt redeemed时间
     */
    public record RedemptionResponse(
            Long id, String orderNo, String pickupCode, Long userId, String customerName,
            Long productId, String productName, int pointsCost, String status,
            Instant createdAt, Instant redeemedAt
    ) {}
}
