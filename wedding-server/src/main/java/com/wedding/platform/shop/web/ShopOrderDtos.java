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

/** 商城订单数据传输对象定义，包含商城订单接口的请求与响应结构。 */
public final class ShopOrderDtos {
    private ShopOrderDtos() {}

    /**
     * 创建订单请求记录。
     *
     * @param items 项
     */
    public record CreateOrderRequest(
            @NotEmpty @Size(max = 50) @Valid List<ShopInquiryDtos.CartItemRequest> items
    ) {}

    /**
     * 订单响应记录。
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
     * @param transactionId 微信交易号
     * @param paidAt 支付时间
     * @param pointsAwarded 积分Awarded
     * @param notifyStatus 通知状态
     * @param createdAt 创建时间
     * @param verifyCode 线下核销码（支付成功后生成，未支付为空；全额退款后失效）
     * @param redeemedAt 核销时间（未核销为空）
     * @param redeemedByName 核销管理员名称（未核销为空）
     * @param refundedAmount 累计已成功退款金额
     * @param refundableAmount 当前剩余可退金额（实付减已退减退款中占用）
     * @param pointsClawedBack 退款累计已扣回积分
     * @param refunds 退款记录列表（新到旧）
     */
    public record OrderResponse(
            Long id, String orderNo, Long userId, String customerName, String mobile, String contactPhone,
            List<ShopInquiryDtos.ItemSnapshot> items, BigDecimal totalAmount, int itemCount, String status,
            String transactionId, Instant paidAt, int pointsAwarded, String notifyStatus, Instant createdAt,
            String verifyCode, Instant redeemedAt, String redeemedByName,
            BigDecimal refundedAmount, BigDecimal refundableAmount, int pointsClawedBack,
            List<RefundResponse> refunds
    ) {}

    /**
     * 退款记录响应。
     *
     * @param id ID
     * @param refundNo 退款单号
     * @param amount 退款金额
     * @param status 状态 PROCESSING/SUCCESS/FAILED/ABNORMAL/CLOSED
     * @param reason 退款原因
     * @param operatorName 操作管理员名称
     * @param createdAt 发起时间
     * @param finishedAt 完成时间（未完成为空）
     */
    public record RefundResponse(
            Long id, String refundNo, BigDecimal amount, String status, String reason,
            String operatorName, Instant createdAt, Instant finishedAt
    ) {}

    /**
     * 发起退款请求（支持部分/多次退款）。
     *
     * @param amount 本次退款金额（元，大于 0 且不超过剩余可退）
     * @param reason 退款原因
     * @param idempotencyKey 幂等键（同一次操作重试传同一值）
     */
    public record RefundRequest(
            @NotNull @DecimalMin("0.01") BigDecimal amount,
            @Size(max = 200) String reason,
            @jakarta.validation.constraints.NotBlank @Size(max = 64) String idempotencyKey
    ) {}

    /**
     * 核销码请求记录（后台按码查询/核销）。
     *
     * @param code 核销码
     */
    public record VerifyCodeRequest(
            @jakarta.validation.constraints.NotBlank @Size(max = 16) String code
    ) {}

    /**
     * 订单状态请求记录。
     *
     * @param status 状态
     */
    public record OrderStatusRequest(
            @Pattern(regexp = "COMPLETED|CANCELLED") String status
    ) {}

    /**
     * 支付配置请求记录。
     *
     * @param merchantId 商户号
     * @param merchantSerial 字符串
     * @param apiV3Key APIv3 密钥
     * @param publicKeyId 公开键ID
     * @param notifyBaseUrl 回调基础地址
     */
    public record PayConfigRequest(
            @Size(max = 32) String merchantId,
            @Size(max = 64) String merchantSerial,
            @Size(max = 64) String apiV3Key,
            @Size(max = 64) String publicKeyId,
            @Size(max = 200) String notifyBaseUrl
    ) {}

    /**
     * 支付配置响应记录。
     *
     * @param merchantId 商户号
     * @param merchantSerial 字符串
     * @param apiV3KeySet 是否APIV3键已设置
     * @param apiV3KeyMasked APIV3键Masked
     * @param publicKeyId 公开键ID
     * @param notifyBaseUrl 回调基础地址
     * @param privateKeyConfigured 是否私有键已配置
     * @param publicKeyConfigured 是否公开键已配置
     * @param paymentReady 是否支付就绪
     * @param pointsPerYuan 积分每Yuan
     * @param birthdayPoints 生日积分
     */
    public record PayConfigResponse(
            String merchantId, String merchantSerial, boolean apiV3KeySet, String apiV3KeyMasked,
            String publicKeyId, String notifyBaseUrl,
            boolean privateKeyConfigured, boolean publicKeyConfigured, boolean paymentReady,
            BigDecimal pointsPerYuan, int birthdayPoints
    ) {}

    /**
     * 积分规则请求记录。
     *
     * @param pointsPerYuan 积分每Yuan
     */
    public record PointsRuleRequest(
            @NotNull @DecimalMin("0") @DecimalMax("100") BigDecimal pointsPerYuan
    ) {}

    /**
     * 生日积分请求记录。
     *
     * @param birthdayPoints 生日积分
     */
    public record BirthdayPointsRequest(
            @NotNull @jakarta.validation.constraints.Min(0) @jakarta.validation.constraints.Max(10000) Integer birthdayPoints
    ) {}
}
