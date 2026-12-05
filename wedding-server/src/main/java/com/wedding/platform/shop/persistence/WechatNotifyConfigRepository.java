package com.wedding.platform.shop.persistence;

import org.springframework.data.jpa.repository.JpaRepository;

/** 微信通知配置数据访问接口，负责微信通知配置的持久化与查询。 */
public interface WechatNotifyConfigRepository extends JpaRepository<WechatNotifyConfig, Long> {
}
