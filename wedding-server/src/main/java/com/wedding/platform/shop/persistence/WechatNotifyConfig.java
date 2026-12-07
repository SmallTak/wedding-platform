package com.wedding.platform.shop.persistence;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;

/** 微信通知配置实体，对应数据表 wechat_notify_config。 */
@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "wechat_notify_config")
public class WechatNotifyConfig {

    @Id
    private Long id;

    @Column(name = "template_id", length = 64)
    private String templateId;

    @Column(name = "bind_code", length = 32)
    private String bindCode;

    @Column(name = "birthday_template_id", length = 64)
    private String birthdayTemplateId;

    @Column(name = "birthday_blessing", length = 200)
    private String birthdayBlessing;

    /** 首页礼花下方展示的赠送内容，空则按积分写成「生日赠送 N 积分」。 */
    @Column(name = "birthday_gift", length = 80)
    private String birthdayGift;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @PrePersist
    void prePersist() {
        updatedAt = Instant.now();
    }

    @PreUpdate
    void preUpdate() {
        updatedAt = Instant.now();
    }
}
