package com.wedding.platform.operations.inquiry.web;

import com.wedding.platform.operations.inquiry.persistence.entity.InquiryFollowStatus;
import jakarta.validation.constraints.*;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

public final class CustomerInquiryDtos {
    private CustomerInquiryDtos() { }
    public record Create(
            @NotBlank @Pattern(regexp="[a-zA-Z0-9_-]{16,64}") String requestId,
            @NotBlank @Pattern(regexp="[a-zA-Z0-9_-]{1,64}") String serviceId,
            @NotBlank @Size(max=100) String contactName,
            @NotBlank @Pattern(regexp="1[0-9]{10}") String contactPhone,
            LocalDate eventDate,
            @Size(max=300) String locationText,
            @Size(max=4000) String requirements,
            @NotNull @Size(max=12) List<@NotNull @Positive Long> referenceIds
    ) { }
    public record Reference(Long id, String title) { }
    public record History(Long id, InquiryFollowStatus followStatus, String message, Instant createdAt) { }
    public record Inquiry(Long id, String referenceCode, Long version, String serviceId, String serviceLabel,
                          String contactName, String contactPhone, LocalDate eventDate, String locationText,
                          String requirements, List<Reference> references, InquiryFollowStatus followStatus,
                          String customerMessage, Instant createdAt, Instant updatedAt, List<History> history) { }
    public record InquiryPage(List<Inquiry> content, int page, int size, long totalElements, int totalPages) { }
}
