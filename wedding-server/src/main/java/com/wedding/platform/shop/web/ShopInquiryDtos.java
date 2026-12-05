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

/** 商城咨询数据传输对象定义，包含商城咨询接口的请求与响应结构。 */
public final class ShopInquiryDtos {
    private ShopInquiryDtos() {}

    /**
     * 购物车项请求记录。
     *
     * @param productId 商品ID
     * @param variantId 规格ID
     * @param quantity 数量
     */
    public record CartItemRequest(
            @NotNull @Positive Long productId,
            @Positive Long variantId,
            @NotNull @Min(1) @Max(99) Integer quantity
    ) {}

    /**
     * 创建咨询请求记录。
     *
     * @param items 项
     */
    public record CreateInquiryRequest(
            @NotEmpty @Size(max = 50) @Valid List<CartItemRequest> items
    ) {}

    /**
     * 项Snapshot记录。
     *
     * @param productId 商品ID
     * @param productName 商品名称
     * @param imagePath 图片路径
     * @param price 价格
     * @param quantity 数量
     * @param subtotal 小计
     * @param variantId 规格ID
     * @param variantName 规格名称
     */
    public record ItemSnapshot(
            Long productId, String productName, String imagePath, @JsonAlias("pointsPrice") BigDecimal price, int quantity, BigDecimal subtotal,
            Long variantId, String variantName
    ) {}

    /**
     * 咨询响应记录。
     *
     * @param id ID
     * @param orderNo 订单编号
     * @param userId 用户ID
     * @param customerName 客户名称
     * @param mobile 手机号
     * @param contactPhone 联系人电话
     * @param items 项
     * @param totalAmount 合计金额
     * @param itemCount 项数量
     * @param status 状态
     * @param notifyStatus 通知状态
     * @param createdAt 创建时间
     */
    public record InquiryResponse(
            Long id, String orderNo, Long userId, String customerName, String mobile, String contactPhone,
            List<ItemSnapshot> items, BigDecimal totalAmount, int itemCount, String status, String notifyStatus,
            Instant createdAt
    ) {}

    /**
     * 状态请求记录。
     *
     * @param status 状态
     */
    public record StatusRequest(
            @jakarta.validation.constraints.Pattern(regexp = "PENDING|CONTACTED|DONE|CANCELLED") String status
    ) {}

    /**
     * 订阅请求记录。
     *
     * @param bindCode 绑定编码
     */
    public record SubscribeRequest(
            @jakarta.validation.constraints.NotBlank @Size(max = 32) String bindCode
    ) {}

    /**
     * 订阅响应记录。
     *
     * @param subscribed 布尔值
     * @param templateId 模板ID
     */
    public record SubscribeResponse(boolean subscribed, String templateId) {}

    /**
     * Subscription响应记录。
     *
     * @param subscribed 布尔值
     * @param templateId 模板ID
     */
    public record SubscriptionResponse(boolean subscribed, String templateId) {}

    /**
     * 通知模板响应记录。
     *
     * @param templateId 模板ID
     */
    public record NotifyTemplateResponse(String templateId) {}

    /**
     * 通知配置请求记录。
     *
     * @param templateId 模板ID
     * @param bindCode 绑定编码
     */
    public record NotifyConfigRequest(
            @Size(max = 64) String templateId,
            @Size(max = 32) String bindCode
    ) {}

    /**
     * 通知配置响应记录。
     *
     * @param templateId 模板ID
     * @param bindCode 绑定编码
     * @param receiverCount 接收人数量
     */
    public record NotifyConfigResponse(String templateId, String bindCode, int receiverCount) {}

    /**
     * 接收人响应记录。
     *
     * @param id ID
     * @param userId 用户ID
     * @param displayName 展示名称
     * @param createdAt 创建时间
     */
    public record ReceiverResponse(Long id, Long userId, String displayName, Instant createdAt) {}
}
