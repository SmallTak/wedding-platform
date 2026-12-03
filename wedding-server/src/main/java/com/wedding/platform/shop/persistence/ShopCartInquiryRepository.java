package com.wedding.platform.shop.persistence;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface ShopCartInquiryRepository extends JpaRepository<ShopCartInquiry, Long> {

    boolean existsByOrderNo(String orderNo);

    List<ShopCartInquiry> findAllByDeletedFalseOrderByCreatedAtDesc();

    List<ShopCartInquiry> findAllByUserIdAndDeletedFalseOrderByCreatedAtDesc(Long userId);
}
