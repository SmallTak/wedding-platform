package com.wedding.platform.operations.inquiry.persistence.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;

/** Consultation线索实体，对应数据表 consultation_lead。 */
@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "consultation_lead")
public class ConsultationLead {

    @Column(name = "service_label", length = 100)
    private String serviceLabel;

    @Column(name = "source_collection_id")
    private Long sourceCollectionId;

    @Column(name = "source_collection_title", length = 200)
    private String sourceCollectionTitle;

    @Column(name = "source_category_name", length = 100)
    private String sourceCategoryName;

    @Column(name = "customer_id") private Long customerId;
    @Column(name = "client_request_id", length = 64) private String clientRequestId;
    @Column(name = "client_request_hash", length = 64) private String clientRequestHash;
    @Column(name = "service_id", length = 64) private String serviceId;
    @Column(name = "references_json", columnDefinition = "TEXT") private String referencesJson;
    @Column(name = "customer_requirements", columnDefinition = "TEXT") private String customerRequirements;
    @org.hibernate.annotations.JdbcTypeCode(org.hibernate.type.SqlTypes.TIMESTAMP)
    @Column(name = "next_follow_up_at", columnDefinition = "DATETIME(6)") private Instant nextFollowUpAt;
    @Column(name = "next_action", length = 1000) private String nextAction;
    @Column(name = "customer_message", length = 2000) private String customerMessage;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "reference_code", nullable = false, unique = true, length = 32)
    private String referenceCode;

    @Column(nullable = false, length = 100)
    private String name;

    @Column(nullable = false, length = 120)
    private String contact;

    @Column(name = "wedding_date")
    private LocalDate weddingDate;

    @Enumerated(EnumType.STRING)
    @Column(name = "activity_type", length = 32)
    private InquiryActivityType activityType;

    @Column(name = "guest_count")
    private Integer guestCount;

    @Enumerated(EnumType.STRING)
    @Column(name = "budget_range", length = 32)
    private InquiryBudgetRange budgetRange;

    @Column(name = "venue_address", length = 300)
    private String venueAddress;

    @Column(name = "site_visit_required")
    private Boolean siteVisitRequired;

    @Column(name = "preferred_visit_date")
    private LocalDate preferredVisitDate;

    @Enumerated(EnumType.STRING)
    @Column(name = "site_visit_status", nullable = false, length = 32)
    private SiteVisitStatus siteVisitStatus = SiteVisitStatus.NOT_REQUESTED;

    @Column(name = "site_visit_at")
    private LocalDateTime siteVisitAt;

    @Column(name = "site_visit_address", length = 300)
    private String siteVisitAddress;

    @Column(name = "site_visit_assignee", length = 100)
    private String siteVisitAssignee;

    @Column(name = "site_visit_note", length = 2000)
    private String siteVisitNote;

    @Column(length = 200)
    private String region;

    @Column(name = "service_needs", nullable = false, length = 1000)
    private String serviceNeeds;

    @Column(length = 2000)
    private String remark;

    @Enumerated(EnumType.STRING)
    @Column(name = "follow_status", nullable = false, length = 32)
    private InquiryFollowStatus followStatus;

    @Column(name = "follow_note", length = 2000)
    private String followNote;

    @Column(name = "assigned_admin_id")
    private Long assignedAdminId;

    @Column(nullable = false, length = 32)
    private String source;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @Version
    @Column(nullable = false)
    private Long version;

    @Column(name = "is_deleted", nullable = false)
    private Boolean deleted;

    @Column(name = "deleted_at")
    private Instant deletedAt;

    @PrePersist
    void prePersist() {
        Instant now = Instant.now();
        createdAt = now;
        updatedAt = now;
        version = version == null ? 0L : version;
        deleted = deleted == null ? Boolean.FALSE : deleted;
    }

    @PreUpdate
    void preUpdate() {
        updatedAt = Instant.now();
    }
}
