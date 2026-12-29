package com.wedding.platform.content.collection.persistence.repository;

import com.wedding.platform.content.collection.persistence.entity.WorkCollection;
import com.wedding.platform.content.shared.ContentVisibility;
import com.wedding.platform.content.shared.PublishStatus;
import com.wedding.platform.content.shared.ReviewStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

/** 作品集数据访问接口，负责作品集的持久化与查询。 */
public interface WorkCollectionRepository extends JpaRepository<WorkCollection, Long> {

    /** 封面修改和整单批准先锁作品，再校验版本及处理审核项。 */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select w from WorkCollection w where w.id = :id and w.deleted = false")
    Optional<WorkCollection> lockById(@Param("id") Long id);

    /**
     * 按ID和未删除查询作品集。
     *
     * @param id ID
     * @return 作品集（可能为空）
     */
    Optional<WorkCollection> findByIdAndDeletedFalse(Long id);

    /**
     * 按分类ID和未删除判断是否存在作品集。
     *
     * @param categoryId 分类ID
     * @return 是否成功
     */
    boolean existsByCategoryIdAndDeletedFalse(Long categoryId);

    /**
     * 查询全部作品集。
     *
     * @param categoryId 分类ID
     * @param keyword 搜索关键词
     * @param pageable 分页参数
     * @return 作品集分页结果
     */
    @Query("""
            SELECT work
            FROM WorkCollection work
            WHERE work.deleted = false
              AND (:categoryId IS NULL OR work.categoryId = :categoryId OR EXISTS (
                  SELECT category.id FROM ContentCategory category
                  WHERE category.id = work.categoryId AND category.parentId = :categoryId AND category.deleted = false
              ))
              AND (
                :keyword IS NULL
                OR LOWER(work.title) LIKE LOWER(CONCAT('%', :keyword, '%'))
                OR LOWER(work.description) LIKE LOWER(CONCAT('%', :keyword, '%'))
                OR LOWER(work.locationText) LIKE LOWER(CONCAT('%', :keyword, '%'))
                OR EXISTS (
                    SELECT matchedCategory.id FROM ContentCategory matchedCategory
                    WHERE matchedCategory.id = work.categoryId
                      AND matchedCategory.deleted = false
                      AND LOWER(matchedCategory.name) LIKE LOWER(CONCAT('%', :keyword, '%'))
                )
              )
            ORDER BY work.createdAt DESC
            """)
    Page<WorkCollection> findAllCollections(
            @Param("categoryId") Long categoryId,
            @Param("keyword") String keyword,
            Pageable pageable
    );

    /**
     * 查询可访问作品集。
     *
     * @param userId 用户ID
     * @param categoryId 分类ID
     * @param keyword 搜索关键词
     * @param pageable 分页参数
     * @return 作品集分页结果
     */
    @Query("""
            SELECT work
            FROM WorkCollection work
            WHERE work.deleted = false
              AND (
                work.createdBy = :userId
                OR EXISTS (
                    SELECT creator.id.collectionId
                    FROM CollectionCreator creator
                    WHERE creator.id.collectionId = work.id
                      AND creator.id.creatorUserId = :userId
                )
              )
              AND (:categoryId IS NULL OR work.categoryId = :categoryId OR EXISTS (
                  SELECT category.id FROM ContentCategory category
                  WHERE category.id = work.categoryId AND category.parentId = :categoryId AND category.deleted = false
              ))
              AND (
                :keyword IS NULL
                OR LOWER(work.title) LIKE LOWER(CONCAT('%', :keyword, '%'))
                OR LOWER(work.description) LIKE LOWER(CONCAT('%', :keyword, '%'))
                OR LOWER(work.locationText) LIKE LOWER(CONCAT('%', :keyword, '%'))
                OR EXISTS (
                    SELECT matchedCategory.id FROM ContentCategory matchedCategory
                    WHERE matchedCategory.id = work.categoryId
                      AND matchedCategory.deleted = false
                      AND LOWER(matchedCategory.name) LIKE LOWER(CONCAT('%', :keyword, '%'))
                )
              )
            ORDER BY work.createdAt DESC
            """)
    Page<WorkCollection> findAccessibleCollections(
            @Param("userId") Long userId,
            @Param("categoryId") Long categoryId,
            @Param("keyword") String keyword,
            Pageable pageable
    );

    /**
     * 查询工作流作品集。
     *
     * @param reviewStatus 审核状态
     * @param publishStatus 发布状态
     * @param keyword 搜索关键词
     * @param pendingStatus 待处理状态
     * @param rejectedStatus 已驳回状态
     * @param readyStatus 就绪状态
     * @param pageable 分页参数
     * @return 作品集分页结果
     */
    @Query("""
            SELECT work
            FROM WorkCollection work
            WHERE work.deleted = false
              AND (:reviewStatus IS NULL OR work.reviewStatus = :reviewStatus)
              AND (:publishStatus IS NULL OR work.publishStatus = :publishStatus)
              AND (
                :keyword IS NULL
                OR LOWER(work.title) LIKE LOWER(CONCAT('%', :keyword, '%'))
                OR LOWER(work.description) LIKE LOWER(CONCAT('%', :keyword, '%'))
                OR LOWER(work.locationText) LIKE LOWER(CONCAT('%', :keyword, '%'))
                OR EXISTS (
                    SELECT matchedCategory.id FROM ContentCategory matchedCategory
                    WHERE matchedCategory.id = work.categoryId
                      AND matchedCategory.deleted = false
                      AND LOWER(matchedCategory.name) LIKE LOWER(CONCAT('%', :keyword, '%'))
                )
              )
            ORDER BY
              CASE WHEN work.reviewStatus = :pendingStatus THEN 0
                   WHEN work.reviewStatus = :rejectedStatus THEN 1
                   WHEN work.publishStatus = :readyStatus THEN 2
                   ELSE 3 END,
              work.submittedAt DESC,
              work.updatedAt DESC
            """)
    Page<WorkCollection> findWorkflowCollections(
            @Param("reviewStatus") ReviewStatus reviewStatus,
            @Param("publishStatus") PublishStatus publishStatus,
            @Param("keyword") String keyword,
            @Param("pendingStatus") ReviewStatus pendingStatus,
            @Param("rejectedStatus") ReviewStatus rejectedStatus,
            @Param("readyStatus") PublishStatus readyStatus,
            Pageable pageable
    );

    /**
     * 查询公开作品集。
     *
     * @param publishStatus 发布状态
     * @param visibility 可见性
     * @param categoryId 分类ID
     * @param keyword 搜索关键词
     * @param pageable 分页参数
     * @return 作品集分页结果
     */
    @Query("""
            SELECT work
            FROM WorkCollection work
            WHERE work.deleted = false
              AND work.publishStatus = :publishStatus
              AND work.visibility = :visibility
              AND (:categoryId IS NULL OR work.categoryId = :categoryId OR EXISTS (
                  SELECT category.id FROM ContentCategory category
                  WHERE category.id = work.categoryId AND category.parentId = :categoryId AND category.deleted = false
              ))
              AND (
                :keyword IS NULL
                OR LOWER(work.title) LIKE LOWER(CONCAT('%', :keyword, '%'))
                OR LOWER(work.description) LIKE LOWER(CONCAT('%', :keyword, '%'))
                OR LOWER(work.locationText) LIKE LOWER(CONCAT('%', :keyword, '%'))
                OR EXISTS (
                    SELECT matchedCategory.id FROM ContentCategory matchedCategory
                    WHERE matchedCategory.id = work.categoryId
                      AND matchedCategory.deleted = false
                      AND LOWER(matchedCategory.name) LIKE LOWER(CONCAT('%', :keyword, '%'))
                )
              )
            ORDER BY work.pinned DESC, work.sortOrder ASC, work.publishedAt DESC, work.id DESC
            """)
    Page<WorkCollection> findPublicCollections(
            @Param("publishStatus") PublishStatus publishStatus,
            @Param("visibility") ContentVisibility visibility,
            @Param("categoryId") Long categoryId,
            @Param("keyword") String keyword,
            Pageable pageable
    );

    /**
     * 按ID和未删除和发布状态和可见性查询作品集。
     *
     * @param id ID
     * @param publishStatus 发布状态
     * @param visibility 可见性
     * @return 作品集（可能为空）
     */
    Optional<WorkCollection> findByIdAndDeletedFalseAndPublishStatusAndVisibility(
            Long id,
            PublishStatus publishStatus,
            ContentVisibility visibility
    );

    /**
     * 按ID和未删除和发布状态查询作品集。
     *
     * @param id ID
     * @param publishStatus 发布状态
     * @return 作品集（可能为空）
     */
    Optional<WorkCollection> findByIdAndDeletedFalseAndPublishStatus(
            Long id,
            PublishStatus publishStatus
    );

    /**
     * 查询最新公开作品集。
     *
     * @param publishStatus 发布状态
     * @param visibility 可见性
     * @param pageable 分页参数
     * @return 作品集列表
     */
    @Query("""
            SELECT work
            FROM WorkCollection work
            WHERE work.deleted = false
              AND work.publishStatus = :publishStatus
              AND work.visibility = :visibility
            ORDER BY work.publishedAt DESC, work.id DESC
            """)
    List<WorkCollection> findLatestPublicCollections(
            @Param("publishStatus") PublishStatus publishStatus,
            @Param("visibility") ContentVisibility visibility,
            Pageable pageable
    );

    /**
     * 查询首页轮播图候选。
     *
     * @param reviewStatus 审核状态
     * @param publishStatus 发布状态
     * @param visibility 可见性
     * @param pageable 分页参数
     * @return 作品集列表
     */
    @Query("""
            SELECT work
            FROM WorkCollection work
            WHERE work.deleted = false
              AND work.reviewStatus = :reviewStatus
              AND work.publishStatus = :publishStatus
              AND work.visibility = :visibility
              AND work.coverPhotoId IS NOT NULL
            ORDER BY work.publishedAt DESC, work.id DESC
            """)
    List<WorkCollection> findHomepageCarouselCandidates(
            @Param("reviewStatus") ReviewStatus reviewStatus,
            @Param("publishStatus") PublishStatus publishStatus,
            @Param("visibility") ContentVisibility visibility,
            Pageable pageable
    );

    /**
     * 按未删除和审核状态在范围内查询Top5作品集，并按Submitted时间降序、已更新时间降序排序。
     *
     * @param reviewStatuses 审核Statuses
     * @return 作品集列表
     */
    List<WorkCollection> findTop5ByDeletedFalseAndReviewStatusInOrderBySubmittedAtDescUpdatedAtDesc(
            List<ReviewStatus> reviewStatuses
    );

    /**
     * 按未删除统计数量作品集。
     *
     * @return 数量
     */
    long countByDeletedFalse();

    /**
     * 按未删除和发布状态和可见性统计数量作品集。
     *
     * @param publishStatus 发布状态
     * @param visibility 可见性
     * @return 数量
     */
    long countByDeletedFalseAndPublishStatusAndVisibility(PublishStatus publishStatus, ContentVisibility visibility);

    /**
     * 按分类统计数量作品集。
     *
     * @param publishStatus 发布状态
     * @param visibility 可见性
     * @return 分类作品集数量列表
     */
    @Query("""
            SELECT collection.categoryId AS categoryId,
                   COUNT(collection.id) AS total,
                   SUM(CASE WHEN collection.publishStatus = :publishStatus
                             AND collection.visibility = :visibility THEN 1 ELSE 0 END) AS publicCount
            FROM WorkCollection collection
            WHERE collection.deleted = false
            GROUP BY collection.categoryId
            """)
    List<CategoryCollectionCount> countByCategory(
            @Param("publishStatus") PublishStatus publishStatus,
            @Param("visibility") ContentVisibility visibility
    );

    /** 分类作品集数量接口。 */
    interface CategoryCollectionCount {
        /**
         * 获取分类ID。
         *
         * @return 数值结果
         */
        Long getCategoryId();

        /**
         * 获取合计。
         *
         * @return 数值结果
         */
        Long getTotal();

        /**
         * 获取公开数量。
         *
         * @return 数量
         */
        Long getPublicCount();
    }

    /**
     * 按未删除和审核状态统计数量作品集。
     *
     * @param reviewStatus 审核状态
     * @return 数量
     */
    long countByDeletedFalseAndReviewStatus(ReviewStatus reviewStatus);

    /**
     * 按未删除和发布状态统计数量作品集。
     *
     * @param publishStatus 发布状态
     * @return 数量
     */
    long countByDeletedFalseAndPublishStatus(PublishStatus publishStatus);
}
