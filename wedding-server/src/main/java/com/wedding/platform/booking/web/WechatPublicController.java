package com.wedding.platform.booking.web;
import com.wedding.platform.booking.application.*;
import com.wedding.platform.booking.payment.PaymentGateway;
import com.wedding.platform.shop.application.ShopOrderService;
import com.wedding.platform.system.account.web.AccountDtos;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import java.util.*;
/** 微信公开接口控制器，提供微信公开相关的 HTTP 接口。 */
@RestController @RequestMapping("/api/public")
public class WechatPublicController {
    private final WechatAccountService accounts;
    private final ReservationService reservations;
    private final PaymentGateway gateway;
    private final ShopOrderService shopOrders;
    /**
     * 构造微信公开控制器。
     *
     * @param accounts 账号
     * @param reservations 预约
     * @param gateway 支付网关
     * @param shopOrders 商城订单
     */
    public WechatPublicController(WechatAccountService accounts,ReservationService reservations,PaymentGateway gateway,ShopOrderService shopOrders) {
        this.accounts=accounts;this.reservations=reservations;this.gateway=gateway;this.shopOrders=shopOrders;
    }
    /**
     * 登录。
     *
     * @param body 请求体
     * @return 登录响应
     */
    @PostMapping("/wechat/login") public AccountDtos.LoginResponse login(@Valid @RequestBody ReservationDtos.Login body) {return accounts.login(body.code());}
    /**
     * 获取微信公开设置。
     *
     * @return 设置
     */
    @GetMapping("/reservation-settings") public ReservationDtos.Settings settings() {return reservations.settings();}
    /**
     * 发起微信公开支付。
     *
     * @param headers 请求头
     * @param body 字符串
     * @return Void响应
     */
    @PostMapping("/wechat/payment-notify") public ResponseEntity<Void> payment(@RequestHeader Map<String,String> headers,@RequestBody String body) {
        var payment=gateway.parsePayment(normalize(headers),body);
        if(payment.orderNo()!=null && payment.orderNo().startsWith("TS")) shopOrders.receivePayment(payment);
        else reservations.receivePayment(payment);
        return ResponseEntity.noContent().build();
    }
    /**
     * 申请微信公开退款。
     *
     * @param headers 请求头
     * @param body 字符串
     * @return Void响应
     */
    @PostMapping("/wechat/refund-notify") public ResponseEntity<Void> refund(@RequestHeader Map<String,String> headers,@RequestBody String body) {
        var refund=gateway.parseRefund(normalize(headers),body);
        if(refund.orderNo()!=null && refund.orderNo().startsWith("TS")) shopOrders.receiveRefund(refund);
        else reservations.receiveRefund(refund);
        return ResponseEntity.noContent().build();
    }
    private Map<String,String> normalize(Map<String,String> headers) {Map<String,String> h=new HashMap<>();headers.forEach((k,v)->h.put(k.toLowerCase(Locale.ROOT),v));return h;}
}
