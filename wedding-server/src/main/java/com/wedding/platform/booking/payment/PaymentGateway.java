package com.wedding.platform.booking.payment;
import java.time.Instant;
import java.util.Map;
public interface PaymentGateway {
    boolean ready();
    Map<String, String> prepay(String orderNo, String description, int amountFen, String openId, Instant expiresAt);
    Payment query(String orderNo);
    void close(String orderNo);
    Refund refund(String orderNo, String refundNo, int amountFen, String reason);
    Refund queryRefund(String refundNo);
    Payment parsePayment(Map<String,String> headers, String body);
    Refund parseRefund(Map<String,String> headers, String body);
    record Payment(String orderNo, String transactionId, String state, int amountFen, String currency,
                   String appId, String merchantId, String openId, Instant paidAt) { }
    record Refund(String orderNo, String refundNo, String state, int amountFen, int totalFen, String currency, String merchantId) { }
}
