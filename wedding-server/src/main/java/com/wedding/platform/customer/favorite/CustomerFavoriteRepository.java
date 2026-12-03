package com.wedding.platform.customer.favorite;

import com.wedding.platform.content.collection.persistence.entity.WorkCollection;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import java.util.List;
import java.util.Optional;

public interface CustomerFavoriteRepository extends JpaRepository<CustomerFavorite, Long> {
    Optional<CustomerFavorite> findByUserIdAndCollectionId(Long userId, Long collectionId);
    Page<CustomerFavorite> findByUserIdAndDeletedFalse(Long userId, Pageable pageable);
    long countByUserIdAndDeletedFalse(Long userId);
    long countByCollectionIdAndDeletedFalse(Long collectionId);

    long countByDeletedFalse();

    @Query("""
            SELECT favorite.collectionId AS collectionId, COUNT(favorite.id) AS favoriteCount
            FROM CustomerFavorite favorite
            WHERE favorite.deleted = false
            GROUP BY favorite.collectionId
            ORDER BY COUNT(favorite.id) DESC, favorite.collectionId
            """)
    java.util.List<FavoriteCount> topByFavorites(org.springframework.data.domain.Pageable pageable);

    interface FavoriteCount {
        Long getCollectionId();

        Long getFavoriteCount();
    }
    @Query("select f.collectionId from CustomerFavorite f where f.userId = :userId and f.deleted = false order by f.updatedAt desc, f.id desc")
    List<Long> activeIds(@Param("userId") Long userId);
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
