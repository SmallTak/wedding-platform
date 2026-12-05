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

/** Consultation线索数据访问接口，负责Consultation线索的持久化与查询。 */
public interface ConsultationLeadRepository extends JpaRepository<ConsultationLead, Long> {

    /**
     * 按ID和未删除查询Consultation线索。
     *
     * @param id ID
     * @return Consultation线索（可能为空）
     */
    Optional<ConsultationLead> findByIdAndDeletedFalse(Long id);

    /**
     * 按客户ID和客户端请求ID查询Consultation线索。
     *
     * @param customerId 客户ID
     * @param clientRequestId 客户端请求ID
     * @return Consultation线索（可能为空）
     */
    Optional<ConsultationLead> findByCustomerIdAndClientRequestId(Long customerId, String clientRequestId);
    /**
     * 按ID和客户ID和未删除查询Consultation线索。
     *
     * @param id ID
     * @param customerId 客户ID
     * @return Consultation线索（可能为空）
     */
    Optional<ConsultationLead> findByIdAndCustomerIdAndDeletedFalse(Long id, Long customerId);
    /**
     * 按客户ID和未删除查询查询全部。
     *
     * @param customerId 客户ID
     * @param pageable 分页参数
     * @return Consultation线索分页结果
     */
    Page<ConsultationLead> findAllByCustomerIdAndDeletedFalse(Long customerId, Pageable pageable);

    /**
     * 加锁Consultation线索。
     *
     * @param PESSIMISTIC_WRITE PESSIMISTIC写入
     * @return 结果
     */
    @org.springframework.data.jpa.repository.Lock(jakarta.persistence.LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT lead FROM ConsultationLead lead WHERE lead.id = :id AND lead.deleted = false")
    Optional<ConsultationLead> lockById(@Param("id") Long id);

    /**
     * 按参考编码判断是否存在Consultation线索。
     *
     * @param referenceCode 参考编码
     * @return 是否成功
     */
    boolean existsByReferenceCode(String referenceCode);

    /**
     * 查询线索。
     *
     * @param followStatus 关注状态
     * @param keyword 搜索关键词
     * @param activityType activity类型
     * @param siteVisitStatus 站点访问状态
     * @param eventDateFrom 事件日期来源
     * @param eventDateTo 事件日期目标
     * @param newStatus new状态
     * @param followingStatus following状态
     * @param task 任务
     * @param visitWindowEnd 访问Window结束
     * @param assignedAdminId 已分配管理端ID
     * @param overdue 布尔值
     * @param now 时间点
     * @param pageable 分页参数
     * @return Consultation线索分页结果
     */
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

    /**
     * 按未删除和关注状态统计数量Consultation线索。
     *
     * @param followStatus 关注状态
     * @return 数量
     */
    long countByDeletedFalseAndFollowStatus(InquiryFollowStatus followStatus);

    /**
     * 按未删除和已创建时间大于等于和已创建时间小于查询查询全部。
     *
     * @param startAt 开始时间
     * @param endAt 结束时间
     * @return Consultation线索列表
     */
    List<ConsultationLead> findAllByDeletedFalseAndCreatedAtGreaterThanEqualAndCreatedAtLessThan(
            Instant startAt,
            Instant endAt
    );
}
