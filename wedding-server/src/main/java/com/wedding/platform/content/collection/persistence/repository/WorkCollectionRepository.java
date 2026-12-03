package com.wedding.platform.content.collection.persistence.repository;

import com.wedding.platform.content.collection.persistence.entity.WorkCollection;
import com.wedding.platform.content.shared.ContentVisibility;
import com.wedding.platform.content.shared.PublishStatus;
import com.wedding.platform.content.shared.ReviewStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface WorkCollectionRepository extends JpaRepository<WorkCollection, Long> {

    Optional<WorkCollection> findByIdAndDeletedFalse(Long id);

    boolean existsByCategoryIdAndDeletedFalse(Long categoryId);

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

    Optional<WorkCollection> findByIdAndDeletedFalseAndPublishStatusAndVisibility(
            Long id,
            PublishStatus publishStatus,
            ContentVisibility visibility
    );

    Optional<WorkCollection> findByIdAndDeletedFalseAndPublishStatus(
            Long id,
            PublishStatus publishStatus
    );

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

    List<WorkCollection> findTop5ByDeletedFalseAndReviewStatusInOrderBySubmittedAtDescUpdatedAtDesc(
            List<ReviewStatus> reviewStatuses
    );

    long countByDeletedFalse();

    long countByDeletedFalseAndPublishStatusAndVisibility(PublishStatus publishStatus, ContentVisibility visibility);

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

    interface CategoryCollectionCount {
        Long getCategoryId();

        Long getTotal();

        Long getPublicCount();
    }

    long countByDeletedFalseAndReviewStatus(ReviewStatus reviewStatus);

    long countByDeletedFalseAndPublishStatus(PublishStatus publishStatus);
}
