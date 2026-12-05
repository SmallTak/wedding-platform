package com.wedding.platform.booking.persistence;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
/** 微信身份数据访问接口，负责微信身份的持久化与查询。 */
public interface WechatIdentityRepository extends JpaRepository<WechatIdentity, Long> {
    /**
     * 按应用ID和开启ID查询微信身份。
     *
     * @param appId 应用ID
     * @param openId 微信 OpenID
     * @return 微信身份（可能为空）
     */
    Optional<WechatIdentity> findByAppIdAndOpenId(String appId, String openId);
    /**
     * 按应用ID和用户ID查询微信身份。
     *
     * @param appId 应用ID
     * @param userId 用户ID
     * @return 微信身份（可能为空）
     */
    Optional<WechatIdentity> findByAppIdAndUserId(String appId, Long userId);
}
