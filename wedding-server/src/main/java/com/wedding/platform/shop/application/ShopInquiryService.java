package com.wedding.platform.shop.application;

import com.wedding.platform.booking.application.WechatSubscribeClient;
import com.wedding.platform.booking.payment.WechatProperties;
import com.wedding.platform.booking.persistence.WechatIdentityRepository;
import com.wedding.platform.platform.audit.AuditLogService;
import com.wedding.platform.platform.web.ApiException;
import com.wedding.platform.shop.persistence.ShopCartInquiry;
import com.wedding.platform.shop.persistence.ShopCartInquiryRepository;
import com.wedding.platform.shop.persistence.ShopProduct;
import com.wedding.platform.shop.persistence.ShopProductRepository;
import com.wedding.platform.shop.persistence.WechatNotifyConfig;
import com.wedding.platform.shop.persistence.WechatNotifyConfigRepository;
import com.wedding.platform.shop.persistence.WechatNotifyReceiver;
import com.wedding.platform.shop.persistence.WechatNotifyReceiverRepository;
import com.wedding.platform.shop.web.ShopInquiryDtos;
import com.wedding.platform.system.account.persistence.entity.CustomerProfile;
import com.wedding.platform.system.account.persistence.entity.SystemUser;
import com.wedding.platform.system.account.persistence.repository.CustomerProfileRepository;
import com.wedding.platform.system.account.persistence.repository.SystemUserRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.ObjectMapper;

import java.math.BigDecimal;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.Function;
import java.util.stream.Collectors;

/** 商城咨询业务服务，处理商城咨询相关业务逻辑。 */
@Service
public class ShopInquiryService {
    private static final Logger log = LoggerFactory.getLogger(ShopInquiryService.class);
    private static final long CONFIG_ID = 1L;
    private static final DateTimeFormatter DATE_FORMAT =
            DateTimeFormatter.ofPattern("yyyy年M月d日 HH:mm").withZone(ZoneId.of("Asia/Shanghai"));

    private final ShopCartInquiryRepository inquiries;
    private final ShopProductRepository products;
    private final SystemUserRepository users;
    private final CustomerProfileRepository profiles;
    private final WechatIdentityRepository identities;
    private final WechatNotifyConfigRepository configs;
    private final WechatNotifyReceiverRepository receivers;
    private final WechatSubscribeClient subscribeClient;
    private final WechatProperties wechatProperties;
    private final ObjectMapper mapper;
    private final AuditLogService audit;

    /**
     * 构造商城咨询服务。
     *
     * @param inquiries 咨询
     * @param products 商品
     * @param users 系统用户仓储
     * @param profiles 资料
     * @param identities 微信身份仓储
     * @param configs 配置
     * @param receivers 接收人
     * @param subscribeClient 订阅客户端
     * @param wechatProperties 微信配置属性
     * @param mapper 对象映射器
     * @param audit 审计日志服务
     */
    public ShopInquiryService(ShopCartInquiryRepository inquiries, ShopProductRepository products,
                              SystemUserRepository users, CustomerProfileRepository profiles,
                              WechatIdentityRepository identities, WechatNotifyConfigRepository configs,
                              WechatNotifyReceiverRepository receivers, WechatSubscribeClient subscribeClient,
                              WechatProperties wechatProperties, ObjectMapper mapper, AuditLogService audit) {
        this.inquiries = inquiries;
        this.products = products;
        this.users = users;
        this.profiles = profiles;
        this.identities = identities;
        this.configs = configs;
        this.receivers = receivers;
        this.subscribeClient = subscribeClient;
        this.wechatProperties = wechatProperties;
        this.mapper = mapper;
        this.audit = audit;
    }

    /**
     * 创建商城咨询。
     *
     * @param userId 用户ID
     * @param request 创建咨询请求参数
     * @return 咨询响应
     */
    @Transactional
    public ShopInquiryDtos.InquiryResponse create(long userId, ShopInquiryDtos.CreateInquiryRequest request) {
        customer(userId);
        Map<Long, Integer> merged = new LinkedHashMap<>();
        for (ShopInquiryDtos.CartItemRequest item : request.items()) {
            merged.merge(item.productId(), item.quantity(), Integer::sum);
        }
        if (merged.isEmpty()) throw invalid("CART_EMPTY", "购物车是空的");
        List<ShopInquiryDtos.ItemSnapshot> snapshots = new ArrayList<>();
        BigDecimal total = BigDecimal.ZERO;
        int count = 0;
        for (Map.Entry<Long, Integer> entry : merged.entrySet()) {
            int quantity = entry.getValue();
            if (quantity < 1 || quantity > 99) throw invalid("CART_QUANTITY_INVALID", "单件商品数量需在 1 到 99 之间");
            ShopProduct product = products.findById(entry.getKey())
                    .filter(item -> !Boolean.TRUE.equals(item.getDeleted()) && "ACTIVE".equals(item.getStatus()))
                    .orElseThrow(() -> invalid("PRODUCT_UNAVAILABLE", "有商品已下架，请刷新购物车"));
            BigDecimal subtotal = product.getPrice().multiply(BigDecimal.valueOf(quantity));
            total = total.add(subtotal);
            count += quantity;
            snapshots.add(new ShopInquiryDtos.ItemSnapshot(
                    product.getId(), product.getName(), product.getImagePath(),
                    product.getPrice(), quantity, subtotal, null, null));
        }
        ShopCartInquiry inquiry = new ShopCartInquiry();
        inquiry.setOrderNo(orderNo());
        inquiry.setUserId(userId);
        inquiry.setItemsJson(writeJson(snapshots));
        inquiry.setTotalAmount(total);
        inquiry.setItemCount(count);
        inquiry.setStatus(ShopCartInquiry.Status.PENDING);
        inquiry.setNotifyStatus(ShopCartInquiry.NotifyStatus.SKIPPED);
        inquiry.setCreatedBy(userId);
        inquiry.setUpdatedBy(userId);
        inquiry = inquiries.saveAndFlush(inquiry);
        audit.record(userId, "CUSTOMER", "SHOP", "CREATE_CART_INQUIRY", "SHOP_CART_INQUIRY",
                inquiry.getId(), inquiry.getOrderNo(), null);
        notifyAdmins(inquiry);
        return present(inquiry);
    }

    /**
     * 分页查询我的。
     *
     * @param userId 用户ID
     * @return 咨询响应列表
     */
    @Transactional(readOnly = true)
    public List<ShopInquiryDtos.InquiryResponse> listMine(long userId) {
        return inquiries.findAllByUserIdAndDeletedFalseOrderByCreatedAtDesc(userId).stream().map(this::present).toList();
    }

    /**
     * 查询商城咨询详情。
     *
     * @param requesterId requesterID
     * @param id ID
     * @return 咨询响应
     */
    @Transactional(readOnly = true)
    public ShopInquiryDtos.InquiryResponse detail(long requesterId, long id) {
        ShopCartInquiry inquiry = inquiries.findById(id)
                .filter(item -> !Boolean.TRUE.equals(item.getDeleted()))
                .orElseThrow(() -> missing("INQUIRY_NOT_FOUND", "咨询单不存在"));
        boolean owner = inquiry.getUserId().equals(requesterId);
        boolean receiver = receivers.existsByUserId(requesterId);
        if (!owner && !receiver) throw missing("INQUIRY_NOT_FOUND", "咨询单不存在");
        return present(inquiry);
    }

    /**
     * 分页查询全部商城咨询。
     *
     * @return 咨询响应列表
     */
    @Transactional(readOnly = true)
    public List<ShopInquiryDtos.InquiryResponse> listAll() {
        return inquiries.findAllByDeletedFalseOrderByCreatedAtDesc().stream().map(this::present).toList();
    }

    /**
     * 更新状态。
     *
     * @param operatorId operatorID
     * @param id ID
     * @param status 状态
     * @param ip IP地址
     * @return 咨询响应
     */
    @Transactional
    public ShopInquiryDtos.InquiryResponse updateStatus(long operatorId, long id, String status, String ip) {
        ShopCartInquiry inquiry = inquiries.findById(id)
                .filter(item -> !Boolean.TRUE.equals(item.getDeleted()))
                .orElseThrow(() -> missing("INQUIRY_NOT_FOUND", "咨询单不存在"));
        inquiry.setStatus(ShopCartInquiry.Status.valueOf(status));
        inquiry.setUpdatedBy(operatorId);
        inquiry = inquiries.saveAndFlush(inquiry);
        audit.record(operatorId, "ADMIN", "SHOP", "UPDATE_CART_INQUIRY_STATUS", "SHOP_CART_INQUIRY", id, status, ip);
        return present(inquiry);
    }

    /**
     * 查询模板ID。
     *
     * @return 字符串结果
     */
    @Transactional(readOnly = true)
    public String templateId() {
        return configs.findById(CONFIG_ID).map(WechatNotifyConfig::getTemplateId).orElse(null);
    }

    /**
     * 生成订阅页小程序码：scene 直接带当前绑定码，扫码直达订阅页自动登记，
     * 绑定码轮换后旧码里的绑定码即失效。每次调用都按当前绑定码现生成，不缓存。
     */
    @Transactional
    public byte[] notifyQrCode(long operatorId, String ip) {
        WechatNotifyConfig config = configs.findById(CONFIG_ID).orElse(null);
        String bindCode = config == null ? null : config.getBindCode();
        if (!StringUtils.hasText(bindCode)) {
            throw invalid("BIND_CODE_NOT_SET", "请先保存绑定码，再生成小程序码");
        }
        String scene = bindCode.trim();
        if (scene.length() > 32 || !scene.chars().allMatch(ShopInquiryService::isSceneChar)) {
            throw invalid("BIND_CODE_SCENE_INVALID", "绑定码只能用字母、数字和常用符号且不超过 32 位，请调整后保存");
        }
        // 小程序尚未正式发布，码按体验版生成，扫码打开体验版订阅页；正式发布后改回 release 重新生成即可
        byte[] image = subscribeClient.getUnlimitedCode(scene, "pages/admin-notify/index", "trial");
        if (image == null || image.length == 0) {
            throw new ApiException(HttpStatus.BAD_GATEWAY, "QRCODE_GENERATE_FAILED", "小程序码生成失败，请稍后重试");
        }
        audit.record(operatorId, "ADMIN", "SHOP", "GENERATE_NOTIFY_QRCODE", "WECHAT_NOTIFY_CONFIG", CONFIG_ID, null, ip);
        return image;
    }

    /**
     * 查询subscription状态。
     *
     * @param userId 用户ID
     * @return Subscription响应
     */
    @Transactional(readOnly = true)
    public ShopInquiryDtos.SubscriptionResponse subscriptionStatus(long userId) {
        return new ShopInquiryDtos.SubscriptionResponse(receivers.existsByUserId(userId), templateId());
    }

    private static boolean isSceneChar(int ch) {
        // 微信 scene 允许：数字、大小写字母及 !#$&'()*+,/:;=?@-._~
        return Character.isLetterOrDigit(ch) || "!#$&'()*+,/:;=?@-._~".indexOf(ch) >= 0;
    }

    /**
     * 订阅商城咨询。
     *
     * @param userId 用户ID
     * @param bindCode 绑定编码
     * @return 订阅响应
     */
    @Transactional
    public ShopInquiryDtos.SubscribeResponse subscribe(long userId, String bindCode) {
        WechatNotifyConfig config = configs.findById(CONFIG_ID)
                .orElseThrow(() -> invalid("NOTIFY_NOT_CONFIGURED", "管理员通知尚未配置"));
        if (!StringUtils.hasText(config.getBindCode()) || !config.getBindCode().equals(bindCode.trim())) {
            throw invalid("BIND_CODE_INVALID", "绑定码不正确");
        }
        String openId = identities.findByAppIdAndUserId(wechatProperties.getAppId(), userId)
                .map(identity -> identity.getOpenId())
                .orElseThrow(() -> invalid("WECHAT_IDENTITY_MISSING", "请先在微信小程序里登录后再订阅"));
        WechatNotifyReceiver receiver = receivers.findByUserId(userId).orElseGet(WechatNotifyReceiver::new);
        receiver.setUserId(userId);
        receiver.setOpenId(openId);
        receivers.saveAndFlush(receiver);
        return new ShopInquiryDtos.SubscribeResponse(true, config.getTemplateId());
    }

    /**
     * 发送通知配置。
     *
     * @return 通知配置响应
     */
    @Transactional(readOnly = true)
    public ShopInquiryDtos.NotifyConfigResponse notifyConfig() {
        WechatNotifyConfig config = configs.findById(CONFIG_ID).orElse(null);
        return new ShopInquiryDtos.NotifyConfigResponse(
                config == null ? null : config.getTemplateId(),
                config == null ? null : config.getBindCode(),
                (int) receivers.count());
    }

    /**
     * 更新通知配置。
     *
     * @param operatorId operatorID
     * @param request 通知配置请求参数
     * @param ip IP地址
     * @return 通知配置响应
     */
    @Transactional
    public ShopInquiryDtos.NotifyConfigResponse updateNotifyConfig(long operatorId, ShopInquiryDtos.NotifyConfigRequest request, String ip) {
        WechatNotifyConfig config = configs.findById(CONFIG_ID).orElseGet(() -> {
            WechatNotifyConfig created = new WechatNotifyConfig();
            created.setId(CONFIG_ID);
            return created;
        });
        config.setTemplateId(blankToNull(request.templateId()));
        config.setBindCode(blankToNull(request.bindCode()));
        configs.saveAndFlush(config);
        audit.record(operatorId, "ADMIN", "SHOP", "UPDATE_NOTIFY_CONFIG", "WECHAT_NOTIFY_CONFIG", CONFIG_ID, null, ip);
        return notifyConfig();
    }

    /**
     * 分页查询接收人。
     *
     * @return 接收人响应列表
     */
    @Transactional(readOnly = true)
    public List<ShopInquiryDtos.ReceiverResponse> listReceivers() {
        List<WechatNotifyReceiver> all = receivers.findAllByOrderByCreatedAtAsc();
        Map<Long, SystemUser> people = users.findAllById(all.stream().map(WechatNotifyReceiver::getUserId).collect(Collectors.toSet()))
                .stream().collect(Collectors.toMap(SystemUser::getId, Function.identity()));
        return all.stream().map(receiver -> {
            SystemUser user = people.get(receiver.getUserId());
            String name = user == null ? "" : (StringUtils.hasText(user.getDisplayName()) ? user.getDisplayName() : "");
            return new ShopInquiryDtos.ReceiverResponse(receiver.getId(), receiver.getUserId(), name, receiver.getCreatedAt());
        }).toList();
    }

    /**
     * 删除接收人。
     *
     * @param operatorId operatorID
     * @param receiverId 接收人ID
     * @param ip IP地址
     */
    @Transactional
    public void removeReceiver(long operatorId, long receiverId, String ip) {
        receivers.findById(receiverId).ifPresent(receiver -> {
            receivers.delete(receiver);
            audit.record(operatorId, "ADMIN", "SHOP", "REMOVE_NOTIFY_RECEIVER", "WECHAT_NOTIFY_RECEIVER", receiverId, null, ip);
        });
    }

    private void notifyAdmins(ShopCartInquiry inquiry) {
        try {
            String templateId = templateId();
            List<WechatNotifyReceiver> targets = receivers.findAllByOrderByCreatedAtAsc();
            if (!StringUtils.hasText(templateId) || targets.isEmpty()) {
                inquiry.setNotifyStatus(ShopCartInquiry.NotifyStatus.SKIPPED);
                inquiries.saveAndFlush(inquiry);
                return;
            }
            // 与订单共用新模板「订单支付成功通知」字段：character_string1 单号 / date2 时间 / amount3 金额 / thing4 商品名称
            String productNames = String.join("、", readItems(inquiry.getItemsJson()).stream()
                    .map(ShopInquiryDtos.ItemSnapshot::productName).filter(StringUtils::hasText).toList());
            Map<String, String> data = new LinkedHashMap<>();
            data.put("character_string1", truncate(inquiry.getOrderNo(), 32));
            data.put("date2", DATE_FORMAT.format(inquiry.getCreatedAt()));
            data.put("amount3", inquiry.getTotalAmount().setScale(2, java.math.RoundingMode.HALF_UP).toPlainString());
            data.put("thing4", truncate(StringUtils.hasText(productNames) ? productNames : "糖诗甄选商品", 20));
            String page = "pages/cart-inquiry/index?id=" + inquiry.getId();
            boolean anySent = false;
            for (WechatNotifyReceiver target : targets) {
                if (subscribeClient.send(target.getOpenId(), templateId, page, data)) anySent = true;
            }
            inquiry.setNotifyStatus(anySent ? ShopCartInquiry.NotifyStatus.SENT : ShopCartInquiry.NotifyStatus.FAILED);
            inquiries.saveAndFlush(inquiry);
        } catch (Exception e) {
            log.warn("notify admins for inquiry {} failed", inquiry.getId(), e);
            try {
                inquiry.setNotifyStatus(ShopCartInquiry.NotifyStatus.FAILED);
                inquiries.saveAndFlush(inquiry);
            } catch (Exception ignored) {
            }
        }
    }

    private ShopInquiryDtos.InquiryResponse present(ShopCartInquiry inquiry) {
        SystemUser user = users.findById(inquiry.getUserId()).orElse(null);
        CustomerProfile profile = profiles.findById(inquiry.getUserId()).orElse(null);
        String mobile = user == null || user.getMobile() == null ? "" : user.getMobile();
        String contactPhone = profile == null || profile.getContactPhone() == null ? "" : profile.getContactPhone();
        return new ShopInquiryDtos.InquiryResponse(
                inquiry.getId(), inquiry.getOrderNo(), inquiry.getUserId(),
                customerName(inquiry.getUserId(), user), mobile, contactPhone,
                readItems(inquiry.getItemsJson()), inquiry.getTotalAmount(), inquiry.getItemCount(),
                inquiry.getStatus().name(), inquiry.getNotifyStatus().name(), inquiry.getCreatedAt());
    }

    private String customerName(long userId, SystemUser user) {
        CustomerProfile profile = profiles.findById(userId).orElse(null);
        if (profile != null && StringUtils.hasText(profile.getNickname())) return profile.getNickname().trim();
        if (user != null && StringUtils.hasText(user.getDisplayName())) return user.getDisplayName().trim();
        return "微信客户";
    }

    private SystemUser customer(long userId) {
        SystemUser user = users.findById(userId).filter(item -> !Boolean.TRUE.equals(item.getDeleted()))
                .orElseThrow(() -> missing("CUSTOMER_NOT_FOUND", "用户不存在"));
        if (!"CUSTOMER".equals(user.getAccountType()) || !"ACTIVE".equals(user.getAccountStatus())) {
            throw invalid("CUSTOMER_UNAVAILABLE", "当前账号暂时不能提交咨询");
        }
        return user;
    }

    private String orderNo() {
        ThreadLocalRandom random = ThreadLocalRandom.current();
        for (int attempt = 0; attempt < 8; attempt++) {
            StringBuilder value = new StringBuilder("ZX");
            for (int i = 0; i < 10; i++) value.append(random.nextInt(10));
            String candidate = value.toString();
            if (!inquiries.existsByOrderNo(candidate)) return candidate;
        }
        throw conflict("CODE_EXHAUSTED", "暂时无法生成咨询单号，请重试");
    }

    private String writeJson(List<ShopInquiryDtos.ItemSnapshot> snapshots) {
        try {
            return mapper.writeValueAsString(snapshots);
        } catch (Exception e) {
            throw new ApiException(HttpStatus.INTERNAL_SERVER_ERROR, "INQUIRY_SNAPSHOT_FAILED", "咨询单保存失败，请重试");
        }
    }

    private List<ShopInquiryDtos.ItemSnapshot> readItems(String json) {
        try {
            return mapper.readValue(json, new TypeReference<List<ShopInquiryDtos.ItemSnapshot>>() {});
        } catch (Exception e) {
            return List.of();
        }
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

    private ApiException conflict(String code, String message) {
        return new ApiException(HttpStatus.CONFLICT, code, message);
    }

    private ApiException missing(String code, String message) {
        return new ApiException(HttpStatus.NOT_FOUND, code, message);
    }
}
