package com.wedding.platform.shop.persistence;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface ShopProductRepository extends JpaRepository<ShopProduct, Long> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select p from ShopProduct p where p.id = :id")
    Optional<ShopProduct> lock(@Param("id") Long id);

    List<ShopProduct> findAllByDeletedFalseOrderBySortOrderAscIdAsc();

    List<ShopProduct> findAllByStatusAndDeletedFalseOrderBySortOrderAscIdAsc(String status);

    List<ShopProduct> findAllByStatusAndCategoryIdAndDeletedFalseOrderBySortOrderAscIdAsc(String status, Long categoryId);

    List<ShopProduct> findAllByCategoryIdAndDeletedFalse(Long categoryId);

    long countByCategoryIdAndDeletedFalse(Long categoryId);
}
