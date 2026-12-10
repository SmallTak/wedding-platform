package com.wedding.platform.booking.payment;
import java.time.Instant;
import java.util.Map;
/** 支付网关，封装支付的外部调用。 */
public interface PaymentGateway {
    /**
     * 判断是否就绪。
     *
     * @return 是否成功
     */
    boolean ready();
    /**
     * 预支付下单支付。
     *
     * @param orderNo 订单编号
     * @param description 描述
     * @param amountFen 金额（分）
     * @param openId 微信 OpenID
     * @param expiresAt 过期时间
     * @return 键值映射结果
     */
    Map<String, String> prepay(String orderNo, String description, int amountFen, String openId, Instant expiresAt);
    /**
     * 查询支付。
     *
     * @param orderNo 订单编号
     * @return 支付
     */
    Payment query(String orderNo);
    /**
     * 关闭支付。
     *
     * @param orderNo 订单编号
     */
    void close(String orderNo);
    /**
     * 申请支付退款。
     *
     * @param orderNo 订单编号
     * @param refundNo 退款单号
     * @param amountFen 本次退款金额（分）
     * @param totalFen 订单实付总金额（分，部分退款时与退款金额不同）
     * @param reason 原因说明
     * @return 退款
     */
    Refund refund(String orderNo, String refundNo, int amountFen, int totalFen, String reason);
    /**
     * 查询退款。
     *
     * @param refundNo 退款单号
     * @return 退款
     */
    Refund queryRefund(String refundNo);
    /**
     * 解析支付。
     *
     * @param headers 请求头
     * @param body 字符串
     * @return 支付
     */
    Payment parsePayment(Map<String,String> headers, String body);
    /**
     * 解析退款。
     *
     * @param headers 请求头
     * @param body 字符串
     * @return 退款
     */
    Refund parseRefund(Map<String,String> headers, String body);
    /**
     * 支付记录。
     *
     * @param orderNo 订单编号
     * @param transactionId 微信交易号
     * @param state 状态
     * @param amountFen 金额（分）
     * @param currency 币种
     * @param appId 应用ID
     * @param merchantId 商户号
     * @param openId 微信 OpenID
     * @param paidAt 支付时间
     */
    record Payment(String orderNo, String transactionId, String state, int amountFen, String currency,
                   String appId, String merchantId, String openId, Instant paidAt) { }
    /**
     * 退款记录。
     *
     * @param orderNo 订单编号
     * @param refundNo 退款单号
     * @param state 状态
     * @param amountFen 金额（分）
     * @param totalFen 总金额（分）
     * @param currency 币种
     * @param merchantId 商户号
     */
    record Refund(String orderNo, String refundNo, String state, int amountFen, int totalFen, String currency, String merchantId) { }
}
