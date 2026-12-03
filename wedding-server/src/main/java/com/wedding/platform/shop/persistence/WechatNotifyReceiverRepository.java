package com.wedding.platform.shop.persistence;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface WechatNotifyReceiverRepository extends JpaRepository<WechatNotifyReceiver, Long> {

    Optional<WechatNotifyReceiver> findByUserId(Long userId);

    boolean existsByUserId(Long userId);

    List<WechatNotifyReceiver> findAllByOrderByCreatedAtAsc();
}
