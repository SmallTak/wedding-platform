package com.wedding.platform.booking.web;
import com.wedding.platform.booking.application.*;
import com.wedding.platform.booking.payment.PaymentGateway;
import com.wedding.platform.shop.application.ShopOrderService;
import com.wedding.platform.system.account.web.AccountDtos;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import java.util.*;
@RestController @RequestMapping("/api/public")
public class WechatPublicController {
    private final WechatAccountService accounts;
    private final ReservationService reservations;
    private final PaymentGateway gateway;
    private final ShopOrderService shopOrders;
    public WechatPublicController(WechatAccountService accounts,ReservationService reservations,PaymentGateway gateway,ShopOrderService shopOrders) {
        this.accounts=accounts;this.reservations=reservations;this.gateway=gateway;this.shopOrders=shopOrders;
    }
    @PostMapping("/wechat/login") public AccountDtos.LoginResponse login(@Valid @RequestBody ReservationDtos.Login body) {return accounts.login(body.code());}
    @GetMapping("/reservation-settings") public ReservationDtos.Settings settings() {return reservations.settings();}
    @PostMapping("/wechat/payment-notify") public ResponseEntity<Void> payment(@RequestHeader Map<String,String> headers,@RequestBody String body) {
        var payment=gateway.parsePayment(normalize(headers),body);
        if(payment.orderNo()!=null && payment.orderNo().startsWith("TS")) shopOrders.receivePayment(payment);
        else reservations.receivePayment(payment);
        return ResponseEntity.noContent().build();
    }
    @PostMapping("/wechat/refund-notify") public ResponseEntity<Void> refund(@RequestHeader Map<String,String> headers,@RequestBody String body) {
        reservations.receiveRefund(gateway.parseRefund(normalize(headers),body));return ResponseEntity.noContent().build();
    }
    private Map<String,String> normalize(Map<String,String> headers) {Map<String,String> h=new HashMap<>();headers.forEach((k,v)->h.put(k.toLowerCase(Locale.ROOT),v));return h;}
}
