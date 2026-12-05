package com.wedding.platform.booking.persistence;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;
import java.util.*;
/** 预约订单数据访问接口，负责预约订单的持久化与查询。 */
public interface ReservationOrderRepository extends JpaRepository<ReservationOrder, Long>, JpaSpecificationExecutor<ReservationOrder> {
    /**
     * 按订单编号加锁查询预约订单。
     *
     * @param no 编号
     * @return 预约订单（可能为空）
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select o from ReservationOrder o where o.orderNo = :no and o.deleted = false")
    Optional<ReservationOrder> lockByOrderNo(@Param("no") String no);
    /**
     * 按客户ID和请求ID查询预约订单。
     *
     * @param customerId 客户ID
     * @param requestId 请求ID
     * @return 预约订单（可能为空）
     */
    Optional<ReservationOrder> findByCustomerIdAndRequestId(Long customerId, String requestId);
    /**
     * 按订单编号和未删除查询预约订单。
     *
     * @param orderNo 订单编号
     * @return 预约订单（可能为空）
     */
    Optional<ReservationOrder> findByOrderNoAndDeletedFalse(String orderNo);
    /**
     * 按订单编号查询咨询ID。
     *
     * @param orderNo 订单编号
     * @return 长整型数值（可能为空）
     */
    @Query("select o.inquiryId from ReservationOrder o where o.orderNo = :no and o.deleted = false")
    Optional<Long> inquiryIdByOrderNo(@Param("no") String orderNo);
    /**
     * 按咨询ID和未删除查询预约订单，并按已创建时间升序、ID升序排序。
     *
     * @param inquiryId 咨询ID
     * @return 预约订单列表
     */
    List<ReservationOrder> findByInquiryIdAndDeletedFalseOrderByCreatedAtAscIdAsc(Long inquiryId);
    /**
     * 查询对账候选。
     *
     * @param page 分页参数
     * @return 字符串列表
     */
    @Query("select o.orderNo from ReservationOrder o where o.deleted = false and o.status in ('PENDING_PAYMENT','REFUNDING','REFUND_EXCEPTION') order by o.updatedAt asc")
    List<String> reconciliationCandidates(org.springframework.data.domain.Pageable page);
}
