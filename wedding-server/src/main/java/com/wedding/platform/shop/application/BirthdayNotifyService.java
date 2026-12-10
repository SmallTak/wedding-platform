package com.wedding.platform.shop.application;

import com.wedding.platform.booking.application.WechatSubscribeClient;
import com.wedding.platform.booking.payment.WechatProperties;
import com.wedding.platform.booking.persistence.WechatIdentityRepository;
import com.wedding.platform.platform.audit.AuditLogService;
import com.wedding.platform.platform.web.ApiException;
import com.wedding.platform.shop.persistence.WechatNotifyConfig;
import com.wedding.platform.shop.persistence.WechatNotifyConfigRepository;
import com.wedding.platform.shop.web.ShopDtos;
import com.wedding.platform.system.account.persistence.entity.CustomerProfile;
import com.wedding.platform.system.account.persistence.entity.SystemUser;
import com.wedding.platform.system.account.persistence.repository.CustomerProfileRepository;
import com.wedding.platform.system.account.persistence.repository.SystemUserRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 生日祝福：后台客户列表对「今日生日」客户一键发微信订阅消息。
 * 模板 ID 与祝福语后台可配；模板为微信公众平台「纪念日提醒」（字段：thing1 纪念日名称 / time2 纪念日日期 / thing3 纪念日祝福），
 * 且客户需先在小程序里授权订阅该模板。未配置、未授权、无微信身份时都给明确提示，不报错崩溃。
 */
@Service
public class BirthdayNotifyService {
    private static final long CONFIG_ID = 1L;
    private static final String DEFAULT_BLESSING = "生日快乐，貌美如花，万事顺遂！";
    private static final ZoneId ZONE = ZoneId.of("Asia/Shanghai");
    private static final DateTimeFormatter DATE_FORMAT = DateTimeFormatter.ofPattern("yyyy-MM-dd");

    private final WechatNotifyConfigRepository configs;
    private final SystemUserRepository users;
    private final CustomerProfileRepository profiles;
    private final WechatIdentityRepository identities;
    private final WechatSubscribeClient subscribeClient;
    private final WechatProperties wechatProperties;
    private final AuditLogService audit;
    private final ShopPayConfigService payConfig;

    /**
     * 构造生日通知服务。
     *
     * @param configs 配置
     * @param users 系统用户仓储
     * @param profiles 资料
     * @param identities 微信身份仓储
     * @param subscribeClient 订阅客户端
     * @param wechatProperties 微信配置属性
     * @param audit 审计日志服务
     * @param payConfig 支付与生日积分配置
     */
    public BirthdayNotifyService(WechatNotifyConfigRepository configs, SystemUserRepository users,
                                 CustomerProfileRepository profiles, WechatIdentityRepository identities,
                                 WechatSubscribeClient subscribeClient, WechatProperties wechatProperties,
                                 AuditLogService audit, ShopPayConfigService payConfig) {
        this.configs = configs;
        this.users = users;
        this.profiles = profiles;
        this.identities = identities;
        this.subscribeClient = subscribeClient;
        this.wechatProperties = wechatProperties;
        this.audit = audit;
        this.payConfig = payConfig;
    }

    /**
     * 获取生日通知配置。
     *
     * @return 生日配置响应
     */
    @Transactional(readOnly = true)
    public ShopDtos.BirthdayConfigResponse config() {
        WechatNotifyConfig config = configs.findById(CONFIG_ID).orElse(null);
        String blessing = config == null ? null : config.getBirthdayBlessing();
        String gift = config == null ? null : config.getBirthdayGift();
        return new ShopDtos.BirthdayConfigResponse(
                config == null ? null : config.getBirthdayTemplateId(),
                StringUtils.hasText(blessing) ? blessing : DEFAULT_BLESSING,
                payConfig.birthdayPoints(),
                StringUtils.hasText(gift) ? gift.trim() : "");
    }

    /** 首页大字。没配祝福语时用默认句。 */
    @Transactional(readOnly = true)
    public String homepageGreeting() {
        return config().blessing();
    }

    /** 首页第二行。配了赠送内容就用原文，否则积分大于 0 时写成「生日赠送 N 积分」。 */
    @Transactional(readOnly = true)
    public String homepageGift(int points) {
        String gift = config().gift();
        if (StringUtils.hasText(gift)) return gift;
        return points > 0 ? "生日赠送 " + points + " 积分" : "";
    }

    /**
     * 查询生日模板ID。
     *
     * @return 字符串结果
     */
    @Transactional(readOnly = true)
    public String birthdayTemplateId() {
        return configs.findById(CONFIG_ID).map(WechatNotifyConfig::getBirthdayTemplateId).orElse(null);
    }

    /**
     * 更新配置。
     *
     * @param operatorId operatorID
     * @param request 生日配置请求参数
     * @param ip IP地址
     * @return 生日配置响应
     */
    @Transactional
    public ShopDtos.BirthdayConfigResponse updateConfig(long operatorId, ShopDtos.BirthdayConfigRequest request, String ip) {
        WechatNotifyConfig config = configs.findById(CONFIG_ID).orElseGet(() -> {
            WechatNotifyConfig created = new WechatNotifyConfig();
            created.setId(CONFIG_ID);
            return created;
        });
        config.setBirthdayTemplateId(blankToNull(request.templateId()));
        config.setBirthdayBlessing(blankToNull(request.blessing()));
        config.setBirthdayGift(blankToNull(request.gift()));
        configs.saveAndFlush(config);
        if (request.points() != null) {
            payConfig.updateBirthdayPoints(operatorId, request.points(), ip);
        }
        audit.record(operatorId, "ADMIN", "SHOP", "UPDATE_BIRTHDAY_CONFIG", "WECHAT_NOTIFY_CONFIG", CONFIG_ID, "生日祝福设置", ip);
        return config();
    }

    /**
     * 发送Blessing。
     *
     * @param operatorId operatorID
     * @param customerId 客户ID
     * @param ip IP地址
     * @return 生日发送响应
     */
    @Transactional
    public ShopDtos.BirthdaySendResponse sendBlessing(long operatorId, long customerId, String ip) {
        SystemUser customer = users.findById(customerId).filter(item -> !Boolean.TRUE.equals(item.getDeleted()))
                .orElseThrow(() -> missing("CUSTOMER_NOT_FOUND", "客户不存在"));
        if (!"CUSTOMER".equals(customer.getAccountType()) || !"ACTIVE".equals(customer.getAccountStatus())) {
            throw invalid("CUSTOMER_UNAVAILABLE", "只能给正常使用的小程序客户发生日祝福");
        }
        CustomerProfile profile = profiles.findById(customerId).orElse(null);
        LocalDate birthDate = profile == null ? null : profile.getBirthDate();
        LocalDate today = LocalDate.now(ZONE);
        if (!LunarDates.isBirthday(birthDate, today)) {
            throw invalid("BIRTHDAY_NOT_TODAY", "该客户今天不是生日");
        }
        WechatNotifyConfig config = configs.findById(CONFIG_ID).orElse(null);
        String templateId = config == null ? null : config.getBirthdayTemplateId();
        if (!StringUtils.hasText(templateId)) {
            throw invalid("BIRTHDAY_TEMPLATE_NOT_CONFIGURED",
                    "生日祝福模板未配置：请先在微信公众平台申请生日祝福订阅模板，再到「生日祝福设置」里填写模板 ID");
        }
        String openId = identities.findByAppIdAndUserId(wechatProperties.getAppId(), customerId)
                .map(identity -> identity.getOpenId()).orElse(null);
        if (!StringUtils.hasText(openId)) {
            throw invalid("BIRTHDAY_NO_WECHAT", "该客户还没有微信身份，需先在小程序里登录后才能推送");
        }
        String blessing = config.getBirthdayBlessing();
        if (!StringUtils.hasText(blessing)) blessing = DEFAULT_BLESSING;
        String name = profile != null && StringUtils.hasText(profile.getNickname())
                ? profile.getNickname().trim()
                : (StringUtils.hasText(customer.getDisplayName()) ? customer.getDisplayName().trim() : "糖诗客户");
        Map<String, String> data = new LinkedHashMap<>();
        data.put("thing1", truncate(name + "生日", 20));
        data.put("time2", DATE_FORMAT.format(today));
        data.put("thing3", truncate(blessing.trim(), 20));
        var result = subscribeClient.sendResult(openId, templateId.trim(), "pages/mine/index", data);
        if (!result.sent()) {
            // 43101=user refuse to accept the msg：客户未授权或一次性授权已用完，与模板字段无关。
            if (result.errcode() == 43101) {
                throw invalid("BIRTHDAY_NOT_SUBSCRIBED",
                        "发送失败：客户尚未授权生日祝福（微信订阅是一次性的）。让客户在小程序「我的 → 生日祝福提醒」点允许后再发");
            }
            if (result.errcode() == 47003 || result.errcode() == 40037) {
                throw invalid("BIRTHDAY_TEMPLATE_INVALID",
                        "发送失败：生日祝福模板配置有误（微信错误码 " + result.errcode() + "），请核对公众平台纪念日提醒模板");
            }
            throw invalid("BIRTHDAY_SEND_FAILED",
                    "发送失败：微信返回错误码 " + result.errcode() + "，请稍后再试");
        }
        audit.record(operatorId, "ADMIN", "SHOP", "SEND_BIRTHDAY_BLESSING", "USER", customerId, name, ip);
        return new ShopDtos.BirthdaySendResponse(true, "生日祝福已发送");
    }

    private String truncate(String value, int max) {
        if (value == null) return "";
        return value.length() <= max ? value : value.substring(0, max);
    }

    private String blankToNull(String value) {
        return StringUtils.hasText(value) ? value.trim() : null;
    }

    private ApiException invalid(String code, String message) {
        return new ApiException(HttpStatus.BAD_REQUEST, code, message);
    }

    private ApiException missing(String code, String message) {
        return new ApiException(HttpStatus.NOT_FOUND, code, message);
    }
}
