package com.wedding.platform.booking.web;
import jakarta.validation.constraints.*;
import java.time.*;
import java.util.List;
public final class ReservationDtos {
    private ReservationDtos() { }
    public record Settings(Long version, boolean enabled, int amountFen, String paymentLabel, String terms, boolean paymentReady) { }
    public record UpdateSettings(@NotNull @PositiveOrZero Long version, @NotNull Boolean enabled,
        @NotNull @Min(0) @Max(100000000) Integer amountFen, @NotBlank @Size(max=40) String paymentLabel,
        @NotNull @Size(max=8000) String terms) { }
    public record Create(@NotBlank @Pattern(regexp="[a-zA-Z0-9_-]{16,64}") String requestId,
        @NotNull @PositiveOrZero Long settingsVersion, @NotNull @AssertTrue Boolean acceptedTerms,
        @NotBlank @Size(max=64) String serviceId, @NotBlank @Size(max=100) String contactName,
        @NotBlank @Pattern(regexp="^1\\d{10}$") String contactPhone,
        @NotNull @FutureOrPresent LocalDate eventDate, @NotBlank @Size(max=300) String locationText,
        @NotNull @Size(max=4000) String requirements, @NotNull @Size(max=12) List<@NotNull @Positive Long> referenceIds) { }
    public record Reference(Long id, String title) { }
    public record Order(String orderNo, Long version, String serviceId, String serviceLabel, String contactName,
        String contactPhone, LocalDate eventDate, String locationText, String requirements, List<Reference> references,
        int amountFen, String paymentLabel, String terms, String status, String progress, String progressNote,
        String refundReason, String refundReviewNote, Instant expiresAt, Instant paidAt, Instant refundedAt, Instant createdAt,
        Long inquiryId, Long quoteId, String paymentStage) { }
    public record OrderPage(List<Order> content, int page, int size, long totalElements, int totalPages) { }
    public record Reason(@NotBlank @Size(max=500) String reason) { }
    public record Review(@NotNull @PositiveOrZero Long version, @NotNull Boolean approve, @NotBlank @Size(max=500) String reason) { }
    public record Progress(@NotNull @PositiveOrZero Long version,
        @NotBlank @Pattern(regexp="NEW|CONTACTING|CONFIRMED|COMPLETED") String progress,
        @NotNull @Size(max=1000) String note) { }
    public record Login(@NotBlank @Size(max=256) String code) { }
}
