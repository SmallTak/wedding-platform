package com.wedding.platform.customer.favorite;

import com.wedding.platform.content.collection.persistence.entity.WorkCollection;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import java.util.List;
import java.util.Optional;

/** 客户收藏数据访问接口，负责客户收藏的持久化与查询。 */
public interface CustomerFavoriteRepository extends JpaRepository<CustomerFavorite, Long> {
    /**
     * 按用户ID和作品集ID查询客户收藏。
     *
     * @param userId 用户ID
     * @param collectionId 作品集ID
     * @return 客户收藏（可能为空）
     */
    Optional<CustomerFavorite> findByUserIdAndCollectionId(Long userId, Long collectionId);
    /**
     * 按用户ID和未删除查询客户收藏。
     *
     * @param userId 用户ID
     * @param pageable 分页参数
     * @return 客户收藏分页结果
     */
    Page<CustomerFavorite> findByUserIdAndDeletedFalse(Long userId, Pageable pageable);
    /**
     * 按用户ID和未删除统计数量客户收藏。
     *
     * @param userId 用户ID
     * @return 数量
     */
    long countByUserIdAndDeletedFalse(Long userId);
    /**
     * 按作品集ID和未删除统计数量客户收藏。
     *
     * @param collectionId 作品集ID
     * @return 数量
     */
    long countByCollectionIdAndDeletedFalse(Long collectionId);

    /**
     * 按未删除统计数量客户收藏。
     *
     * @return 数量
     */
    long countByDeletedFalse();

    /**
     * 按收藏查询top。
     *
     * @param pageable 分页参数
     * @return 列表
     */
    @Query("""
            SELECT favorite.collectionId AS collectionId, COUNT(favorite.id) AS favoriteCount
            FROM CustomerFavorite favorite
            WHERE favorite.deleted = false
            GROUP BY favorite.collectionId
            ORDER BY COUNT(favorite.id) DESC, favorite.collectionId
            """)
    java.util.List<FavoriteCount> topByFavorites(org.springframework.data.domain.Pageable pageable);

    /** 收藏数量接口。 */
    interface FavoriteCount {
        /**
         * 获取作品集ID。
         *
         * @return 数值结果
         */
        Long getCollectionId();

        /**
         * 获取收藏数量。
         *
         * @return 数量
         */
        Long getFavoriteCount();
    }
    /**
     * 查询有效ID列表。
     *
     * @param userId 用户ID
     * @return 长整型数值列表
     */
    @Query("select f.collectionId from CustomerFavorite f where f.userId = :userId and f.deleted = false order by f.updatedAt desc, f.id desc")
    List<Long> activeIds(@Param("userId") Long userId);
    /**
     * 按用户ID和分类查询客户收藏。
     *
     * @param userId 用户ID
     * @param categoryId 分类ID
     * @param pageable 分页参数
     * @return 客户收藏分页结果
     */
    @Query("""
            select f from CustomerFavorite f, WorkCollection c
            where f.collectionId = c.id and f.userId = :userId and f.deleted = false
              and c.deleted = false and c.categoryId = :categoryId
            order by f.updatedAt desc, f.id desc
            """)
    Page<CustomerFavorite> findByUserIdAndCategory(@Param("userId") Long userId,
                                                   @Param("categoryId") Long categoryId,
                                                   Pageable pageable);
}
