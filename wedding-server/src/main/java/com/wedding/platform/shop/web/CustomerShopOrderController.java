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

/** 客户商城订单接口控制器，提供客户商城订单相关的 HTTP 接口。 */
@RestController
@RequestMapping("/api/customer")
@PreAuthorize("hasRole('CUSTOMER')")
public class CustomerShopOrderController {
    private final ShopOrderService orders;

    /**
     * 构造客户商城订单控制器。
     *
     * @param orders 商城订单服务
     */
    public CustomerShopOrderController(ShopOrderService orders) {
        this.orders = orders;
    }

    /**
     * 创建客户商城订单。
     *
     * @param jwt 登录用户 JWT
     * @param request 创建订单请求参数
     * @return 订单响应
     */
    @PostMapping("/shop/orders")
    @ResponseStatus(HttpStatus.CREATED)
    public ShopOrderDtos.OrderResponse create(
            @AuthenticationPrincipal Jwt jwt,
            @Valid @RequestBody ShopOrderDtos.CreateOrderRequest request
    ) {
        return orders.create(userId(jwt), request);
    }

    /**
     * 查询我的客户商城订单。
     *
     * @param jwt 登录用户 JWT
     * @return 订单响应列表
     */
    @GetMapping("/shop/orders")
    public List<ShopOrderDtos.OrderResponse> mine(@AuthenticationPrincipal Jwt jwt) {
        return orders.listMine(userId(jwt));
    }

    /**
     * 查询客户商城订单详情。
     *
     * @param jwt 登录用户 JWT
     * @param id ID
     * @return 订单响应
     */
    @GetMapping("/shop/orders/{id}")
    public ShopOrderDtos.OrderResponse detail(@AuthenticationPrincipal Jwt jwt, @PathVariable long id) {
        return orders.detail(userId(jwt), id);
    }

    /**
     * 支付客户商城订单。
     *
     * @param jwt 登录用户 JWT
     * @param id ID
     * @return 键值映射结果
     */
    @PostMapping("/shop/orders/{id}/pay")
    public Map<String, String> pay(@AuthenticationPrincipal Jwt jwt, @PathVariable long id) {
        return orders.pay(userId(jwt), id);
    }

    /**
     * 同步客户商城订单。
     *
     * @param jwt 登录用户 JWT
     * @param id ID
     * @return 订单响应
     */
    @PostMapping("/shop/orders/{id}/sync")
    public ShopOrderDtos.OrderResponse sync(@AuthenticationPrincipal Jwt jwt, @PathVariable long id) {
        return orders.sync(userId(jwt), id);
    }

    /**
     * 取消客户商城订单。
     *
     * @param jwt 登录用户 JWT
     * @param id ID
     * @return 订单响应
     */
    @PostMapping("/shop/orders/{id}/cancel")
    public ShopOrderDtos.OrderResponse cancel(@AuthenticationPrincipal Jwt jwt, @PathVariable long id) {
        return orders.cancel(userId(jwt), id);
    }

    private long userId(Jwt jwt) {
        return Long.parseLong(jwt.getClaimAsString("uid"));
    }
}
