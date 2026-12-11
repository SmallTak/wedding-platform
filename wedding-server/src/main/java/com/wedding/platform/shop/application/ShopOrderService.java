package com.wedding.platform.shop.application;

import com.wedding.platform.booking.application.WechatSubscribeClient;
import com.wedding.platform.booking.payment.PaymentGateway;
import com.wedding.platform.booking.payment.WechatProperties;
import com.wedding.platform.booking.persistence.WechatIdentityRepository;
import com.wedding.platform.platform.audit.AuditLogService;
import com.wedding.platform.platform.web.ApiException;
import com.wedding.platform.platform.web.PageResponse;
import com.wedding.platform.shop.persistence.PointAccount;
import com.wedding.platform.shop.persistence.PointAccountRepository;
import com.wedding.platform.shop.persistence.PointLedger;
import com.wedding.platform.shop.persistence.PointLedgerRepository;
import com.wedding.platform.shop.persistence.ShopOrder;
import com.wedding.platform.shop.persistence.ShopOrderRefund;
import com.wedding.platform.shop.persistence.ShopOrderRefundRepository;
import com.wedding.platform.shop.persistence.ShopOrderRepository;
import com.wedding.platform.shop.persistence.ShopProduct;
import com.wedding.platform.shop.persistence.ShopProductRepository;
import com.wedding.platform.shop.persistence.ShopProductVariant;
import com.wedding.platform.shop.persistence.ShopProductVariantRepository;
import com.wedding.platform.shop.persistence.WechatNotifyConfig;
import com.wedding.platform.shop.persistence.WechatNotifyConfigRepository;
import com.wedding.platform.shop.persistence.WechatNotifyReceiver;
import com.wedding.platform.shop.persistence.WechatNotifyReceiverRepository;
import com.wedding.platform.shop.web.ShopInquiryDtos;
import com.wedding.platform.shop.web.ShopOrderDtos;
import com.wedding.platform.system.account.persistence.entity.CustomerProfile;
import com.wedding.platform.system.account.persistence.entity.SystemUser;
import com.wedding.platform.system.account.persistence.repository.CustomerProfileRepository;
import com.wedding.platform.system.account.persistence.repository.SystemUserRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.ObjectMapper;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.security.SecureRandom;
import java.util.Objects;
import java.util.concurrent.ThreadLocalRandom;

/**
 * 糖诗甄选订单：购物车结算建单 → 微信支付 JSAPI 下单 → 回调/查单确认 → 按金额赠积分 → 订阅消息通知买家与管理员。
 * 赠积分幂等：只在订单从待支付变为已支付时执行一次，流水带订单号。
 */
@Service
public class ShopOrderService {
    private static final Logger log = LoggerFactory.getLogger(ShopOrderService.class);
    private static final long NOTIFY_CONFIG_ID = 1L;
    /** 待支付订单超时自动取消的时限（分钟）：下单后超过该时间仍未支付，定时任务置为已取消。 */
    private static final long UNPAID_CANCEL_MINUTES = 10;
    private static final DateTimeFormatter DATE_FORMAT =
            DateTimeFormatter.ofPattern("yyyy年M月d日 HH:mm").withZone(ZoneId.of("Asia/Shanghai"));

    private final ShopOrderRepository orders;
    private final ShopOrderRefundRepository refunds;
    private final TransactionTemplate tx;
    private final ShopProductRepository products;
    private final ShopProductVariantRepository variants;
    private final SystemUserRepository users;
    private final CustomerProfileRepository profiles;
    private final WechatIdentityRepository identities;
    private final WechatNotifyConfigRepository notifyConfigs;
    private final WechatNotifyReceiverRepository receivers;
    private final PointAccountRepository accounts;
    private final PointLedgerRepository ledger;
    private final WechatSubscribeClient subscribeClient;
    private final PaymentGateway gateway;
    private final WechatProperties wechatProperties;
    private final ShopPayConfigService payConfig;
    private final ObjectMapper mapper;
    private final AuditLogService audit;

    /**
     * 构造商城订单服务。
     *
     * @param orders 商城订单仓储
     * @param refunds 退款记录仓储
     * @param transactionManager 事务管理器（退款先落记录再调微信）
     * @param products 商品
     * @param variants 规格
     * @param users 系统用户仓储
     * @param profiles 资料
     * @param identities 微信身份仓储
     * @param notifyConfigs 通知配置
     * @param receivers 接收人
     * @param accounts 账号
     * @param ledger 流水
     * @param subscribeClient 订阅客户端
     * @param gateway 支付网关
     * @param wechatProperties 微信配置属性
     * @param payConfig 支付配置
     * @param mapper 对象映射器
     * @param audit 审计日志服务
     */
    public ShopOrderService(ShopOrderRepository orders, ShopOrderRefundRepository refunds,
                            PlatformTransactionManager transactionManager,
                            ShopProductRepository products,
                            ShopProductVariantRepository variants,
                            SystemUserRepository users, CustomerProfileRepository profiles,
                            WechatIdentityRepository identities, WechatNotifyConfigRepository notifyConfigs,
                            WechatNotifyReceiverRepository receivers, PointAccountRepository accounts,
                            PointLedgerRepository ledger, WechatSubscribeClient subscribeClient,
                            PaymentGateway gateway, WechatProperties wechatProperties,
                            ShopPayConfigService payConfig, ObjectMapper mapper, AuditLogService audit) {
        this.orders = orders;
        this.refunds = refunds;
        this.tx = new TransactionTemplate(transactionManager);
        this.products = products;
        this.variants = variants;
        this.users = users;
        this.profiles = profiles;
        this.identities = identities;
        this.notifyConfigs = notifyConfigs;
        this.receivers = receivers;
        this.accounts = accounts;
        this.ledger = ledger;
        this.subscribeClient = subscribeClient;
        this.gateway = gateway;
        this.wechatProperties = wechatProperties;
        this.payConfig = payConfig;
        this.mapper = mapper;
        this.audit = audit;
    }

    /**
     * 创建商城订单。
     *
     * @param userId 用户ID
     * @param request 创建订单请求参数
     * @return 订单响应
     */
    @Transactional
    public ShopOrderDtos.OrderResponse create(long userId, ShopOrderDtos.CreateOrderRequest request) {
        customer(userId);
        Map<String, ShopInquiryDtos.CartItemRequest> mergedItems = new LinkedHashMap<>();
        Map<String, Integer> merged = new LinkedHashMap<>();
        for (ShopInquiryDtos.CartItemRequest item : request.items()) {
            String key = item.productId() + ":" + (item.variantId() == null ? "" : item.variantId());
            merged.merge(key, item.quantity(), Integer::sum);
            mergedItems.put(key, item);
        }
        if (merged.isEmpty()) throw invalid("CART_EMPTY", "购物车是空的");
        List<ShopInquiryDtos.ItemSnapshot> snapshots = new ArrayList<>();
        BigDecimal total = BigDecimal.ZERO;
        int count = 0;
        for (Map.Entry<String, Integer> entry : merged.entrySet()) {
            int quantity = entry.getValue();
            if (quantity < 1 || quantity > 99) throw invalid("CART_QUANTITY_INVALID", "单件商品数量需在 1 到 99 之间");
            ShopInquiryDtos.CartItemRequest item = mergedItems.get(entry.getKey());
            ShopProduct product = products.findById(item.productId())
                    .filter(found -> !Boolean.TRUE.equals(found.getDeleted()) && "ACTIVE".equals(found.getStatus()))
                    .orElseThrow(() -> invalid("PRODUCT_UNAVAILABLE", "有商品已下架，请刷新购物车"));
            List<ShopProductVariant> productVariants = variants
                    .findAllByProductIdAndDeletedFalseOrderBySortOrderAscIdAsc(product.getId());
            BigDecimal unitPrice;
            Long variantId = null;
            String variantName = null;
            if (!productVariants.isEmpty()) {
                if (item.variantId() == null) {
                    throw invalid("PRODUCT_VARIANT_REQUIRED", "「" + product.getName() + "」需要先选规格");
                }
                ShopProductVariant variant = productVariants.stream()
                        .filter(found -> found.getId().equals(item.variantId()) && "ACTIVE".equals(found.getStatus()))
                        .findFirst()
                        .orElseThrow(() -> invalid("PRODUCT_VARIANT_UNAVAILABLE", "所选规格已下架，请重新选择"));
                if (variant.getStock() < quantity) {
                    throw invalid("PRODUCT_STOCK_INSUFFICIENT", "「" + product.getName() + " " + variant.getName() + "」库存不足");
                }
                unitPrice = variant.getPrice();
                variantId = variant.getId();
                variantName = variant.getName();
            } else {
                if (item.variantId() != null) {
                    throw invalid("PRODUCT_VARIANT_UNAVAILABLE", "所选规格不存在，请刷新购物车");
                }
                if (product.getStock() < quantity) {
                    throw invalid("PRODUCT_STOCK_INSUFFICIENT", "「" + product.getName() + "」库存不足");
                }
                unitPrice = product.getPrice();
            }
            BigDecimal subtotal = unitPrice.multiply(BigDecimal.valueOf(quantity));
            total = total.add(subtotal);
            count += quantity;
            snapshots.add(new ShopInquiryDtos.ItemSnapshot(
                    product.getId(), product.getName(), product.getImagePath(),
                    unitPrice, quantity, subtotal, variantId, variantName));
        }
        if (total.compareTo(BigDecimal.ZERO) <= 0) throw invalid("ORDER_AMOUNT_INVALID", "订单金额不正确");
        ShopOrder order = new ShopOrder();
        order.setOrderNo(orderNo());
        order.setUserId(userId);
        order.setItemsJson(writeJson(snapshots));
        order.setTotalAmount(total);
        order.setItemCount(count);
        order.setStatus(ShopOrder.Status.UNPAID);
        order.setPointsAwarded(0);
        order.setNotifyStatus(ShopOrder.NotifyStatus.SKIPPED);
        order.setCreatedBy(userId);
        order.setUpdatedBy(userId);
        order = orders.saveAndFlush(order);
        audit.record(userId, "CUSTOMER", "SHOP", "CREATE_ORDER", "SHOP_ORDER", order.getId(), order.getOrderNo(), null);
        return present(order);
    }

    /**
     * 分页查询我的。
     *
     * @param userId 用户ID
     * @return 订单响应列表
     */
    @Transactional
    public List<ShopOrderDtos.OrderResponse> listMine(long userId) {
        return orders.findAllByUserIdAndDeletedFalseOrderByCreatedAtDesc(userId).stream()
                .peek(this::ensureVerifyCode).map(this::present).toList();
    }

    /**
     * 查询商城订单详情。
     *
     * @param requesterId requesterID
     * @param id ID
     * @return 订单响应
     */
    @Transactional
    public ShopOrderDtos.OrderResponse detail(long requesterId, long id) {
        ShopOrder order = orders.findById(id)
                .filter(item -> !Boolean.TRUE.equals(item.getDeleted()))
                .orElseThrow(() -> missing("ORDER_NOT_FOUND", "订单不存在"));
        boolean owner = order.getUserId().equals(requesterId);
        boolean receiver = receivers.existsByUserId(requesterId);
        if (!owner && !receiver) throw missing("ORDER_NOT_FOUND", "订单不存在");
        ensureVerifyCode(order);
        return present(order);
    }

    /** 发起微信支付：返回小程序 wx.requestPayment 参数。未配商户号时明确报「支付未配置」。 */
    @Transactional
    public Map<String, String> pay(long userId, long id) {
        ShopOrder order = lockOwned(userId, id);
        if (order.getStatus() == ShopOrder.Status.CANCELLED) {
            throw invalid("ORDER_CANCELLED", "订单已取消，请重新下单");
        }
        if (order.getStatus() != ShopOrder.Status.UNPAID) {
            throw invalid("ORDER_NOT_PAYABLE", "这张订单当前状态不能支付");
        }
        if (!gateway.ready()) {
            throw new ApiException(HttpStatus.SERVICE_UNAVAILABLE, "PAYMENT_NOT_CONFIGURED",
                    "支付未配置，请联系管理员开通微信支付");
        }
        String openId = identities.findByAppIdAndUserId(wechatProperties.getAppId(), userId)
                .map(identity -> identity.getOpenId())
                .orElseThrow(() -> invalid("WECHAT_IDENTITY_MISSING", "请先在微信小程序里登录后再支付"));
        int amountFen = amountFen(order);
        Instant expiresAt = Instant.now().plus(30, ChronoUnit.MINUTES);
        return gateway.prepay(order.getOrderNo(), "糖诗甄选订单" + order.getOrderNo(), amountFen, openId, expiresAt);
    }

    /** 主动查单兜底：用户回到订单页时查一次微信侧状态，已支付则走同一套确认逻辑。 */
    @Transactional
    public ShopOrderDtos.OrderResponse sync(long userId, long id) {
        ShopOrder order = lockOwned(userId, id);
        if (order.getStatus() == ShopOrder.Status.UNPAID && gateway.ready()) {
            PaymentGateway.Payment payment = gateway.query(order.getOrderNo());
            if ("SUCCESS".equals(payment.state())) {
                applyPayment(order, payment);
            }
        }
        ensureVerifyCode(order);
        return present(order);
    }

    /**
     * 取消商城订单。
     *
     * @param userId 用户ID
     * @param id ID
     * @return 订单响应
     */
    @Transactional
    public ShopOrderDtos.OrderResponse cancel(long userId, long id) {
        ShopOrder order = lockOwned(userId, id);
        if (order.getStatus() != ShopOrder.Status.UNPAID) {
            throw invalid("ORDER_NOT_CANCELLABLE", "这张订单当前状态不能取消");
        }
        order.setStatus(ShopOrder.Status.CANCELLED);
        order.setUpdatedBy(userId);
        orders.saveAndFlush(order);
        if (gateway.ready()) {
            try {
                gateway.close(order.getOrderNo());
            } catch (Exception e) {
                log.warn("close wechat order {} failed", order.getOrderNo(), e);
            }
        }
        audit.record(userId, "CUSTOMER", "SHOP", "CANCEL_ORDER", "SHOP_ORDER", order.getId(), order.getOrderNo(), null);
        return present(order);
    }

    /** 微信支付回调（已由网关验签解密）：校验金额与商户信息后确认到账，重复通知不重复赠积分。 */
    @Transactional
    public void receivePayment(PaymentGateway.Payment payment) {
        if (!"SUCCESS".equals(payment.state())) {
            throw invalid("INVALID_PAYMENT_STATE", "支付通知状态无效");
        }
        ShopOrder order = orders.lockByOrderNo(payment.orderNo())
                .filter(item -> !Boolean.TRUE.equals(item.getDeleted()))
                .orElseThrow(() -> missing("ORDER_NOT_FOUND", "订单不存在"));
        applyPayment(order, payment);
    }

    /** 管理员手动确认收款（线下已收款时用）：走与支付回调相同的确认与赠积分逻辑。 */
    @Transactional
    public ShopOrderDtos.OrderResponse adminMarkPaid(long operatorId, long id, String ip) {
        ShopOrder order = orders.lockById(id)
                .filter(item -> !Boolean.TRUE.equals(item.getDeleted()))
                .orElseThrow(() -> missing("ORDER_NOT_FOUND", "订单不存在"));
        if (order.getStatus() != ShopOrder.Status.UNPAID) {
            throw invalid("ORDER_NOT_PAYABLE", "这张订单当前状态不能确认收款");
        }
        markPaid(order, "MANUAL-" + order.getOrderNo(), Instant.now());
        order.setUpdatedBy(operatorId);
        orders.saveAndFlush(order);
        audit.record(operatorId, "ADMIN", "SHOP", "MARK_ORDER_PAID", "SHOP_ORDER", id, order.getOrderNo(), ip);
        return present(order);
    }

    /**
     * 分页查询全部商城订单。
     *
     * @return 订单响应列表
     */
    @Transactional
    public List<ShopOrderDtos.OrderResponse> listAll() {
        return orders.findAllByDeletedFalseOrderByCreatedAtDesc().stream()
                .peek(this::ensureVerifyCode).map(this::present).toList();
    }

    /**
     * 分页查询Paged。
     *
     * @param keyword 搜索关键词
     * @param status 状态
     * @param page 页码（从 0 开始）
     * @param size 每页条数
     * @return 订单响应分页结果
     */
    @Transactional
    public PageResponse<ShopOrderDtos.OrderResponse> listPaged(String keyword, String status, int page, int size) {
        List<ShopOrderDtos.OrderResponse> filtered = listAll().stream()
                .filter(order -> status == null || status.isBlank() || status.equals(order.status()))
                .filter(order -> {
                    java.util.List<String> fields = new java.util.ArrayList<>(java.util.Arrays.asList(
                            order.orderNo(), order.customerName(), order.mobile(), order.contactPhone()));
                    if (order.items() != null) order.items().forEach(item -> fields.add(item.productName()));
                    return PageResponse.matches(keyword, fields);
                })
                .toList();
        return PageResponse.of(filtered, page, size);
    }

    /**
     * 更新状态。
     *
     * @param operatorId operatorID
     * @param id ID
     * @param status 状态
     * @param ip IP地址
     * @return 订单响应
     */
    @Transactional
    public ShopOrderDtos.OrderResponse updateStatus(long operatorId, long id, String status, String ip) {
        ShopOrder order = orders.lockById(id)
                .filter(item -> !Boolean.TRUE.equals(item.getDeleted()))
                .orElseThrow(() -> missing("ORDER_NOT_FOUND", "订单不存在"));
        ShopOrder.Status target = ShopOrder.Status.valueOf(status);
        // 状态机收紧：手动只能未支付→取消、已支付/部分退款→完成；已支付取消必须走退款，已核销/已退款/已取消为终态不可手动改。
        boolean allowed = (target == ShopOrder.Status.COMPLETED
                    && (order.getStatus() == ShopOrder.Status.PAID
                        || order.getStatus() == ShopOrder.Status.PARTIALLY_REFUNDED))
                || (target == ShopOrder.Status.CANCELLED && order.getStatus() == ShopOrder.Status.UNPAID);
        if (!allowed) {
            throw invalid("ORDER_STATUS_INVALID", "当前状态不能这样修改，已支付订单请走退款");
        }
        order.setStatus(target);
        order.setUpdatedBy(operatorId);
        orders.saveAndFlush(order);
        audit.record(operatorId, "ADMIN", "SHOP", "UPDATE_ORDER_STATUS", "SHOP_ORDER", id, status, ip);
        return present(order);
    }

    /** 后台按核销码查订单（核销前先核对商品、金额、买家与状态）。 */
    @Transactional(readOnly = true)
    public ShopOrderDtos.OrderResponse verifyLookup(String code) {
        ShopOrder order = orders.findByVerifyCode(normalizeVerifyCode(code))
                .filter(item -> !Boolean.TRUE.equals(item.getDeleted()))
                .orElseThrow(() -> missing("VERIFY_CODE_NOT_FOUND", "核销码不存在，请核对后重试"));
        return present(order);
    }

    /** 后台确认核销：已核销的码拦截重复核销，成功后订单变已核销并记录核销时间与管理员。 */
    @Transactional
    public ShopOrderDtos.OrderResponse redeem(long operatorId, String code, String ip) {
        ShopOrder order = orders.lockByVerifyCode(normalizeVerifyCode(code))
                .filter(item -> !Boolean.TRUE.equals(item.getDeleted()))
                .orElseThrow(() -> missing("VERIFY_CODE_NOT_FOUND", "核销码不存在，请核对后重试"));
        if (order.getStatus() == ShopOrder.Status.REDEEMED) {
            throw conflict("VERIFY_CODE_USED", "该核销码已核销，不能重复核销");
        }
        if (order.getStatus() != ShopOrder.Status.PAID
                && order.getStatus() != ShopOrder.Status.PARTIALLY_REFUNDED) {
            throw invalid("VERIFY_ORDER_NOT_PAID", "这张订单当前状态不能核销");
        }
        // 全额退款已发起但回调未落账时状态仍是已支付：已退+退款中占用达到实付即视为核销码失效，禁止核销。
        if (refundableAmount(order).compareTo(BigDecimal.ZERO) <= 0) {
            throw conflict("VERIFY_ORDER_REFUNDED", "订单已全额退款（或退款处理中），核销码已失效，不能核销");
        }
        order.setStatus(ShopOrder.Status.REDEEMED);
        order.setRedeemedAt(Instant.now());
        order.setRedeemedBy(operatorId);
        order.setUpdatedBy(operatorId);
        orders.saveAndFlush(order);
        audit.record(operatorId, "ADMIN", "SHOP", "REDEEM_ORDER", "SHOP_ORDER", order.getId(), order.getOrderNo(), ip);
        return present(order);
    }

    /**
     * 后台发起退款（支持部分/多次）：先在事务内锁订单校验剩余可退并落退款记录（退款中占用额度），
     * 提交后再调微信退款，最后按微信返回更新记录与订单状态；同幂等键重试返回已有记录不重复退。
     * 已核销订单可退（退货退款），全额退款后核销码失效；线下确认收款的订单不能走微信退款。
     *
     * @param operatorId 操作管理员ID
     * @param id 订单ID
     * @param request 退款请求（金额/原因/幂等键）
     * @param ip 操作IP
     * @return 更新后的订单（含退款记录）
     */
    public ShopOrderDtos.OrderResponse refund(long operatorId, long id, ShopOrderDtos.RefundRequest request, String ip) {
        ShopOrderRefund created = tx.execute(status -> {
            ShopOrder order = orders.lockById(id)
                    .filter(item -> !Boolean.TRUE.equals(item.getDeleted()))
                    .orElseThrow(() -> missing("ORDER_NOT_FOUND", "订单不存在"));
            var existing = refunds.findByIdempotencyKey(request.idempotencyKey().trim());
            if (existing.isPresent()) {
                if (!existing.get().getOrderId().equals(order.getId())) {
                    throw conflict("REFUND_IDEMPOTENCY_CONFLICT", "幂等键已被其他订单使用");
                }
                return existing.get();
            }
            if (!java.util.Set.of(ShopOrder.Status.PAID, ShopOrder.Status.PARTIALLY_REFUNDED,
                    ShopOrder.Status.REDEEMED, ShopOrder.Status.COMPLETED).contains(order.getStatus())) {
                throw invalid("ORDER_NOT_REFUNDABLE", "这张订单当前状态不能退款");
            }
            if (order.getTransactionId() == null || order.getTransactionId().startsWith("MANUAL-")) {
                throw invalid("ORDER_NOT_REFUNDABLE", "线下确认收款的订单请线下退款");
            }
            if (!gateway.ready()) {
                throw new ApiException(HttpStatus.SERVICE_UNAVAILABLE, "PAYMENT_NOT_CONFIGURED", "支付未配置，无法退款");
            }
            BigDecimal amount = request.amount().setScale(2, RoundingMode.HALF_UP);
            if (amount.compareTo(request.amount()) != 0 || amount.compareTo(BigDecimal.ZERO) <= 0) {
                throw invalid("REFUND_AMOUNT_INVALID", "退款金额需大于 0 且最多两位小数");
            }
            BigDecimal refundable = refundableAmount(order);
            if (amount.compareTo(refundable) > 0) {
                throw invalid("REFUND_AMOUNT_EXCEEDS", "退款金额超过剩余可退 ¥" + refundable.toPlainString());
            }
            ShopOrderRefund refund = new ShopOrderRefund();
            refund.setOrderId(order.getId());
            refund.setRefundNo(refundNo());
            refund.setIdempotencyKey(request.idempotencyKey().trim());
            refund.setAmount(amount);
            refund.setStatus(ShopOrderRefund.Status.PROCESSING);
            refund.setReason(StringUtils.hasText(request.reason()) ? request.reason().trim() : null);
            refund.setOperatorId(operatorId);
            refund.setCreatedAt(Instant.now());
            refund.setUpdatedAt(Instant.now());
            refund = refunds.saveAndFlush(refund);
            audit.record(operatorId, "ADMIN", "SHOP", "REFUND_ORDER", "SHOP_ORDER", order.getId(),
                    refund.getRefundNo() + " ¥" + amount.toPlainString(), ip);
            return refund;
        });
        if (created.getStatus() == ShopOrderRefund.Status.PROCESSING) {
            ShopOrder orderSnapshot = orders.findById(id).orElseThrow();
            try {
                PaymentGateway.Refund result = gateway.refund(orderSnapshot.getOrderNo(), created.getRefundNo(),
                        fen(created.getAmount()), amountFen(orderSnapshot),
                        StringUtils.hasText(created.getReason()) ? created.getReason() : "糖诗甄选订单退款");
                applyRefundResult(result);
            } catch (RuntimeException e) {
                // 微信侧结果未知时查单对账：查不到说明未受理，释放占用；查到按其状态更新。
                try {
                    PaymentGateway.Refund queried = gateway.queryRefund(created.getRefundNo());
                    if ("NOT_FOUND".equals(queried.state())) {
                        markRefundFailed(created.getRefundNo());
                        throw e;
                    }
                    applyRefundResult(queried);
                } catch (ApiException queryError) {
                    if (queryError == e) throw e;
                    log.warn("refund {} result unknown, keep processing for reconciliation", created.getRefundNo(), e);
                }
            }
        }
        return tx.execute(status -> present(orders.findById(id).orElseThrow()));
    }

    /**
     * 后台对账一笔退款中记录：查微信退款状态并更新订单（回调丢失时兜底）。
     *
     * @param operatorId 操作管理员ID
     * @param id 订单ID
     * @param refundId 退款记录ID
     * @return 更新后的订单（含退款记录）
     */
    public ShopOrderDtos.OrderResponse syncRefund(long operatorId, long id, long refundId) {
        ShopOrderRefund refund = refunds.findById(refundId)
                .filter(item -> item.getOrderId().equals(id))
                .orElseThrow(() -> missing("REFUND_NOT_FOUND", "退款记录不存在"));
        if (refund.getStatus() == ShopOrderRefund.Status.PROCESSING
                || refund.getStatus() == ShopOrderRefund.Status.ABNORMAL) {
            PaymentGateway.Refund queried = gateway.queryRefund(refund.getRefundNo());
            if ("NOT_FOUND".equals(queried.state())) {
                markRefundFailed(refund.getRefundNo());
            } else {
                applyRefundResult(queried);
            }
        }
        return tx.execute(status -> present(orders.findById(id).orElseThrow()));
    }

    /**
     * 定时对账退款中/异常记录：微信退款成功但回调延迟或丢失时，主动查单落账，
     * 避免订单长期停在已支付、核销码未失效。查不到且已超过 10 分钟才标记失败释放占用。
     */
    @Scheduled(fixedDelay = 60000, initialDelay = 30000)
    public void reconcileProcessingRefunds() {
        if (!gateway.ready()) return;
        var pending = refunds.findAllByStatusInOrderByCreatedAtAsc(
                List.of(ShopOrderRefund.Status.PROCESSING, ShopOrderRefund.Status.ABNORMAL));
        for (ShopOrderRefund refund : pending) {
            try {
                PaymentGateway.Refund queried = gateway.queryRefund(refund.getRefundNo());
                if ("NOT_FOUND".equals(queried.state())) {
                    if (refund.getCreatedAt() != null
                            && refund.getCreatedAt().isBefore(Instant.now().minus(10, ChronoUnit.MINUTES))) {
                        markRefundFailed(refund.getRefundNo());
                    }
                } else {
                    applyRefundResult(queried);
                }
            } catch (RuntimeException e) {
                log.warn("reconcile refund {} failed", refund.getRefundNo(), e);
            }
        }
    }

    /**
     * 定时取消超时未支付订单：每分钟扫一次，创建超过 10 分钟仍待支付的订单置为已取消，并关闭微信预付单。
     * 防撞车：每单先行锁再复核状态（与支付回调、手动取消共用同一把行锁），已不是待支付就跳过；
     * 支付回调里已取消的订单同样会被拒（ORDER_CANCELLED），两边不会把一单同时写成已支付和已取消。
     * 库存：下单时只校验不扣库存（扣库存发生在支付成功时），所以待支付订单取消本身无库存可释放；
     * 这里仍调一次 restoreStock（stockDeductedAt 为空时直接返回），将来流程改成下单占库存也能正确释放。
     * 单次最多处理 100 单，剩下的下一分钟继续扫；某一单失败只记日志，不阻塞其他单。
     */
    @Scheduled(fixedDelay = 60000, initialDelay = 30000)
    public void cancelExpiredUnpaidOrders() {
        Instant cutoff = Instant.now().minus(UNPAID_CANCEL_MINUTES, ChronoUnit.MINUTES);
        List<ShopOrder> expired = orders.findAllByStatusAndDeletedFalseAndCreatedAtBeforeOrderByCreatedAtAsc(
                ShopOrder.Status.UNPAID, cutoff, PageRequest.of(0, 100));
        for (ShopOrder candidate : expired) {
            try {
                tx.executeWithoutResult(status -> {
                    ShopOrder order = orders.lockById(candidate.getId())
                            .filter(item -> !Boolean.TRUE.equals(item.getDeleted()))
                            .orElse(null);
                    if (order == null || order.getStatus() != ShopOrder.Status.UNPAID) return;
                    order.setStatus(ShopOrder.Status.CANCELLED);
                    restoreStock(order);
                    orders.saveAndFlush(order);
                    audit.record(null, "SYSTEM", "SHOP", "AUTO_CANCEL_UNPAID_ORDER", "SHOP_ORDER",
                            order.getId(), order.getOrderNo(), null);
                });
                if (gateway.ready()) {
                    try {
                        gateway.close(candidate.getOrderNo());
                    } catch (Exception e) {
                        log.warn("close wechat order {} failed", candidate.getOrderNo(), e);
                    }
                }
            } catch (RuntimeException e) {
                log.warn("auto cancel unpaid order {} failed", candidate.getOrderNo(), e);
            }
        }
    }

    /** 微信退款回调：校验商户/金额后更新退款记录与订单，重复通知幂等。 */
    public void receiveRefund(PaymentGateway.Refund result) {
        applyRefundResult(result);
    }

    /** 按微信退款结果更新记录与订单：成功累计已退、按比例扣回积分、全额退款核销码失效并回补未核销库存。 */
    private void applyRefundResult(PaymentGateway.Refund result) {
        tx.executeWithoutResult(status -> {
            ShopOrderRefund refund = refunds.lockByRefundNo(result.refundNo())
                    .orElseThrow(() -> missing("REFUND_NOT_FOUND", "退款记录不存在"));
            ShopOrder order = orders.lockById(refund.getOrderId())
                    .orElseThrow(() -> missing("ORDER_NOT_FOUND", "订单不存在"));
            if (!Objects.equals(order.getOrderNo(), result.orderNo())
                    || fen(refund.getAmount()) != result.amountFen()
                    || amountFen(order) != result.totalFen()
                    || !"CNY".equals(result.currency())
                    || !wechatProperties.getMerchantId().equals(result.merchantId())) {
                throw invalid("REFUND_MISMATCH", "退款通知与订单不匹配");
            }
            if (refund.getStatus() == ShopOrderRefund.Status.SUCCESS) return;
            refund.setUpdatedAt(Instant.now());
            switch (result.state()) {
                case "SUCCESS" -> {
                    refund.setStatus(ShopOrderRefund.Status.SUCCESS);
                    refund.setFinishedAt(Instant.now());
                    refunds.saveAndFlush(refund);
                    BigDecimal refunded = order.getRefundedAmount().add(refund.getAmount());
                    order.setRefundedAmount(refunded);
                    clawBackPoints(order, refunded);
                    boolean full = refunded.compareTo(order.getTotalAmount()) >= 0;
                    if (full) {
                        boolean wasRedeemed = order.getStatus() == ShopOrder.Status.REDEEMED;
                        order.setStatus(ShopOrder.Status.REFUNDED);
                        if (!wasRedeemed) restoreStock(order);
                    } else if (order.getStatus() == ShopOrder.Status.PAID) {
                        order.setStatus(ShopOrder.Status.PARTIALLY_REFUNDED);
                    }
                    orders.saveAndFlush(order);
                    audit.record(null, "SYSTEM", "SHOP", "REFUND_CONFIRMED", "SHOP_ORDER", order.getId(),
                            refund.getRefundNo(), null);
                }
                case "ABNORMAL" -> {
                    refund.setStatus(ShopOrderRefund.Status.ABNORMAL);
                    refunds.saveAndFlush(refund);
                }
                case "CLOSED" -> {
                    refund.setStatus(ShopOrderRefund.Status.CLOSED);
                    refund.setFinishedAt(Instant.now());
                    refunds.saveAndFlush(refund);
                }
                default -> refunds.saveAndFlush(refund);
            }
        });
    }

    /** 微信未受理的退款标记失败，释放可退额度占用。 */
    private void markRefundFailed(String refundNo) {
        tx.executeWithoutResult(status -> refunds.lockByRefundNo(refundNo).ifPresent(refund -> {
            if (refund.getStatus() == ShopOrderRefund.Status.PROCESSING) {
                refund.setStatus(ShopOrderRefund.Status.FAILED);
                refund.setFinishedAt(Instant.now());
                refund.setUpdatedAt(Instant.now());
                refunds.saveAndFlush(refund);
            }
        }));
    }

    /** 剩余可退 = 实付 - 已成功退款 - 退款中/异常占用。 */
    private BigDecimal refundableAmount(ShopOrder order) {
        BigDecimal occupied = refunds.findAllByOrderIdOrderByCreatedAtDesc(order.getId()).stream()
                .filter(item -> item.getStatus() == ShopOrderRefund.Status.PROCESSING
                        || item.getStatus() == ShopOrderRefund.Status.ABNORMAL)
                .map(ShopOrderRefund::getAmount)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal left = order.getTotalAmount().subtract(order.getRefundedAmount()).subtract(occupied);
        return left.compareTo(BigDecimal.ZERO) < 0 ? BigDecimal.ZERO.setScale(2) : left.setScale(2, RoundingMode.HALF_UP);
    }

    /** 按累计退款比例扣回赠送积分（全额退扣全部），流水记录，余额可为负（欠积分）。 */
    private void clawBackPoints(ShopOrder order, BigDecimal cumulativeRefunded) {
        int awarded = order.getPointsAwarded() == null ? 0 : order.getPointsAwarded();
        if (awarded <= 0) return;
        int target = BigDecimal.valueOf(awarded).multiply(cumulativeRefunded)
                .divide(order.getTotalAmount(), 0, RoundingMode.FLOOR).intValue();
        int already = order.getPointsClawedBack() == null ? 0 : order.getPointsClawedBack();
        int delta = Math.min(target, awarded) - already;
        if (delta <= 0) return;
        order.setPointsClawedBack(already + delta);
        PointAccount account = accounts.lock(order.getUserId()).orElseGet(() -> {
            PointAccount created = new PointAccount();
            created.setUserId(order.getUserId());
            created.setBalance(0);
            created.setUpdatedAt(Instant.now());
            return accounts.saveAndFlush(created);
        });
        int balanceAfter = account.getBalance() - delta;
        account.setBalance(balanceAfter);
        account.setUpdatedAt(Instant.now());
        accounts.saveAndFlush(account);
        PointLedger entry = new PointLedger();
        entry.setUserId(order.getUserId());
        entry.setDelta(-delta);
        entry.setBalanceAfter(balanceAfter);
        entry.setReason("订单 " + order.getOrderNo() + " 退款扣回积分");
        entry.setOperatorId(order.getUserId());
        entry.setCreatedAt(Instant.now());
        ledger.save(entry);
    }

    /** 生成退款单号 SR + 时间戳 + 随机数，库内唯一。 */
    private String refundNo() {
        for (int attempt = 0; attempt < 8; attempt++) {
            String candidate = "SR" + System.currentTimeMillis()
                    + ThreadLocalRandom.current().nextInt(1000, 10000);
            if (!refunds.existsByRefundNo(candidate)) return candidate;
        }
        throw conflict("CODE_EXHAUSTED", "暂时无法生成退款单号，请重试");
    }

    /** 元转分。 */
    private int fen(BigDecimal amount) {
        return amount.movePointRight(2).setScale(0, RoundingMode.HALF_UP).intValueExact();
    }

    /** 已支付订单确保有核销码（支付确认时生成；历史已支付订单在读取时兜底补生成），幂等不重复生成。 */
    private void ensureVerifyCode(ShopOrder order) {
        if ((order.getStatus() == ShopOrder.Status.PAID || order.getStatus() == ShopOrder.Status.PARTIALLY_REFUNDED)
                && !StringUtils.hasText(order.getVerifyCode())) {
            order.setVerifyCode(generateVerifyCode());
        }
    }

    /** 生成 8 位核销码：大写字母+数字（去掉易混淆的 0/O/1/I/L），安全随机、库内唯一。 */
    private String generateVerifyCode() {
        String alphabet = "ABCDEFGHJKMNPQRSTUVWXYZ23456789";
        SecureRandom random = new SecureRandom();
        for (int attempt = 0; attempt < 16; attempt++) {
            StringBuilder value = new StringBuilder(8);
            for (int i = 0; i < 8; i++) value.append(alphabet.charAt(random.nextInt(alphabet.length())));
            String candidate = value.toString();
            if (!orders.existsByVerifyCode(candidate)) return candidate;
        }
        throw conflict("CODE_EXHAUSTED", "暂时无法生成核销码，请重试");
    }

    /** 核销码入参规范化：去空格、转大写，空码直接报不存在。 */
    private String normalizeVerifyCode(String code) {
        if (!StringUtils.hasText(code)) {
            throw missing("VERIFY_CODE_NOT_FOUND", "核销码不存在，请核对后重试");
        }
        return code.trim().toUpperCase();
    }

    private void applyPayment(ShopOrder order, PaymentGateway.Payment payment) {
        if (!Objects.equals(order.getOrderNo(), payment.orderNo())
                || amountFen(order) != payment.amountFen()
                || !"CNY".equals(payment.currency())
                || !wechatProperties.getAppId().equals(payment.appId())
                || !wechatProperties.getMerchantId().equals(payment.merchantId())
                || payment.transactionId() == null || payment.paidAt() == null) {
            throw invalid("PAYMENT_MISMATCH", "支付通知与订单不匹配");
        }
        if (order.getTransactionId() != null) {
            if (!order.getTransactionId().equals(payment.transactionId())) {
                throw conflict("PAYMENT_MISMATCH", "支付交易号不匹配");
            }
            return;
        }
        if (order.getStatus() == ShopOrder.Status.CANCELLED) {
            throw conflict("ORDER_CANCELLED", "订单已取消，支付通知无法处理");
        }
        markPaid(order, payment.transactionId(), payment.paidAt());
        orders.saveAndFlush(order);
    }

    private void markPaid(ShopOrder order, String transactionId, Instant paidAt) {
        order.setTransactionId(transactionId);
        order.setPaidAt(paidAt);
        order.setStatus(ShopOrder.Status.PAID);
        ensureVerifyCode(order);
        deductStock(order);
        awardPoints(order);
        audit.record(null, "SYSTEM", "SHOP", "ORDER_PAID", "SHOP_ORDER", order.getId(), order.getOrderNo(), null);
        notifyPaid(order);
    }

    /** 按后台规则赠积分：每消费 1 元赠 N 积分（N 可小数），向下取整；同一订单只赠一次。 */
    private void awardPoints(ShopOrder order) {
        if (order.getPointsAwardedAt() != null) {
            return;
        }
        BigDecimal perYuan = payConfig.pointsPerYuan();
        int points = order.getTotalAmount().multiply(perYuan).setScale(0, RoundingMode.FLOOR).intValue();
        order.setPointsAwarded(points);
        order.setPointsAwardedAt(Instant.now());
        if (points <= 0) {
            return;
        }
        PointAccount account = accounts.lock(order.getUserId()).orElseGet(() -> {
            PointAccount created = new PointAccount();
            created.setUserId(order.getUserId());
            created.setBalance(0);
            created.setUpdatedAt(Instant.now());
            return accounts.saveAndFlush(created);
        });
        int balanceAfter = account.getBalance() + points;
        account.setBalance(balanceAfter);
        account.setUpdatedAt(Instant.now());
        accounts.saveAndFlush(account);
        PointLedger entry = new PointLedger();
        entry.setUserId(order.getUserId());
        entry.setDelta(points);
        entry.setBalanceAfter(balanceAfter);
        entry.setReason("订单 " + order.getOrderNo() + " 支付赠送积分");
        entry.setOperatorId(order.getUserId());
        entry.setCreatedAt(Instant.now());
        ledger.save(entry);
    }

    /** 支付成功通知：买家（下单时已请求订阅授权）+ 已登记的管理员接收人；失败只记状态不阻塞订单。 */
    private void notifyPaid(ShopOrder order) {
        try {
            String templateId = notifyConfigs.findById(NOTIFY_CONFIG_ID)
                    .map(WechatNotifyConfig::getTemplateId).orElse(null);
            if (!StringUtils.hasText(templateId)) {
                order.setNotifyStatus(ShopOrder.NotifyStatus.SKIPPED);
                return;
            }
            // 新模板「订单支付成功通知」字段：character_string1 订单编号 / date2 支付时间 / amount3 订单金额 / thing4 商品名称
            String productNames = String.join("、", readItems(order.getItemsJson()).stream()
                    .map(ShopInquiryDtos.ItemSnapshot::productName).filter(StringUtils::hasText).toList());
            Map<String, String> data = new LinkedHashMap<>();
            data.put("character_string1", truncate(order.getOrderNo(), 32));
            data.put("date2", DATE_FORMAT.format(order.getPaidAt() == null ? Instant.now() : order.getPaidAt()));
            data.put("amount3", order.getTotalAmount().setScale(2, RoundingMode.HALF_UP).toPlainString());
            data.put("thing4", truncate(StringUtils.hasText(productNames) ? productNames : "糖诗甄选商品", 20));
            String page = "pages/shop-order/index?id=" + order.getId();
            boolean anySent = false;
            String buyerOpenId = identities.findByAppIdAndUserId(wechatProperties.getAppId(), order.getUserId())
                    .map(identity -> identity.getOpenId()).orElse(null);
            if (StringUtils.hasText(buyerOpenId) && subscribeClient.send(buyerOpenId, templateId, page, data)) {
                anySent = true;
            }
            for (WechatNotifyReceiver receiver : receivers.findAllByOrderByCreatedAtAsc()) {
                if (subscribeClient.send(receiver.getOpenId(), templateId, page, data)) {
                    anySent = true;
                }
            }
            order.setNotifyStatus(anySent ? ShopOrder.NotifyStatus.SENT : ShopOrder.NotifyStatus.FAILED);
        } catch (Exception e) {
            log.warn("notify paid order {} failed", order.getId(), e);
            order.setNotifyStatus(ShopOrder.NotifyStatus.FAILED);
        }
    }

    /** 支付成功扣库存：按订单快照逐项扣减，同一订单只扣一次；竞态下库存不够时扣到 0 并记录，不阻塞已支付确认。 */
    private void deductStock(ShopOrder order) {
        if (order.getStockDeductedAt() != null) return;
        for (ShopInquiryDtos.ItemSnapshot item : readItems(order.getItemsJson())) {
            if (item.variantId() != null) {
                variants.lock(item.variantId()).ifPresent(variant -> {
                    int next = variant.getStock() - item.quantity();
                    if (next < 0) {
                        log.warn("variant {} stock insufficient on paid order {}, deduct to zero", variant.getId(), order.getOrderNo());
                        next = 0;
                    }
                    variant.setStock(next);
                    variants.save(variant);
                });
            } else {
                products.lock(item.productId()).ifPresent(product -> {
                    int next = product.getStock() - item.quantity();
                    if (next < 0) {
                        log.warn("product {} stock insufficient on paid order {}, deduct to zero", product.getId(), order.getOrderNo());
                        next = 0;
                    }
                    product.setStock(next);
                    products.save(product);
                });
            }
        }
        order.setStockDeductedAt(Instant.now());
    }

    /** 已支付订单被取消时回补库存（与 deductStock 对称，只回补一次）。 */
    private void restoreStock(ShopOrder order) {
        if (order.getStockDeductedAt() == null) return;
        for (ShopInquiryDtos.ItemSnapshot item : readItems(order.getItemsJson())) {
            if (item.variantId() != null) {
                variants.lock(item.variantId()).ifPresent(variant -> {
                    variant.setStock(variant.getStock() + item.quantity());
                    variants.save(variant);
                });
            } else {
                products.lock(item.productId()).ifPresent(product -> {
                    product.setStock(product.getStock() + item.quantity());
                    products.save(product);
                });
            }
        }
        order.setStockDeductedAt(null);
    }

    private ShopOrder lockOwned(long userId, long id) {
        ShopOrder order = orders.lockById(id)
                .filter(item -> !Boolean.TRUE.equals(item.getDeleted()))
                .orElseThrow(() -> missing("ORDER_NOT_FOUND", "订单不存在"));
        if (!order.getUserId().equals(userId)) {
            throw missing("ORDER_NOT_FOUND", "订单不存在");
        }
        return order;
    }

    private int amountFen(ShopOrder order) {
        return order.getTotalAmount().movePointRight(2).setScale(0, RoundingMode.HALF_UP).intValueExact();
    }

    private ShopOrderDtos.OrderResponse present(ShopOrder order) {
        SystemUser user = users.findById(order.getUserId()).orElse(null);
        CustomerProfile profile = profiles.findById(order.getUserId()).orElse(null);
        String mobile = user == null || user.getMobile() == null ? "" : user.getMobile();
        String contactPhone = profile == null || profile.getContactPhone() == null ? "" : profile.getContactPhone();
        String redeemedByName = null;
        if (order.getRedeemedBy() != null) {
            SystemUser operator = users.findById(order.getRedeemedBy()).orElse(null);
            redeemedByName = operator == null ? "管理员"
                    : (StringUtils.hasText(operator.getDisplayName()) ? operator.getDisplayName().trim()
                    : (StringUtils.hasText(operator.getMobile()) ? operator.getMobile() : "管理员"));
        }
        return new ShopOrderDtos.OrderResponse(
                order.getId(), order.getOrderNo(), order.getUserId(),
                customerName(order.getUserId(), user), mobile, contactPhone,
                readItems(order.getItemsJson()), order.getTotalAmount(), order.getItemCount(),
                order.getStatus().name(), order.getTransactionId(), order.getPaidAt(),
                order.getPointsAwarded() == null ? 0 : order.getPointsAwarded(),
                order.getNotifyStatus().name(), order.getCreatedAt(),
                order.getVerifyCode(), order.getRedeemedAt(), redeemedByName,
                order.getRefundedAmount() == null ? BigDecimal.ZERO : order.getRefundedAmount(),
                refundableAmount(order),
                order.getPointsClawedBack() == null ? 0 : order.getPointsClawedBack(),
                refunds.findAllByOrderIdOrderByCreatedAtDesc(order.getId()).stream()
                        .map(this::presentRefund).toList());
    }

    /** 退款记录转响应（操作人名称解析）。 */
    private ShopOrderDtos.RefundResponse presentRefund(ShopOrderRefund refund) {
        SystemUser operator = users.findById(refund.getOperatorId()).orElse(null);
        String operatorName = operator == null ? "管理员"
                : (StringUtils.hasText(operator.getDisplayName()) ? operator.getDisplayName().trim() : "管理员");
        return new ShopOrderDtos.RefundResponse(refund.getId(), refund.getRefundNo(), refund.getAmount(),
                refund.getStatus().name(), refund.getReason(), operatorName,
                refund.getCreatedAt(), refund.getFinishedAt());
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
            throw invalid("CUSTOMER_UNAVAILABLE", "当前账号暂时不能下单");
        }
        return user;
    }

    private String orderNo() {
        ThreadLocalRandom random = ThreadLocalRandom.current();
        for (int attempt = 0; attempt < 8; attempt++) {
            StringBuilder value = new StringBuilder("TS");
            for (int i = 0; i < 10; i++) value.append(random.nextInt(10));
            String candidate = value.toString();
            if (!orders.existsByOrderNo(candidate)) return candidate;
        }
        throw conflict("CODE_EXHAUSTED", "暂时无法生成订单号，请重试");
    }

    private String writeJson(List<ShopInquiryDtos.ItemSnapshot> snapshots) {
        try {
            return mapper.writeValueAsString(snapshots);
        } catch (Exception e) {
            throw new ApiException(HttpStatus.INTERNAL_SERVER_ERROR, "ORDER_SNAPSHOT_FAILED", "订单保存失败，请重试");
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
