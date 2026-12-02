package com.wedding.platform.operations.inquiry.lifecycle;
import jakarta.validation.constraints.*;
import java.time.*;
import java.util.List;
public final class LifecycleDtos {
 private LifecycleDtos() {}
 public record QuoteCreate(@NotNull @PositiveOrZero Long version,@NotBlank @Pattern(regexp="[A-Za-z0-9_-]{16,64}") String requestId,
  @NotBlank @Size(max=200) String title,@NotBlank @Size(max=4000) String scope,@Size(max=4000) String exclusions,
  @NotNull @Min(1) @Max(100000000) Integer totalFen,@NotNull @Min(0) @Max(100000000) Integer bookingFen,
  @NotBlank @Size(max=8000) String terms,@NotNull Instant validUntil,@NotNull LocalDate eventDate,@NotBlank @Size(max=300) String locationText) {}
 public record Command(@NotNull @PositiveOrZero Long version,@NotBlank @Pattern(regexp="[A-Za-z0-9_-]{16,64}") String requestId) {}
 public record ScheduleUpdate(@NotNull @PositiveOrZero Long version,@NotBlank @Pattern(regexp="[A-Za-z0-9_-]{16,64}") String requestId,
  @NotNull LocalDate eventDate,@NotBlank @Size(max=300) String locationText,@NotBlank @Size(max=2000) String note) {}
 public record ExecutionUpdate(@NotNull @PositiveOrZero Long version,@NotBlank @Pattern(regexp="[A-Za-z0-9_-]{16,64}") String requestId,
  @NotBlank @Pattern(regexp="PLANNED|IN_PROGRESS|COMPLETED") String status,Instant scheduledAt,
  @NotBlank @Size(max=4000) String arrangements,@Size(max=4000) String internalNote) {}
 public record PaymentCreate(@NotNull @PositiveOrZero Long version,@NotBlank @Pattern(regexp="[A-Za-z0-9_-]{16,64}") String requestId,
  @NotBlank @Pattern(regexp="BOOKING|BALANCE") String stage) {}
 public record RequestCreate(@NotNull @PositiveOrZero Long version,@NotBlank @Pattern(regexp="[A-Za-z0-9_-]{16,64}") String requestId,
  @NotBlank @Pattern(regexp="RESCHEDULE|CANCEL|AFTER_SALES") String type,@NotBlank @Size(max=2000) String reason,LocalDate requestedDate) {}
 public record Resolve(@NotNull @PositiveOrZero Long version,@NotBlank @Pattern(regexp="[A-Za-z0-9_-]{16,64}") String requestId,
  @NotBlank @Pattern(regexp="APPROVE|REJECT") String decision,@NotBlank @Size(max=2000) String customerMessage) {}
 public record Quote(Long id,int versionNo,String status,String title,String scope,String exclusions,int totalFen,int bookingFen,int balanceFen,
  String terms,Instant validUntil,LocalDate eventDate,String locationText,Instant publishedAt,Instant confirmedAt) {}
 public record Schedule(String status,LocalDate eventDate,String locationText,String note,Instant confirmedAt) {}
 public record Payment(Long quoteId,String stage,String orderNo,String status,int amountFen,boolean canPay,String blockedReason) {}
 public record Financial(int totalFen,long paidFen,long refundedFen,long outstandingFen) {}
 public record Execution(String status,Instant scheduledAt,String arrangements,Instant completedAt) {}
 public record ServiceRequest(Long id,String type,String status,String reason,LocalDate requestedDate,String reply,Instant createdAt,Instant handledAt) {}
 public record Event(Long id,String type,String message,Instant createdAt) {}
 public record Lifecycle(Long inquiryId,long version,String status,String stage,String nextStep,Long acceptedQuoteId,List<Quote> quotes,
  Schedule schedule,List<Payment> payments,Financial financial,Execution execution,List<ServiceRequest> requests,List<Event> timeline,String internalNote) {}
}
