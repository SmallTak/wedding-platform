package com.wedding.platform.operations.inquiry.persistence.repository;

import com.wedding.platform.operations.inquiry.persistence.entity.ConsultationLead;
import com.wedding.platform.operations.inquiry.persistence.entity.InquiryFollowStatus;
import com.wedding.platform.operations.inquiry.persistence.entity.InquiryActivityType;
import com.wedding.platform.operations.inquiry.persistence.entity.SiteVisitStatus;
import java.time.LocalDate;
import java.time.LocalDateTime;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;
import java.time.Instant;
import java.util.List;

public interface ConsultationLeadRepository extends JpaRepository<ConsultationLead, Long> {

    Optional<ConsultationLead> findByIdAndDeletedFalse(Long id);

    Optional<ConsultationLead> findByCustomerIdAndClientRequestId(Long customerId, String clientRequestId);
    Optional<ConsultationLead> findByIdAndCustomerIdAndDeletedFalse(Long id, Long customerId);
    Page<ConsultationLead> findAllByCustomerIdAndDeletedFalse(Long customerId, Pageable pageable);

    @org.springframework.data.jpa.repository.Lock(jakarta.persistence.LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT lead FROM ConsultationLead lead WHERE lead.id = :id AND lead.deleted = false")
    Optional<ConsultationLead> lockById(@Param("id") Long id);

    boolean existsByReferenceCode(String referenceCode);

    @Query("""
            SELECT lead
            FROM ConsultationLead lead
            WHERE lead.deleted = false
              AND (:assignedAdminId IS NULL OR (lead.assignedAdminId = :assignedAdminId AND lead.followStatus NOT IN (
                com.wedding.platform.operations.inquiry.persistence.entity.InquiryFollowStatus.COMPLETED,
                com.wedding.platform.operations.inquiry.persistence.entity.InquiryFollowStatus.INVALID)))
              AND (:overdue = false OR (lead.nextFollowUpAt < :now AND lead.followStatus NOT IN (
                com.wedding.platform.operations.inquiry.persistence.entity.InquiryFollowStatus.COMPLETED,
                com.wedding.platform.operations.inquiry.persistence.entity.InquiryFollowStatus.INVALID)))
              AND (:task IS NULL
                OR (:task = 'NEW' AND lead.followStatus = com.wedding.platform.operations.inquiry.persistence.entity.InquiryFollowStatus.NEW)
                OR (:task = 'FOLLOW_UP' AND lead.followStatus IN (
                    com.wedding.platform.operations.inquiry.persistence.entity.InquiryFollowStatus.CONTACTED,
                    com.wedding.platform.operations.inquiry.persistence.entity.InquiryFollowStatus.FOLLOWING))
                OR (:task = 'VISIT' AND lead.followStatus NOT IN (
                    com.wedding.platform.operations.inquiry.persistence.entity.InquiryFollowStatus.COMPLETED,
                    com.wedding.platform.operations.inquiry.persistence.entity.InquiryFollowStatus.INVALID)
                    AND (lead.siteVisitStatus = com.wedding.platform.operations.inquiry.persistence.entity.SiteVisitStatus.REQUESTED
                      OR (lead.siteVisitStatus = com.wedding.platform.operations.inquiry.persistence.entity.SiteVisitStatus.SCHEDULED
                        AND (lead.siteVisitAt IS NULL OR lead.siteVisitAt < :visitWindowEnd)))))
              AND (:followStatus IS NULL OR lead.followStatus = :followStatus)
              AND (:activityType IS NULL OR lead.activityType = :activityType)
              AND (:siteVisitStatus IS NULL OR lead.siteVisitStatus = :siteVisitStatus)
              AND (:eventDateFrom IS NULL OR lead.weddingDate >= :eventDateFrom)
              AND (:eventDateTo IS NULL OR lead.weddingDate <= :eventDateTo)
              AND (
                :keyword IS NULL
                OR LOWER(lead.referenceCode) LIKE LOWER(CONCAT('%', :keyword, '%'))
                OR LOWER(lead.name) LIKE LOWER(CONCAT('%', :keyword, '%'))
                OR LOWER(lead.contact) LIKE LOWER(CONCAT('%', :keyword, '%'))
                OR LOWER(lead.region) LIKE LOWER(CONCAT('%', :keyword, '%'))
                OR LOWER(lead.serviceNeeds) LIKE LOWER(CONCAT('%', :keyword, '%'))
                OR LOWER(lead.serviceLabel) LIKE LOWER(CONCAT('%', :keyword, '%'))
                OR LOWER(lead.venueAddress) LIKE LOWER(CONCAT('%', :keyword, '%'))
                OR LOWER(lead.siteVisitAssignee) LIKE LOWER(CONCAT('%', :keyword, '%'))
              )
            ORDER BY
              CASE WHEN :task = 'VISIT' THEN
                  CASE WHEN lead.siteVisitStatus = com.wedding.platform.operations.inquiry.persistence.entity.SiteVisitStatus.SCHEDULED
                         AND lead.siteVisitAt IS NOT NULL THEN 0 ELSE 1 END
                  WHEN :task IS NOT NULL THEN 0
                  WHEN lead.followStatus = :newStatus THEN 0
                  WHEN lead.followStatus = :followingStatus THEN 1 ELSE 2 END,
              CASE WHEN :task = 'NEW' THEN lead.createdAt END ASC,
              CASE WHEN :task = 'FOLLOW_UP' THEN lead.updatedAt END ASC,
              CASE WHEN :task = 'VISIT' AND lead.siteVisitStatus = com.wedding.platform.operations.inquiry.persistence.entity.SiteVisitStatus.SCHEDULED
                   THEN lead.siteVisitAt END ASC,
              CASE WHEN :task = 'VISIT' THEN lead.createdAt END ASC,
              CASE WHEN :task IS NOT NULL THEN lead.id END ASC,
              lead.createdAt DESC,
              lead.id DESC
            """)
    Page<ConsultationLead> findLeads(
            @Param("followStatus") InquiryFollowStatus followStatus,
            @Param("keyword") String keyword,
            @Param("activityType") InquiryActivityType activityType,
            @Param("siteVisitStatus") SiteVisitStatus siteVisitStatus,
            @Param("eventDateFrom") LocalDate eventDateFrom,
            @Param("eventDateTo") LocalDate eventDateTo,
            @Param("newStatus") InquiryFollowStatus newStatus,
            @Param("followingStatus") InquiryFollowStatus followingStatus,
            @Param("task") String task,
            @Param("visitWindowEnd") LocalDateTime visitWindowEnd,
            @Param("assignedAdminId") Long assignedAdminId,
            @Param("overdue") boolean overdue,
            @Param("now") Instant now,
            Pageable pageable
    );

    long countByDeletedFalseAndFollowStatus(InquiryFollowStatus followStatus);

    List<ConsultationLead> findAllByDeletedFalseAndCreatedAtGreaterThanEqualAndCreatedAtLessThan(
            Instant startAt,
            Instant endAt
    );
}
