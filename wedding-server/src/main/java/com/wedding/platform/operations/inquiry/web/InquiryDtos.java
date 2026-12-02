package com.wedding.platform.operations.inquiry.web;

import com.wedding.platform.operations.inquiry.persistence.entity.InquiryFollowStatus;
import com.wedding.platform.operations.inquiry.persistence.entity.InquiryActivityType;
import com.wedding.platform.operations.inquiry.persistence.entity.InquiryBudgetRange;
import com.wedding.platform.operations.inquiry.persistence.entity.SiteVisitStatus;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

public final class InquiryDtos {

    private InquiryDtos() {
    }

    public record CreateInquiryRequest(
            @NotBlank(message = "Name is required")
            @Size(max = 100, message = "Name is too long")
            String name,
            @NotBlank(message = "Contact is required")
            @Size(min = 5, max = 120, message = "Contact must contain 5 to 120 characters")
            String contact,
            LocalDate weddingDate,
            @Size(max = 200, message = "Region is too long") String region,
            @NotBlank(message = "Service needs are required")
            @Size(max = 1000, message = "Service needs are too long")
            String serviceNeeds,
            @Size(max = 2000, message = "Remark is too long") String remark,
            @Size(max = 200, message = "Website field is too long") String website,
            LocalDate eventDate,
            InquiryActivityType activityType,
            @Min(value = 1, message = "Guest count must be at least 1")
            @Max(value = 100000, message = "Guest count must not exceed 100000") Integer guestCount,
            InquiryBudgetRange budgetRange,
            @Size(max = 300, message = "Venue address is too long") String venueAddress,
            Boolean siteVisitRequired,
            LocalDate preferredVisitDate,
            @Size(max = 100) String serviceLabel,
            @Positive(message = "Source collection ID must be positive") Long sourceCollectionId
    ) {
    }

    public record SourceCollectionResponse(Long id, String title, String categoryName) { }

    public record InquiryReceipt(String referenceCode, Instant submittedAt) {
    }

    public record Option(String value, String label) { }
    public record ActivityGroup(String label, List<Option> options) { }
    public record InquiryOptions(
            List<ActivityGroup> activityGroups,
            List<Option> budgetRanges,
            List<Option> siteVisitStatuses
    ) { }

    public record UpdateSiteVisitRequest(
            @NotNull @PositiveOrZero Long version,
            @NotNull SiteVisitStatus status,
            LocalDateTime scheduledAt,
            @Size(max = 300) String address,
            @Size(max = 100) String assignee,
            @Size(max = 2000) String note
    ) { }

    public record UpdateInquiryRequest(
            @NotNull(message = "Version is required")
            @PositiveOrZero(message = "Version must not be negative")
            Long version,
            @NotNull(message = "Follow status is required")
            InquiryFollowStatus followStatus,
            @Size(max = 2000, message = "Follow note is too long") String followNote
    ) {
    }

    public record InquiryResponse(
            Long id,
            String referenceCode,
            String name,
            String contact,
            LocalDate weddingDate,
            String region,
            String serviceNeeds,
            String remark,
            InquiryFollowStatus followStatus,
            String followNote,
            Long assignedAdminId,
            String source,
            Instant createdAt,
            Instant updatedAt,
            Long version,
            LocalDate eventDate,
            InquiryActivityType activityType,
            Integer guestCount,
            InquiryBudgetRange budgetRange,
            String venueAddress,
            Boolean siteVisitRequired,
            LocalDate preferredVisitDate,
            SiteVisitStatus siteVisitStatus,
            LocalDateTime siteVisitAt,
            String siteVisitAddress,
            String siteVisitAssignee,
            String siteVisitNote,
            String serviceLabel,
            Long sourceCollectionId,
            String sourceCollectionTitle,
            String sourceCategoryName,
            Long customerId,
            String serviceId,
            List<CustomerInquiryDtos.Reference> references,
            Instant nextFollowUpAt,
            String nextAction,
            String customerMessage,
            String assignedAdminName
    ) {
    }

    public record Assignee(Long id, String displayName) { }
    public record WorkflowRequest(
            @NotNull @PositiveOrZero Long version,
            @Positive Long assignedAdminId,
            @NotNull InquiryFollowStatus followStatus,
            @Size(max = 2000) String followNote,
            Instant nextFollowUpAt,
            @Size(max = 1000) String nextAction,
            @Size(max = 2000) String customerMessage
    ) { }

    public record TaskQueue(long total, List<InquiryResponse> items) { }

    public record InquiryTasks(Instant generatedAt, String timeZone, LocalDateTime visitWindowEnd,
                               TaskQueue newInquiries, TaskQueue followUps, TaskQueue siteVisits) { }

    public record InquiryPage(
            List<InquiryResponse> content,
            int page,
            int size,
            long totalElements,
            int totalPages
    ) {
    }
}
