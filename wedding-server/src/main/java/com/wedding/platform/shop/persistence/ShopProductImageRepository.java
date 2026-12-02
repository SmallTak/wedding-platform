package com.wedding.platform.shop.persistence;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;

public interface ShopProductImageRepository extends JpaRepository<ShopProductImage, Long> {

    List<ShopProductImage> findAllByProductIdOrderBySortOrderAscIdAsc(Long productId);

    List<ShopProductImage> findAllByProductIdInOrderBySortOrderAscIdAsc(Collection<Long> productIds);

    @Modifying
    @Query("delete from ShopProductImage image where image.productId = :productId")
    void deleteByProductId(@Param("productId") Long productId);
}
