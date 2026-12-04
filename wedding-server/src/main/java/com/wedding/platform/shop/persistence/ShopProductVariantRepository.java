package com.wedding.platform.shop.persistence;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface ShopProductVariantRepository extends JpaRepository<ShopProductVariant, Long> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select v from ShopProductVariant v where v.id = :id")
    Optional<ShopProductVariant> lock(@Param("id") Long id);

    List<ShopProductVariant> findAllByProductIdAndDeletedFalseOrderBySortOrderAscIdAsc(Long productId);

    List<ShopProductVariant> findAllByProductIdInAndDeletedFalseOrderBySortOrderAscIdAsc(Collection<Long> productIds);

    @Modifying
    @Query("delete from ShopProductVariant v where v.productId = :productId")
    void deleteByProductId(@Param("productId") Long productId);
}
