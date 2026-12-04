package com.wedding.platform.shop.web;

import com.wedding.platform.shop.application.ShopOrderService;
import com.wedding.platform.shop.application.ShopPayConfigService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

@RestController
@PreAuthorize("hasRole('ADMIN') and hasAuthority('/shop/products')")
public class AdminShopOrderController {
    private final ShopOrderService orders;
    private final ShopPayConfigService payConfig;

    public AdminShopOrderController(ShopOrderService orders, ShopPayConfigService payConfig) {
        this.orders = orders;
        this.payConfig = payConfig;
    }

    @GetMapping("/api/admin/shop/orders")
    public Object list(
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) Integer page,
            @RequestParam(required = false) Integer size
    ) {
        if (page == null) return orders.listAll();
        return orders.listPaged(keyword, status, page, size == null ? 20 : size);
    }

    @PutMapping("/api/admin/shop/orders/{id}/status")
    public ShopOrderDtos.OrderResponse status(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable long id,
            @Valid @RequestBody ShopOrderDtos.OrderStatusRequest request,
            HttpServletRequest servletRequest
    ) {
        return orders.updateStatus(userId(jwt), id, request.status(), clientIp(servletRequest));
    }

    @PostMapping("/api/admin/shop/orders/{id}/mark-paid")
    public ShopOrderDtos.OrderResponse markPaid(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable long id,
            HttpServletRequest servletRequest
    ) {
        return orders.adminMarkPaid(userId(jwt), id, clientIp(servletRequest));
    }

    @GetMapping("/api/admin/shop/pay-config")
    public ShopOrderDtos.PayConfigResponse payConfig() {
        return payConfig.config();
    }

    @PutMapping("/api/admin/shop/pay-config")
    public ShopOrderDtos.PayConfigResponse updatePayConfig(
            @AuthenticationPrincipal Jwt jwt,
            @Valid @RequestBody ShopOrderDtos.PayConfigRequest request,
            HttpServletRequest servletRequest
    ) {
        return payConfig.update(userId(jwt), request, clientIp(servletRequest));
    }

    @PutMapping("/api/admin/shop/points-rule")
    public ShopOrderDtos.PayConfigResponse updatePointsRule(
            @AuthenticationPrincipal Jwt jwt,
            @Valid @RequestBody ShopOrderDtos.PointsRuleRequest request,
            HttpServletRequest servletRequest
    ) {
        return payConfig.updatePointsRule(userId(jwt), request.pointsPerYuan(), clientIp(servletRequest));
    }

    @PostMapping("/api/admin/shop/pay-config/key")
    public ShopOrderDtos.PayConfigResponse uploadKey(
            @AuthenticationPrincipal Jwt jwt,
            @RequestParam("kind") String kind,
            @RequestParam("file") MultipartFile file,
            HttpServletRequest servletRequest
    ) {
        return payConfig.uploadKey(userId(jwt), kind, file, clientIp(servletRequest));
    }

    private long userId(Jwt jwt) {
        return Long.parseLong(jwt.getClaimAsString("uid"));
    }

    private String clientIp(HttpServletRequest request) {
        String forwarded = request.getHeader("X-Forwarded-For");
        return forwarded == null || forwarded.isBlank() ? request.getRemoteAddr() : forwarded.split(",")[0].trim();
    }
}
