package com.wedding.platform.booking.persistence;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
public interface WechatIdentityRepository extends JpaRepository<WechatIdentity, Long> {
    Optional<WechatIdentity> findByAppIdAndOpenId(String appId, String openId);
    Optional<WechatIdentity> findByAppIdAndUserId(String appId, Long userId);
}
