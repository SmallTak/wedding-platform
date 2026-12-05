package com.wedding.platform.operations.inquiry.lifecycle;
import jakarta.validation.constraints.*;
import java.time.*;
import java.util.List;
/** 生命周期数据传输对象定义，包含生命周期接口的请求与响应结构。 */
public final class LifecycleDtos {
 private LifecycleDtos() {}
 /**
  * 报价创建记录。
  *
  * @param version 版本号
  * @param requestId 请求ID
  * @param title 标题
  * @param scope 作用域
  * @param exclusions 字符串
  * @param totalFen 总金额（分）
  * @param bookingFen 预约Fen
  * @param terms 条款
  * @param validUntil 有效直到
  * @param eventDate 活动日期
  * @param locationText 地点文本
  */
 public record QuoteCreate(@NotNull @PositiveOrZero Long version,@NotBlank @Pattern(regexp="[A-Za-z0-9_-]{16,64}") String requestId,
  @NotBlank @Size(max=200) String title,@NotBlank @Size(max=4000) String scope,@Size(max=4000) String exclusions,
  @NotNull @Min(1) @Max(100000000) Integer totalFen,@NotNull @Min(0) @Max(100000000) Integer bookingFen,
  @NotBlank @Size(max=8000) String terms,@NotNull Instant validUntil,@NotNull LocalDate eventDate,@NotBlank @Size(max=300) String locationText) {}
 /**
  * Command记录。
  *
  * @param version 版本号
  * @param requestId 请求ID
  */
 public record Command(@NotNull @PositiveOrZero Long version,@NotBlank @Pattern(regexp="[A-Za-z0-9_-]{16,64}") String requestId) {}
 /**
  * 调度更新记录。
  *
  * @param version 版本号
  * @param requestId 请求ID
  * @param eventDate 活动日期
  * @param locationText 地点文本
  * @param note 备注
  */
 public record ScheduleUpdate(@NotNull @PositiveOrZero Long version,@NotBlank @Pattern(regexp="[A-Za-z0-9_-]{16,64}") String requestId,
  @NotNull LocalDate eventDate,@NotBlank @Size(max=300) String locationText,@NotBlank @Size(max=2000) String note) {}
 /**
  * Execution更新记录。
  *
  * @param version 版本号
  * @param requestId 请求ID
  * @param status 状态
  * @param scheduledAt 已排期时间
  * @param arrangements 字符串
  * @param internalNote 内部备注
  */
 public record ExecutionUpdate(@NotNull @PositiveOrZero Long version,@NotBlank @Pattern(regexp="[A-Za-z0-9_-]{16,64}") String requestId,
  @NotBlank @Pattern(regexp="PLANNED|IN_PROGRESS|COMPLETED") String status,Instant scheduledAt,
  @NotBlank @Size(max=4000) String arrangements,@Size(max=4000) String internalNote) {}
 /**
  * 支付创建记录。
  *
  * @param version 版本号
  * @param requestId 请求ID
  * @param stage 阶段
  */
 public record PaymentCreate(@NotNull @PositiveOrZero Long version,@NotBlank @Pattern(regexp="[A-Za-z0-9_-]{16,64}") String requestId,
  @NotBlank @Pattern(regexp="BOOKING|BALANCE") String stage) {}
 /**
  * 请求创建记录。
  *
  * @param version 版本号
  * @param requestId 请求ID
  * @param type 类型
  * @param reason 原因说明
  * @param requestedDate requested日期
  */
 public record RequestCreate(@NotNull @PositiveOrZero Long version,@NotBlank @Pattern(regexp="[A-Za-z0-9_-]{16,64}") String requestId,
  @NotBlank @Pattern(regexp="RESCHEDULE|CANCEL|AFTER_SALES") String type,@NotBlank @Size(max=2000) String reason,LocalDate requestedDate) {}
 /**
  * 解析记录。
  *
  * @param version 版本号
  * @param requestId 请求ID
  * @param decision 字符串
  * @param customerMessage 客户消息
  */
 public record Resolve(@NotNull @PositiveOrZero Long version,@NotBlank @Pattern(regexp="[A-Za-z0-9_-]{16,64}") String requestId,
  @NotBlank @Pattern(regexp="APPROVE|REJECT") String decision,@NotBlank @Size(max=2000) String customerMessage) {}
 /**
  * 报价记录。
  *
  * @param id ID
  * @param versionNo 版本编号
  * @param status 状态
  * @param title 标题
  * @param scope 作用域
  * @param exclusions 字符串
  * @param totalFen 总金额（分）
  * @param bookingFen 预约Fen
  * @param balanceFen 余额Fen
  * @param terms 条款
  * @param validUntil 有效直到
  * @param eventDate 活动日期
  * @param locationText 地点文本
  * @param publishedAt 已发布时间
  * @param confirmedAt 已确认时间
  */
 public record Quote(Long id,int versionNo,String status,String title,String scope,String exclusions,int totalFen,int bookingFen,int balanceFen,
  String terms,Instant validUntil,LocalDate eventDate,String locationText,Instant publishedAt,Instant confirmedAt) {}
 /**
  * 调度记录。
  *
  * @param status 状态
  * @param eventDate 活动日期
  * @param locationText 地点文本
  * @param note 备注
  * @param confirmedAt 已确认时间
  */
 public record Schedule(String status,LocalDate eventDate,String locationText,String note,Instant confirmedAt) {}
 /**
  * 支付记录。
  *
  * @param quoteId 报价ID
  * @param stage 阶段
  * @param orderNo 订单编号
  * @param status 状态
  * @param amountFen 金额（分）
  * @param canPay 是否can支付
  * @param blockedReason blocked原因
  */
 public record Payment(Long quoteId,String stage,String orderNo,String status,int amountFen,boolean canPay,String blockedReason) {}
 /**
  * Financial记录。
  *
  * @param totalFen 总金额（分）
  * @param paidFen 已支付Fen
  * @param refundedFen 已退款Fen
  * @param outstandingFen 长整型数值
  */
 public record Financial(int totalFen,long paidFen,long refundedFen,long outstandingFen) {}
 /**
  * Execution记录。
  *
  * @param status 状态
  * @param scheduledAt 已排期时间
  * @param arrangements 字符串
  * @param completedAt 已完成时间
  */
 public record Execution(String status,Instant scheduledAt,String arrangements,Instant completedAt) {}
 /**
  * 服务请求记录。
  *
  * @param id ID
  * @param type 类型
  * @param status 状态
  * @param reason 原因说明
  * @param requestedDate requested日期
  * @param reply 回复
  * @param createdAt 创建时间
  * @param handledAt handled时间
  */
 public record ServiceRequest(Long id,String type,String status,String reason,LocalDate requestedDate,String reply,Instant createdAt,Instant handledAt) {}
 /**
  * 事件记录。
  *
  * @param id ID
  * @param type 类型
  * @param message 消息
  * @param createdAt 创建时间
  */
 public record Event(Long id,String type,String message,Instant createdAt) {}
 /**
  * 生命周期记录。
  *
  * @param inquiryId 咨询ID
  * @param version 版本号
  * @param status 状态
  * @param stage 阶段
  * @param nextStep next步骤
  * @param acceptedQuoteId 已接受报价ID
  * @param quotes 报价
  * @param schedule 调度
  * @param payments 支付
  * @param financial 参数
  * @param execution 参数
  * @param requests 请求
  * @param timeline 列表
  * @param internalNote 内部备注
  */
 public record Lifecycle(Long inquiryId,long version,String status,String stage,String nextStep,Long acceptedQuoteId,List<Quote> quotes,
  Schedule schedule,List<Payment> payments,Financial financial,Execution execution,List<ServiceRequest> requests,List<Event> timeline,String internalNote) {}
}
