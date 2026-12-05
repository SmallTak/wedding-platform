package com.wedding.platform.shop.persistence;

import org.springframework.data.jpa.repository.JpaRepository;

/** 商城支付配置数据访问接口，负责商城支付配置的持久化与查询。 */
public interface ShopPayConfigRepository extends JpaRepository<ShopPayConfig, Long> {
}
