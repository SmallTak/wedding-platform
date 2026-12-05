package com.wedding.platform.shop.persistence;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

/** 微信通知接收人数据访问接口，负责微信通知接收人的持久化与查询。 */
public interface WechatNotifyReceiverRepository extends JpaRepository<WechatNotifyReceiver, Long> {

    /**
     * 按用户ID查询微信通知接收人。
     *
     * @param userId 用户ID
     * @return 微信通知接收人（可能为空）
     */
    Optional<WechatNotifyReceiver> findByUserId(Long userId);

    /**
     * 按用户ID判断是否存在微信通知接收人。
     *
     * @param userId 用户ID
     * @return 是否成功
     */
    boolean existsByUserId(Long userId);

    /**
     * 按订单按已创建时间Asc查询查询全部。
     *
     * @return 微信通知接收人列表
     */
    List<WechatNotifyReceiver> findAllByOrderByCreatedAtAsc();
}
