package com.wedding.platform.shop.web;

import com.wedding.platform.shop.application.ShopOrderService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/customer")
@PreAuthorize("hasRole('CUSTOMER')")
public class CustomerShopOrderController {
    private final ShopOrderService orders;

    public CustomerShopOrderController(ShopOrderService orders) {
        this.orders = orders;
    }

    @PostMapping("/shop/orders")
    @ResponseStatus(HttpStatus.CREATED)
    public ShopOrderDtos.OrderResponse create(
            @AuthenticationPrincipal Jwt jwt,
            @Valid @RequestBody ShopOrderDtos.CreateOrderRequest request
    ) {
        return orders.create(userId(jwt), request);
    }

    @GetMapping("/shop/orders")
    public List<ShopOrderDtos.OrderResponse> mine(@AuthenticationPrincipal Jwt jwt) {
        return orders.listMine(userId(jwt));
    }

    @GetMapping("/shop/orders/{id}")
    public ShopOrderDtos.OrderResponse detail(@AuthenticationPrincipal Jwt jwt, @PathVariable long id) {
        return orders.detail(userId(jwt), id);
    }

    @PostMapping("/shop/orders/{id}/pay")
    public Map<String, String> pay(@AuthenticationPrincipal Jwt jwt, @PathVariable long id) {
        return orders.pay(userId(jwt), id);
    }

    @PostMapping("/shop/orders/{id}/sync")
    public ShopOrderDtos.OrderResponse sync(@AuthenticationPrincipal Jwt jwt, @PathVariable long id) {
        return orders.sync(userId(jwt), id);
    }

    @PostMapping("/shop/orders/{id}/cancel")
    public ShopOrderDtos.OrderResponse cancel(@AuthenticationPrincipal Jwt jwt, @PathVariable long id) {
        return orders.cancel(userId(jwt), id);
    }

    private long userId(Jwt jwt) {
        return Long.parseLong(jwt.getClaimAsString("uid"));
    }
}
