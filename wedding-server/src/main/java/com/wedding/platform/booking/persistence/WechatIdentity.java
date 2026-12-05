package com.wedding.platform.booking.persistence;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;
/** 微信身份实体，对应数据表 wechat_identity。 */
@Getter @Setter @Entity @Table(name = "wechat_identity")
public class WechatIdentity {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) private Long id;
    @Column(name = "user_id", nullable = false) private Long userId;
    @Column(name = "app_id", nullable = false, length = 64) private String appId;
    @Column(name = "open_id", nullable = false, length = 128) private String openId;
}
