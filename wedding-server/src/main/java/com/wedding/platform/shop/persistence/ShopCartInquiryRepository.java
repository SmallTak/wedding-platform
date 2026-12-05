package com.wedding.platform.shop.persistence;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

/** 商城购物车咨询数据访问接口，负责商城购物车咨询的持久化与查询。 */
public interface ShopCartInquiryRepository extends JpaRepository<ShopCartInquiry, Long> {

    /**
     * 按订单编号判断是否存在商城购物车咨询。
     *
     * @param orderNo 订单编号
     * @return 是否成功
     */
    boolean existsByOrderNo(String orderNo);

    /**
     * 按已删除False订单按已创建时间Desc查询查询全部。
     *
     * @return 商城购物车咨询列表
     */
    List<ShopCartInquiry> findAllByDeletedFalseOrderByCreatedAtDesc();

    /**
     * 按用户ID和已删除False订单按已创建时间Desc查询查询全部。
     *
     * @param userId 用户ID
     * @return 商城购物车咨询列表
     */
    List<ShopCartInquiry> findAllByUserIdAndDeletedFalseOrderByCreatedAtDesc(Long userId);
}
