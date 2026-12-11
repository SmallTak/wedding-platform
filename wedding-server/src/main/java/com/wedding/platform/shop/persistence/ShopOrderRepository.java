package com.wedding.platform.shop.persistence;

import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

/** 商城订单数据访问接口，负责商城订单的持久化与查询。 */
public interface ShopOrderRepository extends JpaRepository<ShopOrder, Long> {

    /**
     * 按订单编号判断是否存在商城订单。
     *
     * @param orderNo 订单编号
     * @return 是否成功
     */
    boolean existsByOrderNo(String orderNo);

    /**
     * 按订单编号查询商城订单。
     *
     * @param orderNo 订单编号
     * @return 商城订单（可能为空）
     */
    Optional<ShopOrder> findByOrderNo(String orderNo);

    /**
     * 按订单编号加锁查询商城订单。
     *
     * @param orderNo 订单编号
     * @return 商城订单（可能为空）
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select o from ShopOrder o where o.orderNo = :orderNo")
    Optional<ShopOrder> lockByOrderNo(@Param("orderNo") String orderNo);

    /**
     * 按ID加锁查询商城订单。
     *
     * @param id ID
     * @return 商城订单（可能为空）
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select o from ShopOrder o where o.id = :id")
    Optional<ShopOrder> lockById(@Param("id") Long id);

    /**
     * 按已删除False订单按已创建时间Desc查询查询全部。
     *
     * @return 商城订单列表
     */
    List<ShopOrder> findAllByDeletedFalseOrderByCreatedAtDesc();

    /**
     * 按核销码判断是否存在商城订单。
     *
     * @param verifyCode 核销码
     * @return 是否存在
     */
    boolean existsByVerifyCode(String verifyCode);

    /**
     * 按核销码查询商城订单。
     *
     * @param verifyCode 核销码
     * @return 商城订单（可能为空）
     */
    Optional<ShopOrder> findByVerifyCode(String verifyCode);

    /**
     * 按核销码加锁查询商城订单（核销时防并发重复核销）。
     *
     * @param verifyCode 核销码
     * @return 商城订单（可能为空）
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select o from ShopOrder o where o.verifyCode = :verifyCode")
    Optional<ShopOrder> lockByVerifyCode(@Param("verifyCode") String verifyCode);

    /**
     * 按用户ID和已删除False订单按已创建时间Desc查询查询全部。
     *
     * @param userId 用户ID
     * @return 商城订单列表
     */
    List<ShopOrder> findAllByUserIdAndDeletedFalseOrderByCreatedAtDesc(Long userId);

    /**
     * 查指定状态下创建时间早于 cutoff 的未删除订单（超时未支付自动取消用），按创建时间升序，分页取。
     *
     * @param status 订单状态
     * @param before 创建时间上限（早于该时间即超时）
     * @param pageable 分页（单次最多处理一页，剩下的下一分钟继续扫）
     * @return 商城订单列表
     */
    List<ShopOrder> findAllByStatusAndDeletedFalseAndCreatedAtBeforeOrderByCreatedAtAsc(
            ShopOrder.Status status, Instant before, Pageable pageable);
}
