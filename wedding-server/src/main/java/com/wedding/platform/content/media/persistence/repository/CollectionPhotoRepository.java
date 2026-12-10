package com.wedding.platform.content.media.persistence.repository;

import com.wedding.platform.content.media.persistence.entity.CollectionPhoto;
import com.wedding.platform.content.shared.ReviewStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

/** 作品集照片数据访问接口，负责作品集照片的持久化与查询。 */
public interface CollectionPhotoRepository extends JpaRepository<CollectionPhoto, Long> {

    /**
     * 按作品集ID和已删除False订单按排序订单AscIDAsc查询查询全部。
     *
     * @param collectionId 作品集ID
     * @return 作品集照片列表
     */
    List<CollectionPhoto> findAllByCollectionIdAndDeletedFalseOrderBySortOrderAscIdAsc(Long collectionId);

    /**
     * 按作品集ID和未删除和对比分组不为空判断是否存在作品集照片。
     *
     * @param collectionId 作品集ID
     * @return 是否成功
     */
    boolean existsByCollectionIdAndDeletedFalseAndCompareGroupIsNotNull(Long collectionId);

    /**
     * 按ID和作品集ID和未删除查询作品集照片。
     *
     * @param id ID
     * @param collectionId 作品集ID
     * @return 作品集照片（可能为空）
     */
    Optional<CollectionPhoto> findByIdAndCollectionIdAndDeletedFalse(Long id, Long collectionId);

    /**
     * 按作品集ID和未删除和审核状态订单按排序订单AscIDAsc查询查询全部。
     *
     * @param collectionId 作品集ID
     * @param reviewStatus 审核状态
     * @return 作品集照片列表
     */
    List<CollectionPhoto> findAllByCollectionIdAndDeletedFalseAndReviewStatusOrderBySortOrderAscIdAsc(
            Long collectionId,
            ReviewStatus reviewStatus
    );

    /**
     * 按作品集ID和未删除和审核状态订单按排序订单AscIDAsc查询查询First。
     *
     * @param collectionId 作品集ID
     * @param reviewStatus 审核状态
     * @return 作品集照片（可能为空）
     */
    Optional<CollectionPhoto> findFirstByCollectionIdAndDeletedFalseAndReviewStatusOrderBySortOrderAscIdAsc(
            Long collectionId,
            ReviewStatus reviewStatus
    );

    /**
     * 查询最大排序订单。
     *
     * @param collectionId 作品集ID
     * @return 数值结果
     */
    @Query("""
            SELECT COALESCE(MAX(photo.sortOrder), -1)
            FROM CollectionPhoto photo
            WHERE photo.collectionId = :collectionId
              AND photo.deleted = false
            """)
    int findMaxSortOrder(@Param("collectionId") Long collectionId);

    /**
     * 查询全部Hero照片。
     *
     * @return 作品集照片列表
     */
    @Query("""
            SELECT photo
            FROM CollectionPhoto photo
            JOIN WorkCollection collection ON photo.collectionId = collection.id
            WHERE photo.deleted = false
              AND photo.reviewStatus = 'APPROVED'
              AND collection.deleted = false
              AND collection.publishStatus = 'PUBLISHED'
              AND collection.reviewStatus = 'APPROVED'
            ORDER BY photo.id
            """)
    List<CollectionPhoto> findAllHeroPhotos();

    /**
     * 查询创作者上传在之间。
     *
     * @param createdAt 创建时间
     * @param endAt 结束时间
     * @param accountType 账号类型
     * @return 作品集照片列表
     */
    @Query("""
            SELECT photo
            FROM CollectionPhoto photo, SystemUser user
            WHERE photo.createdBy = user.id
              AND (:accountType IS NULL OR user.accountType = :accountType)
              AND photo.deleted = false
              AND photo.createdAt >= :createdAt
              AND photo.createdAt < :endAt
            ORDER BY photo.createdAt
            """)
    List<CollectionPhoto> findCreatorUploadsBetween(
            @Param("createdAt") Instant createdAt,
            @Param("endAt") Instant endAt,
            @Param("accountType") String accountType
    );
}
