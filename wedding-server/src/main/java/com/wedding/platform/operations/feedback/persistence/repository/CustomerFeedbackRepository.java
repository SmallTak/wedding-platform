package com.wedding.platform.operations.feedback.persistence.repository;

import com.wedding.platform.content.shared.ContentVisibility;
import com.wedding.platform.content.shared.PublishStatus;
import com.wedding.platform.operations.feedback.persistence.entity.CustomerFeedback;
import com.wedding.platform.operations.feedback.persistence.entity.FeedbackPublishStatus;
import com.wedding.platform.operations.feedback.persistence.entity.FeedbackReviewStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

/** 客户反馈数据访问接口，负责客户反馈的持久化与查询。 */
public interface CustomerFeedbackRepository extends JpaRepository<CustomerFeedback, Long> {

    /**
     * 按ID和未删除查询客户反馈。
     *
     * @param id ID
     * @return 客户反馈（可能为空）
     */
    Optional<CustomerFeedback> findByIdAndDeletedFalse(Long id);

    /**
     * 查询全部反馈。
     *
     * @param reviewStatus 审核状态
     * @param publishStatus 发布状态
     * @param collectionId 作品集ID
     * @param keyword 搜索关键词
     * @param createdFrom 已创建来源
     * @param createdTo 已创建目标
     * @param pendingStatus 待处理状态
     * @param rejectedStatus 已驳回状态
     * @param pageable 分页参数
     * @return 客户反馈分页结果
     */
    @Query("""
            SELECT feedback
            FROM CustomerFeedback feedback
            WHERE feedback.deleted = false
              AND (:reviewStatus IS NULL OR feedback.reviewStatus = :reviewStatus)
              AND (:publishStatus IS NULL OR feedback.publishStatus = :publishStatus)
              AND (:collectionId IS NULL OR feedback.collectionId = :collectionId)
              AND (:keyword IS NULL
                   OR LOWER(feedback.customerDisplayName) LIKE LOWER(CONCAT('%', :keyword, '%'))
                   OR LOWER(feedback.content) LIKE LOWER(CONCAT('%', :keyword, '%')))
              AND (:createdFrom IS NULL OR feedback.createdAt >= :createdFrom)
              AND (:createdTo IS NULL OR feedback.createdAt < :createdTo)
            ORDER BY
              CASE WHEN feedback.reviewStatus = :pendingStatus THEN 0
                   WHEN feedback.reviewStatus = :rejectedStatus THEN 1
                   ELSE 2 END,
              feedback.createdAt DESC,
              feedback.id DESC
            """)
    Page<CustomerFeedback> findAllFeedback(
            @Param("reviewStatus") FeedbackReviewStatus reviewStatus,
            @Param("publishStatus") FeedbackPublishStatus publishStatus,
            @Param("collectionId") Long collectionId,
            @Param("keyword") String keyword,
            @Param("createdFrom") Instant createdFrom,
            @Param("createdTo") Instant createdTo,
            @Param("pendingStatus") FeedbackReviewStatus pendingStatus,
            @Param("rejectedStatus") FeedbackReviewStatus rejectedStatus,
            Pageable pageable
    );

    /**
     * 查询创作者反馈。
     *
     * @param userId 用户ID
     * @param reviewStatus 审核状态
     * @param publishStatus 发布状态
     * @param collectionId 作品集ID
     * @param pendingStatus 待处理状态
     * @param rejectedStatus 已驳回状态
     * @param pageable 分页参数
     * @return 客户反馈分页结果
     */
    @Query("""
            SELECT feedback
            FROM CustomerFeedback feedback
            WHERE feedback.deleted = false
              AND (feedback.creatorUserId = :userId OR feedback.submittedBy = :userId)
              AND (:reviewStatus IS NULL OR feedback.reviewStatus = :reviewStatus)
              AND (:publishStatus IS NULL OR feedback.publishStatus = :publishStatus)
              AND (:collectionId IS NULL OR feedback.collectionId = :collectionId)
            ORDER BY
              CASE WHEN feedback.reviewStatus = :pendingStatus THEN 0
                   WHEN feedback.reviewStatus = :rejectedStatus THEN 1
                   ELSE 2 END,
              feedback.createdAt DESC,
              feedback.id DESC
            """)
    Page<CustomerFeedback> findCreatorFeedback(
            @Param("userId") Long userId,
            @Param("reviewStatus") FeedbackReviewStatus reviewStatus,
            @Param("publishStatus") FeedbackPublishStatus publishStatus,
            @Param("collectionId") Long collectionId,
            @Param("pendingStatus") FeedbackReviewStatus pendingStatus,
            @Param("rejectedStatus") FeedbackReviewStatus rejectedStatus,
            Pageable pageable
    );

    /**
     * 查询客户反馈。
     *
     * @param customerUserId 客户用户ID
     * @param reviewStatus 审核状态
     * @param publishStatus 发布状态
     * @param pageable 分页参数
     * @return 客户反馈分页结果
     */
    @Query("""
            SELECT feedback
            FROM CustomerFeedback feedback
            WHERE feedback.deleted = false
              AND feedback.customerUserId = :customerUserId
              AND (:reviewStatus IS NULL OR feedback.reviewStatus = :reviewStatus)
              AND (:publishStatus IS NULL OR feedback.publishStatus = :publishStatus)
            ORDER BY feedback.createdAt DESC, feedback.id DESC
            """)
    Page<CustomerFeedback> findCustomerFeedback(
            @Param("customerUserId") Long customerUserId,
            @Param("reviewStatus") FeedbackReviewStatus reviewStatus,
            @Param("publishStatus") FeedbackPublishStatus publishStatus,
            Pageable pageable
    );

    /**
     * 查询公开反馈。
     *
     * @param reviewStatus 审核状态
     * @param feedbackPublishStatus 反馈发布状态
     * @param collectionPublishStatus 作品集发布状态
     * @param visibility 可见性
     * @param pageable 分页参数
     * @return 客户反馈分页结果
     */
    @Query("""
            SELECT feedback
            FROM CustomerFeedback feedback, WorkCollection collection
            WHERE feedback.deleted = false
              AND feedback.collectionId = collection.id
              AND feedback.reviewStatus = :reviewStatus
              AND feedback.publishStatus = :feedbackPublishStatus
              AND collection.deleted = false
              AND collection.publishStatus = :collectionPublishStatus
              AND collection.visibility = :visibility
            ORDER BY feedback.publishedAt DESC, feedback.id DESC
            """)
    Page<CustomerFeedback> findPublicFeedback(
            @Param("reviewStatus") FeedbackReviewStatus reviewStatus,
            @Param("feedbackPublishStatus") FeedbackPublishStatus feedbackPublishStatus,
            @Param("collectionPublishStatus") PublishStatus collectionPublishStatus,
            @Param("visibility") ContentVisibility visibility,
            Pageable pageable
    );

    /**
     * 按作品集查询查询公开反馈。
     *
     * @param collectionId 作品集ID
     * @param reviewStatus 审核状态
     * @param feedbackPublishStatus 反馈发布状态
     * @param collectionPublishStatus 作品集发布状态
     * @param visibility 可见性
     * @return 客户反馈列表
     */
    @Query("""
            SELECT feedback
            FROM CustomerFeedback feedback, WorkCollection collection
            WHERE feedback.deleted = false
              AND feedback.collectionId = collection.id
              AND feedback.collectionId = :collectionId
              AND feedback.reviewStatus = :reviewStatus
              AND feedback.publishStatus = :feedbackPublishStatus
              AND collection.deleted = false
              AND collection.publishStatus = :collectionPublishStatus
              AND collection.visibility = :visibility
            ORDER BY feedback.publishedAt DESC, feedback.id DESC
            """)
    List<CustomerFeedback> findPublicFeedbackByCollection(
            @Param("collectionId") Long collectionId,
            @Param("reviewStatus") FeedbackReviewStatus reviewStatus,
            @Param("feedbackPublishStatus") FeedbackPublishStatus feedbackPublishStatus,
            @Param("collectionPublishStatus") PublishStatus collectionPublishStatus,
            @Param("visibility") ContentVisibility visibility
    );
    /**
     * 按未删除统计数量客户反馈。
     *
     * @return 数量
     */
    long countByDeletedFalse();
}
