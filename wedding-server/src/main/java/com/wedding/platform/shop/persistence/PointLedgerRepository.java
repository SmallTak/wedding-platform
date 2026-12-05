package com.wedding.platform.shop.persistence;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

/** 积分流水数据访问接口，负责积分流水的持久化与查询。 */
public interface PointLedgerRepository extends JpaRepository<PointLedger, Long> {
    /**
     * 按用户ID订单按已创建时间DescIDDesc查询查询全部。
     *
     * @param userId 用户ID
     * @return 积分流水列表
     */
    List<PointLedger> findAllByUserIdOrderByCreatedAtDescIdDesc(Long userId);

    /**
     * 按订单按已创建时间DescIDDesc查询查询全部。
     *
     * @return 积分流水列表
     */
    List<PointLedger> findAllByOrderByCreatedAtDescIdDesc();

    /**
     * 按用户ID和原因判断是否存在积分流水。
     *
     * @param userId 用户ID
     * @param reason 原因说明
     * @return 是否成功
     */
    boolean existsByUserIdAndReason(Long userId, String reason);

    /**
     * 查询积分流水。
     *
     * @return 结果
     */
    @org.springframework.data.jpa.repository.Query(
            "SELECT COALESCE(SUM(ledger.delta), 0) FROM PointLedger ledger WHERE ledger.delta > 0")
    Long sumIssuedPoints();
}
