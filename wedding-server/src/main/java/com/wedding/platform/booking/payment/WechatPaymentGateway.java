package com.wedding.platform.booking.payment;
import com.wechat.pay.java.core.RSAPublicKeyConfig;
import com.wechat.pay.java.core.exception.ServiceException;
import com.wechat.pay.java.core.notification.*;
import com.wechat.pay.java.service.payments.jsapi.JsapiServiceExtension;
import com.wechat.pay.java.service.payments.jsapi.model.*;
import com.wechat.pay.java.service.payments.model.Transaction;
import com.wechat.pay.java.service.refund.RefundService;
import com.wechat.pay.java.service.refund.model.*;
import com.wedding.platform.platform.web.ApiException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import java.nio.file.*;
import java.time.*;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.*;
import java.util.function.Supplier;

/** 微信支付网关，封装微信支付的外部调用。 */
@Component
public class WechatPaymentGateway implements PaymentGateway {
    private static final Logger log = LoggerFactory.getLogger(WechatPaymentGateway.class);
    // 微信 time_expire 只认 RFC3339 秒级格式（如 2026-12-04T14:30:00+08:00），带小数秒会被 PARAM_ERROR 拒单
    private static final DateTimeFormatter TIME_EXPIRE_FORMAT = DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ssXXX");
    private final WechatProperties properties;
    private volatile Clients clients;
    /**
     * 构造微信支付网关。
     *
     * @param properties 微信配置属性
     */
    public WechatPaymentGateway(WechatProperties properties) { this.properties = properties; }
    /** 配置变更后调用：丢弃已建客户端，下次使用时按新配置重建。 */
    public synchronized void reload() { clients = null; }
    /**
     * 判断是否就绪。
     *
     * @return 是否成功
     */
    public boolean ready() {
        if (!properties.isPayEnabled()) return false;
        return List.of(properties.getAppId(), properties.getMerchantId(), properties.getMerchantSerialNumber(),
            properties.getPrivateKeyPath(), properties.getPublicKeyPath(), properties.getPublicKeyId(),
            properties.getApiV3Key(), properties.getNotifyBaseUrl()).stream().noneMatch(String::isBlank)
            && properties.getApiV3Key().getBytes(java.nio.charset.StandardCharsets.UTF_8).length == 32
            && properties.getNotifyBaseUrl().startsWith("https://")
            && Files.isReadable(Path.of(properties.getPrivateKeyPath())) && Files.isReadable(Path.of(properties.getPublicKeyPath()));
    }
    private Clients clients() {
        if (!ready()) throw new ApiException(HttpStatus.SERVICE_UNAVAILABLE, "PAYMENT_UNAVAILABLE", "在线支付尚未开通，请稍后再试");
        if (clients == null) synchronized (this) {
            if (clients == null) {
                var config = new RSAPublicKeyConfig.Builder().merchantId(properties.getMerchantId())
                    .merchantSerialNumber(properties.getMerchantSerialNumber()).privateKeyFromPath(properties.getPrivateKeyPath())
                    .publicKeyFromPath(properties.getPublicKeyPath()).publicKeyId(properties.getPublicKeyId())
                    .apiV3Key(properties.getApiV3Key()).build();
                var notification = new RSAPublicKeyNotificationConfig.Builder().publicKeyFromPath(properties.getPublicKeyPath())
                    .publicKeyId(properties.getPublicKeyId()).apiV3Key(properties.getApiV3Key()).build();
                clients = new Clients(new JsapiServiceExtension.Builder().config(config).build(),
                    new RefundService.Builder().config(config).build(), new NotificationParser(notification));
            }
        }
        return clients;
    }
    /**
     * 预支付下单微信支付。
     *
     * @param no 编号
     * @param description 描述
     * @param fen 金额（分）
     * @param openId 微信 OpenID
     * @param expiry 过期时间
     * @return 键值映射结果
     */
    public Map<String,String> prepay(String no, String description, int fen, String openId, Instant expiry) {
        return call(() -> {
            PrepayRequest request = new PrepayRequest();
            request.setAppid(properties.getAppId()); request.setMchid(properties.getMerchantId());
            request.setDescription(description); request.setOutTradeNo(no);
            request.setNotifyUrl(callback("payment"));
            request.setTimeExpire(TIME_EXPIRE_FORMAT.format(expiry.truncatedTo(ChronoUnit.SECONDS).atOffset(ZoneOffset.ofHours(8))));
            var amount = new com.wechat.pay.java.service.payments.jsapi.model.Amount(); amount.setTotal(fen); amount.setCurrency("CNY");
            var payer = new Payer(); payer.setOpenid(openId); request.setAmount(amount); request.setPayer(payer);
            var result = clients().payments().prepayWithRequestPayment(request);
            return Map.of("timeStamp", result.getTimeStamp(), "nonceStr", result.getNonceStr(), "package", result.getPackageVal(),
                "signType", result.getSignType(), "paySign", result.getPaySign());
        });
    }
    /**
     * 查询微信支付。
     *
     * @param no 编号
     * @return 支付
     */
    public Payment query(String no) {
        return call(() -> {
            var request = new QueryOrderByOutTradeNoRequest(); request.setMchid(properties.getMerchantId()); request.setOutTradeNo(no);
            try { return payment(clients().payments().queryOrderByOutTradeNo(request)); }
            catch (ServiceException e) {
                if ("ORDER_NOT_EXIST".equals(e.getErrorCode())) return new Payment(no, null, "NOTPAY", 0, "CNY", null, null, null, null);
                throw e;
            }
        });
    }
    /**
     * 关闭微信支付。
     *
     * @param no 编号
     */
    public void close(String no) {
        call(() -> {
            var request = new CloseOrderRequest(); request.setMchid(properties.getMerchantId()); request.setOutTradeNo(no);
            try { clients().payments().closeOrder(request); }
            catch (ServiceException e) { if (!Set.of("ORDER_NOT_EXIST", "ORDERCLOSED").contains(e.getErrorCode())) throw e; }
            return null;
        });
    }
    /**
     * 申请微信支付退款。
     *
     * @param no 编号
     * @param refundNo 退款单号
     * @param fen 金额（分）
     * @param reason 原因说明
     * @return 退款
     */
    public Refund refund(String no, String refundNo, int fen, int totalFen, String reason) {
        return call(() -> {
            var request = new CreateRequest(); request.setOutTradeNo(no); request.setOutRefundNo(refundNo);
            // Detailed review reasons stay in our audit trail; WeChat's reason field has a smaller limit.
            request.setReason(reason == null || reason.isBlank() ? "客户退款" : reason.trim().substring(0, Math.min(80, reason.trim().length()))); request.setNotifyUrl(callback("refund"));
            var amount = new AmountReq(); amount.setTotal((long) totalFen); amount.setRefund((long) fen); amount.setCurrency("CNY");
            request.setAmount(amount); return refund(clients().refunds().create(request));
        });
    }
    /**
     * 查询退款。
     *
     * @param no 编号
     * @return 退款
     */
    public Refund queryRefund(String no) {
        return call(() -> { var request = new QueryByOutRefundNoRequest(); request.setOutRefundNo(no);
            try { return refund(clients().refunds().queryByOutRefundNo(request)); }
            catch (ServiceException e) {
                if ("RESOURCE_NOT_EXISTS".equals(e.getErrorCode())) return new Refund(null, no, "NOT_FOUND", 0, 0, "CNY", properties.getMerchantId());
                throw e;
            }
        });
    }
    /**
     * 解析支付。
     *
     * @param headers 请求头
     * @param body 字符串
     * @return 支付
     */
    public Payment parsePayment(Map<String,String> headers, String body) {
        return parse(headers, body, () -> payment(clients().parser().parse(params(headers,body), Transaction.class)));
    }
    /**
     * 解析退款。
     *
     * @param headers 请求头
     * @param body 字符串
     * @return 退款
     */
    public Refund parseRefund(Map<String,String> headers, String body) {
        return parse(headers, body, () -> {
            var value = clients().parser().parse(params(headers,body), RefundNotification.class);
            var raw = clients().parser().parse(params(headers,body), Map.class);
            return new Refund(value.getOutTradeNo(), value.getOutRefundNo(), value.getRefundStatus().toString(),
                value.getAmount().getRefund().intValue(), value.getAmount().getTotal().intValue(), value.getAmount().getCurrency(), String.valueOf(raw.get("mchid")));
        });
    }
    private <T> T parse(Map<String,String> headers, String body, Supplier<T> operation) {
        clients();
        try {
            long timestamp = Long.parseLong(headers.getOrDefault("wechatpay-timestamp", "0"));
            if (Math.abs(Instant.now().getEpochSecond()-timestamp)>300 || body.length()>65536) throw new IllegalArgumentException();
            return operation.get();
        } catch (RuntimeException e) { throw new ApiException(HttpStatus.UNAUTHORIZED, "INVALID_PAYMENT_NOTIFICATION", "支付通知校验失败"); }
    }
    private RequestParam params(Map<String,String> h, String body) {
        return new RequestParam.Builder().serialNumber(h.get("wechatpay-serial")).nonce(h.get("wechatpay-nonce"))
            .signature(h.get("wechatpay-signature")).timestamp(h.get("wechatpay-timestamp")).body(body).build();
    }
    private Payment payment(Transaction t) {
        return new Payment(t.getOutTradeNo(), t.getTransactionId(), t.getTradeState().toString(), t.getAmount().getTotal(),
            t.getAmount().getCurrency(), t.getAppid(), t.getMchid(), t.getPayer() == null ? null : t.getPayer().getOpenid(),
            t.getSuccessTime() == null ? null : OffsetDateTime.parse(t.getSuccessTime()).toInstant());
    }
    private Refund refund(com.wechat.pay.java.service.refund.model.Refund r) {
        return new Refund(r.getOutTradeNo(), r.getOutRefundNo(), r.getStatus().toString(),
            r.getAmount().getRefund().intValue(), r.getAmount().getTotal().intValue(), r.getAmount().getCurrency(), properties.getMerchantId());
    }
    private String callback(String kind) { return properties.getNotifyBaseUrl().replaceAll("/+$", "") + "/api/public/wechat/"+kind+"-notify"; }
    private <T> T call(Supplier<T> operation) {
        try { return operation.get(); }
        catch (ApiException e) { throw e; }
        catch (ServiceException e) {
            log.error("WeChat Pay service error: code={}, message={}", e.getErrorCode(), e.getErrorMessage(), e);
            throw new ApiException(HttpStatus.BAD_GATEWAY, "WECHAT_PAYMENT_ERROR", "微信支付暂未确认结果，请稍后刷新订单重试");
        }
        catch (RuntimeException e) {
            log.error("WeChat Pay call failed", e);
            throw new ApiException(HttpStatus.BAD_GATEWAY, "WECHAT_PAYMENT_ERROR", "微信支付暂未确认结果，请稍后刷新订单重试");
        }
    }
    /**
     * Clients记录。
     *
     * @param payments 支付
     * @param refunds 退款服务
     * @param parser 解析器
     */
    private record Clients(JsapiServiceExtension payments, RefundService refunds, NotificationParser parser) { }
}
