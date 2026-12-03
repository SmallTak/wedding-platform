package com.wedding.platform.shop.persistence;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface PointLedgerRepository extends JpaRepository<PointLedger, Long> {
    List<PointLedger> findAllByUserIdOrderByCreatedAtDescIdDesc(Long userId);

    List<PointLedger> findAllByOrderByCreatedAtDescIdDesc();

    boolean existsByUserIdAndReason(Long userId, String reason);

    @org.springframework.data.jpa.repository.Query(
            "SELECT COALESCE(SUM(ledger.delta), 0) FROM PointLedger ledger WHERE ledger.delta > 0")
    Long sumIssuedPoints();
}
