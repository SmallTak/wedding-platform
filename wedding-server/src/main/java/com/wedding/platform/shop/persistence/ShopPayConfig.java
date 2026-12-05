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

import java.math.BigDecimal;
import java.time.Instant;

/** 商城支付配置实体，对应数据表 shop_pay_config。 */
@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "shop_pay_config")
public class ShopPayConfig {

    @Id
    private Long id;

    @Column(name = "merchant_id", length = 32)
    private String merchantId;

    @Column(name = "merchant_serial", length = 64)
    private String merchantSerial;

    @Column(name = "api_v3_key", length = 64)
    private String apiV3Key;

    @Column(name = "private_key_path", length = 300)
    private String privateKeyPath;

    @Column(name = "public_key_path", length = 300)
    private String publicKeyPath;

    @Column(name = "public_key_id", length = 64)
    private String publicKeyId;

    @Column(name = "notify_base_url", length = 200)
    private String notifyBaseUrl;

    @Column(name = "points_per_yuan", nullable = false, precision = 8, scale = 4)
    private BigDecimal pointsPerYuan = BigDecimal.ONE;

    /** 生日积分奖励（后台可配，默认 20 分；0 表示关闭生日积分）。 */
    @Column(name = "birthday_points", nullable = false)
    private Integer birthdayPoints = 20;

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
