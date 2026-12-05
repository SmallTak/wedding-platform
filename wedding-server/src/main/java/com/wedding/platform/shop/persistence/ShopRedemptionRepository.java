package com.wedding.platform.shop.persistence;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

/** 商城兑换数据访问接口，负责商城兑换的持久化与查询。 */
public interface ShopRedemptionRepository extends JpaRepository<ShopRedemption, Long> {

    /**
     * 加锁商城兑换。
     *
     * @param id ID
     * @return 商城兑换（可能为空）
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select r from ShopRedemption r where r.id = :id and r.deleted = false")
    Optional<ShopRedemption> lock(@Param("id") Long id);

    /**
     * 按Pickup编码判断是否存在商城兑换。
     *
     * @param pickupCode pickup编码
     * @return 是否成功
     */
    boolean existsByPickupCode(String pickupCode);

    /**
     * 按订单编号判断是否存在商城兑换。
     *
     * @param orderNo 订单编号
     * @return 是否成功
     */
    boolean existsByOrderNo(String orderNo);

    /**
     * 按已删除False订单按已创建时间Desc查询查询全部。
     *
     * @return 商城兑换列表
     */
    List<ShopRedemption> findAllByDeletedFalseOrderByCreatedAtDesc();

    /**
     * 按用户ID和已删除False订单按已创建时间Desc查询查询全部。
     *
     * @param userId 用户ID
     * @return 商城兑换列表
     */
    List<ShopRedemption> findAllByUserIdAndDeletedFalseOrderByCreatedAtDesc(Long userId);
}
