package com.wedding.platform.shop.persistence;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface ShopRedemptionRepository extends JpaRepository<ShopRedemption, Long> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select r from ShopRedemption r where r.id = :id and r.deleted = false")
    Optional<ShopRedemption> lock(@Param("id") Long id);

    boolean existsByPickupCode(String pickupCode);

    boolean existsByOrderNo(String orderNo);

    List<ShopRedemption> findAllByDeletedFalseOrderByCreatedAtDesc();

    List<ShopRedemption> findAllByUserIdAndDeletedFalseOrderByCreatedAtDesc(Long userId);
}
