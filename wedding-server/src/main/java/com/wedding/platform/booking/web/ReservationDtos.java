package com.wedding.platform.booking.web;
import jakarta.validation.constraints.*;
import java.time.*;
import java.util.List;
/** 预约数据传输对象定义，包含预约接口的请求与响应结构。 */
public final class ReservationDtos {
    private ReservationDtos() { }
    /**
     * 设置记录。
     *
     * @param version 版本号
     * @param enabled 是否启用
     * @param amountFen 金额（分）
     * @param paymentLabel 支付标签
     * @param terms 条款
     * @param paymentReady 是否支付就绪
     */
    public record Settings(Long version, boolean enabled, int amountFen, String paymentLabel, String terms, boolean paymentReady) { }
    /**
     * 更新设置记录。
     *
     * @param version 版本号
     * @param enabled 是否启用
     * @param amountFen 金额（分）
     * @param paymentLabel 支付标签
     * @param terms 条款
     */
    public record UpdateSettings(@NotNull @PositiveOrZero Long version, @NotNull Boolean enabled,
        @NotNull @Min(0) @Max(100000000) Integer amountFen, @NotBlank @Size(max=40) String paymentLabel,
        @NotNull @Size(max=8000) String terms) { }
    /**
     * 创建记录。
     *
     * @param requestId 请求ID
     * @param settingsVersion 设置版本
     * @param acceptedTerms 是否已接受条款
     * @param serviceId 服务ID
     * @param contactName 联系人姓名
     * @param contactPhone 联系人电话
     * @param eventDate 活动日期
     * @param locationText 地点文本
     * @param requirements 需求
     * @param referenceIds 参考ID列表
     */
    public record Create(@NotBlank @Pattern(regexp="[a-zA-Z0-9_-]{16,64}") String requestId,
        @NotNull @PositiveOrZero Long settingsVersion, @NotNull @AssertTrue Boolean acceptedTerms,
        @NotBlank @Size(max=64) String serviceId, @NotBlank @Size(max=100) String contactName,
        @NotBlank @Pattern(regexp="^1\\d{10}$") String contactPhone,
        @NotNull @FutureOrPresent LocalDate eventDate, @NotBlank @Size(max=300) String locationText,
        @NotNull @Size(max=4000) String requirements, @NotNull @Size(max=12) List<@NotNull @Positive Long> referenceIds) { }
    /**
     * 参考记录。
     *
     * @param id ID
     * @param title 标题
     */
    public record Reference(Long id, String title) { }
    /**
     * 订单记录。
     *
     * @param orderNo 订单编号
     * @param version 版本号
     * @param serviceId 服务ID
     * @param serviceLabel 服务标签
     * @param contactName 联系人姓名
     * @param contactPhone 联系人电话
     * @param eventDate 活动日期
     * @param locationText 地点文本
     * @param requirements 需求
     * @param references 参考
     * @param amountFen 金额（分）
     * @param paymentLabel 支付标签
     * @param terms 条款
     * @param status 状态
     * @param progress 进度
     * @param progressNote 进度备注
     * @param refundReason 退款原因
     * @param refundReviewNote 退款审核备注
     * @param expiresAt 过期时间
     * @param paidAt 支付时间
     * @param refundedAt 退款时间
     * @param createdAt 创建时间
     * @param inquiryId 咨询ID
     * @param quoteId 报价ID
     * @param paymentStage 支付阶段
     */
    public record Order(String orderNo, Long version, String serviceId, String serviceLabel, String contactName,
        String contactPhone, LocalDate eventDate, String locationText, String requirements, List<Reference> references,
        int amountFen, String paymentLabel, String terms, String status, String progress, String progressNote,
        String refundReason, String refundReviewNote, Instant expiresAt, Instant paidAt, Instant refundedAt, Instant createdAt,
        Long inquiryId, Long quoteId, String paymentStage) { }
    /**
     * 订单分页记录。
     *
     * @param content 内容
     * @param page 页码（从 0 开始）
     * @param size 每页条数
     * @param totalElements 总记录数
     * @param totalPages 总页数
     */
    public record OrderPage(List<Order> content, int page, int size, long totalElements, int totalPages) { }
    /**
     * 原因记录。
     *
     * @param reason 原因说明
     */
    public record Reason(@NotBlank @Size(max=500) String reason) { }
    /**
     * 审核记录。
     *
     * @param version 版本号
     * @param approve 是否通过
     * @param reason 原因说明
     */
    public record Review(@NotNull @PositiveOrZero Long version, @NotNull Boolean approve, @NotBlank @Size(max=500) String reason) { }
    /**
     * 进度记录。
     *
     * @param version 版本号
     * @param progress 进度
     * @param note 备注
     */
    public record Progress(@NotNull @PositiveOrZero Long version,
        @NotBlank @Pattern(regexp="NEW|CONTACTING|CONFIRMED|COMPLETED") String progress,
        @NotNull @Size(max=1000) String note) { }
    /**
     * 登录记录。
     *
     * @param code 编码
     */
    public record Login(@NotBlank @Size(max=256) String code) { }
}
