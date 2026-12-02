package com.wedding.platform.booking.persistence;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;
import java.util.*;
public interface ReservationOrderRepository extends JpaRepository<ReservationOrder, Long>, JpaSpecificationExecutor<ReservationOrder> {
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select o from ReservationOrder o where o.orderNo = :no and o.deleted = false")
    Optional<ReservationOrder> lockByOrderNo(@Param("no") String no);
    Optional<ReservationOrder> findByCustomerIdAndRequestId(Long customerId, String requestId);
    Optional<ReservationOrder> findByOrderNoAndDeletedFalse(String orderNo);
    @Query("select o.inquiryId from ReservationOrder o where o.orderNo = :no and o.deleted = false")
    Optional<Long> inquiryIdByOrderNo(@Param("no") String orderNo);
    List<ReservationOrder> findByInquiryIdAndDeletedFalseOrderByCreatedAtAscIdAsc(Long inquiryId);
    @Query("select o.orderNo from ReservationOrder o where o.deleted = false and o.status in ('PENDING_PAYMENT','REFUNDING','REFUND_EXCEPTION') order by o.updatedAt asc")
    List<String> reconciliationCandidates(org.springframework.data.domain.Pageable page);
}
