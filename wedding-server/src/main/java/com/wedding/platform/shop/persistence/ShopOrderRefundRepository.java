package com.wedding.platform.shop.persistence;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

/** 甄选订单退款记录数据访问接口。 */
public interface ShopOrderRefundRepository extends JpaRepository<ShopOrderRefund, Long> {

    /** 按订单查询全部退款记录（新到旧）。 */
    List<ShopOrderRefund> findAllByOrderIdOrderByCreatedAtDesc(Long orderId);

    /** 按订单批量查询退款记录（列表页一次取齐，避免逐单查询）。 */
    List<ShopOrderRefund> findAllByOrderIdInOrderByCreatedAtDesc(List<Long> orderIds);

    /** 按退款单号查询。 */
    Optional<ShopOrderRefund> findByRefundNo(String refundNo);

    /** 按退款单号加锁查询（回调/对账防并发重复处理）。 */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select r from ShopOrderRefund r where r.refundNo = :refundNo")
    Optional<ShopOrderRefund> lockByRefundNo(@Param("refundNo") String refundNo);

    /** 按幂等键查询（重复提交返回已有退款）。 */
    Optional<ShopOrderRefund> findByIdempotencyKey(String idempotencyKey);

    /** 按状态批量查询退款记录（定时对账退款中/异常记录）。 */
    List<ShopOrderRefund> findAllByStatusInOrderByCreatedAtAsc(Collection<ShopOrderRefund.Status> statuses);

    /** 判断退款单号是否已存在。 */
    boolean existsByRefundNo(String refundNo);
}
