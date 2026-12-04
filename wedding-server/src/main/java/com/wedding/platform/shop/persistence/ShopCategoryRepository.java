package com.wedding.platform.shop.persistence;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface ShopCategoryRepository extends JpaRepository<ShopCategory, Long> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select c from ShopCategory c where c.id = :id")
    Optional<ShopCategory> lock(@Param("id") Long id);

    List<ShopCategory> findAllByDeletedFalseOrderBySortOrderAscIdAsc();

    List<ShopCategory> findAllByStatusAndDeletedFalseOrderBySortOrderAscIdAsc(String status);

    Optional<ShopCategory> findFirstByDeletedFalseOrderBySortOrderAscIdAsc();
}
