package com.wedding.platform.shop.application;

import com.wedding.platform.booking.payment.PaymentGateway;
import com.wedding.platform.booking.payment.WechatPaymentGateway;
import com.wedding.platform.booking.payment.WechatProperties;
import com.wedding.platform.platform.audit.AuditLogService;
import com.wedding.platform.platform.web.ApiException;
import com.wedding.platform.shop.persistence.ShopPayConfig;
import com.wedding.platform.shop.persistence.ShopPayConfigRepository;
import com.wedding.platform.shop.web.ShopOrderDtos;
import jakarta.annotation.PostConstruct;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.PosixFilePermission;
import java.util.Set;

/**
 * 微信支付商户配置：数据库单行配置，后台可改；保存后写入 WechatProperties 并重建支付客户端，
 * 环境变量只作初始兜底。商户私钥与微信支付公钥文件存服务器安全目录，不进代码仓库。
 */
@Service
public class ShopPayConfigService {
    private static final Logger log = LoggerFactory.getLogger(ShopPayConfigService.class);
    private static final long CONFIG_ID = 1L;
    private static final String KEY_DIR = "/etc/wedding-platform/wechat-pay";
    private static final String MASK = "********";

    private final ShopPayConfigRepository configs;
    private final WechatProperties properties;
    private final PaymentGateway gateway;
    private final AuditLogService audit;

    /**
     * 构造商城支付配置服务。
     *
     * @param configs 配置
     * @param properties 微信配置属性
     * @param gateway 支付网关
     * @param audit 审计日志服务
     */
    public ShopPayConfigService(ShopPayConfigRepository configs, WechatProperties properties,
                                PaymentGateway gateway, AuditLogService audit) {
        this.configs = configs;
        this.properties = properties;
        this.gateway = gateway;
        this.audit = audit;
    }

    @PostConstruct
    void applyOnStartup() {
        try {
            configs.findById(CONFIG_ID).ifPresent(this::apply);
        } catch (Exception e) {
            log.warn("apply shop pay config on startup failed", e);
        }
    }

    /**
     * 获取商城支付配置配置。
     *
     * @return 支付配置响应
     */
    @Transactional(readOnly = true)
    public ShopOrderDtos.PayConfigResponse config() {
        ShopPayConfig config = configs.findById(CONFIG_ID).orElse(null);
        // 数据库未配的项回显服务器环境里的现有商户配置（保存后以数据库为准）。
        String apiV3Key = firstText(config == null ? null : config.getApiV3Key(), properties.getApiV3Key());
        return new ShopOrderDtos.PayConfigResponse(
                firstText(config == null ? null : config.getMerchantId(), properties.getMerchantId()),
                firstText(config == null ? null : config.getMerchantSerial(), properties.getMerchantSerialNumber()),
                StringUtils.hasText(apiV3Key),
                StringUtils.hasText(apiV3Key) ? MASK : null,
                firstText(config == null ? null : config.getPublicKeyId(), properties.getPublicKeyId()),
                firstText(config == null ? null : config.getNotifyBaseUrl(), properties.getNotifyBaseUrl()),
                keyReadable(firstText(config == null ? null : config.getPrivateKeyPath(), properties.getPrivateKeyPath())),
                keyReadable(firstText(config == null ? null : config.getPublicKeyPath(), properties.getPublicKeyPath())),
                gateway.ready(),
                pointsPerYuan(config),
                birthdayPoints(config));
    }

    private String firstText(String preferred, String fallback) {
        return StringUtils.hasText(preferred) ? preferred : (StringUtils.hasText(fallback) ? fallback : null);
    }

    /**
     * 更新商城支付配置。
     *
     * @param operatorId operatorID
     * @param request 支付配置请求参数
     * @param ip IP地址
     * @return 支付配置响应
     */
    @Transactional
    public ShopOrderDtos.PayConfigResponse update(long operatorId, ShopOrderDtos.PayConfigRequest request, String ip) {
        ShopPayConfig config = loadOrCreate();
        config.setMerchantId(blankToNull(request.merchantId()));
        config.setMerchantSerial(blankToNull(request.merchantSerial()));
        // 前端回传掩码时保留原密钥；传空字符串表示清空。
        if (request.apiV3Key() == null || MASK.equals(request.apiV3Key().trim())) {
            // keep existing
        } else {
            config.setApiV3Key(blankToNull(request.apiV3Key()));
        }
        config.setPublicKeyId(blankToNull(request.publicKeyId()));
        config.setNotifyBaseUrl(blankToNull(request.notifyBaseUrl()));
        configs.saveAndFlush(config);
        apply(config);
        audit.record(operatorId, "ADMIN", "SHOP", "UPDATE_PAY_CONFIG", "SHOP_PAY_CONFIG", CONFIG_ID, null, ip);
        return config();
    }

    /**
     * 更新积分规则。
     *
     * @param operatorId operatorID
     * @param pointsPerYuan 积分每Yuan
     * @param ip IP地址
     * @return 支付配置响应
     */
    @Transactional
    public ShopOrderDtos.PayConfigResponse updatePointsRule(long operatorId, BigDecimal pointsPerYuan, String ip) {
        ShopPayConfig config = loadOrCreate();
        config.setPointsPerYuan(pointsPerYuan);
        configs.saveAndFlush(config);
        audit.record(operatorId, "ADMIN", "SHOP", "UPDATE_POINTS_RULE", "SHOP_PAY_CONFIG", CONFIG_ID,
                pointsPerYuan.toPlainString(), ip);
        return config();
    }

    /**
     * 上传键。
     *
     * @param operatorId operatorID
     * @param kind 种类
     * @param file 文件
     * @param ip IP地址
     * @return 支付配置响应
     */
    @Transactional
    public ShopOrderDtos.PayConfigResponse uploadKey(long operatorId, String kind, MultipartFile file, String ip) {
        if (file == null || file.isEmpty()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "KEY_FILE_EMPTY", "请选择要上传的密钥文件");
        }
        if (file.getSize() > 64 * 1024) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "KEY_FILE_TOO_LARGE", "密钥文件过大，请确认选对了文件");
        }
        boolean privateKey = "private".equals(kind);
        if (!privateKey && !"public".equals(kind)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "KEY_KIND_INVALID", "密钥类型不正确");
        }
        String fileName = privateKey ? "apiclient_key.pem" : "pub_key.pem";
        try {
            Path dir = Path.of(KEY_DIR);
            Files.createDirectories(dir);
            Path target = dir.resolve(fileName);
            Files.write(target, file.getBytes());
            try {
                Files.setPosixFilePermissions(target, Set.of(PosixFilePermission.OWNER_READ, PosixFilePermission.OWNER_WRITE));
            } catch (Exception ignored) {
            }
            ShopPayConfig config = loadOrCreate();
            if (privateKey) {
                config.setPrivateKeyPath(target.toString());
            } else {
                config.setPublicKeyPath(target.toString());
            }
            configs.saveAndFlush(config);
            apply(config);
        } catch (IOException e) {
            throw new ApiException(HttpStatus.INTERNAL_SERVER_ERROR, "KEY_SAVE_FAILED", "密钥文件保存失败，请重试");
        }
        audit.record(operatorId, "ADMIN", "SHOP", privateKey ? "UPLOAD_PAY_PRIVATE_KEY" : "UPLOAD_PAY_PUBLIC_KEY",
                "SHOP_PAY_CONFIG", CONFIG_ID, null, ip);
        return config();
    }

    /** 生日积分奖励（后台可配，默认 20 分；0 表示关闭）。 */
    @Transactional(readOnly = true)
    public int birthdayPoints() {
        return birthdayPoints(configs.findById(CONFIG_ID).orElse(null));
    }

    private int birthdayPoints(ShopPayConfig config) {
        return config == null || config.getBirthdayPoints() == null ? 20 : config.getBirthdayPoints();
    }

    /**
     * 更新生日积分。
     *
     * @param operatorId operatorID
     * @param birthdayPoints 生日积分
     * @param ip IP地址
     * @return 支付配置响应
     */
    @Transactional
    public ShopOrderDtos.PayConfigResponse updateBirthdayPoints(long operatorId, int birthdayPoints, String ip) {
        ShopPayConfig config = loadOrCreate();
        config.setBirthdayPoints(birthdayPoints);
        configs.saveAndFlush(config);
        audit.record(operatorId, "ADMIN", "SHOP", "UPDATE_BIRTHDAY_POINTS", "SHOP_PAY_CONFIG", CONFIG_ID,
                String.valueOf(birthdayPoints), ip);
        return config();
    }

    /**
     * 查询积分每Yuan。
     *
     * @return 高精度数值
     */
    @Transactional(readOnly = true)
    public BigDecimal pointsPerYuan() {
        return pointsPerYuan(configs.findById(CONFIG_ID).orElse(null));
    }

    private BigDecimal pointsPerYuan(ShopPayConfig config) {
        return config == null || config.getPointsPerYuan() == null ? BigDecimal.ONE : config.getPointsPerYuan();
    }

    private ShopPayConfig loadOrCreate() {
        return configs.findById(CONFIG_ID).orElseGet(() -> {
            ShopPayConfig created = new ShopPayConfig();
            created.setId(CONFIG_ID);
            created.setPointsPerYuan(BigDecimal.ONE);
            created.setBirthdayPoints(20);
            return created;
        });
    }

    /** 数据库里配了商户号就启用支付；逐项只覆盖数据库里有值的字段，没填的沿用环境配置。 */
    private void apply(ShopPayConfig config) {
        if (!StringUtils.hasText(config.getMerchantId())) {
            return;
        }
        properties.setMerchantId(config.getMerchantId().trim());
        if (StringUtils.hasText(config.getMerchantSerial())) properties.setMerchantSerialNumber(config.getMerchantSerial().trim());
        if (StringUtils.hasText(config.getApiV3Key())) properties.setApiV3Key(config.getApiV3Key().trim());
        if (StringUtils.hasText(config.getPrivateKeyPath())) properties.setPrivateKeyPath(config.getPrivateKeyPath().trim());
        if (StringUtils.hasText(config.getPublicKeyPath())) properties.setPublicKeyPath(config.getPublicKeyPath().trim());
        if (StringUtils.hasText(config.getPublicKeyId())) properties.setPublicKeyId(config.getPublicKeyId().trim());
        if (StringUtils.hasText(config.getNotifyBaseUrl())) {
            properties.setNotifyBaseUrl(config.getNotifyBaseUrl().trim());
        }
        properties.setPayEnabled(true);
        if (gateway instanceof WechatPaymentGateway wechatGateway) {
            wechatGateway.reload();
        }
        log.info("shop pay config applied, paymentReady={}", gateway.ready());
    }

    private boolean keyReadable(String path) {
        return StringUtils.hasText(path) && Files.isReadable(Path.of(path));
    }

    private String value(String text) {
        return text == null ? "" : text.trim();
    }

    private String blankToNull(String text) {
        return StringUtils.hasText(text) ? text.trim() : null;
    }
}
