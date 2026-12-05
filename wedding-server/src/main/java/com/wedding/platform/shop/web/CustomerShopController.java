package com.wedding.platform.shop.web;

import com.wedding.platform.shop.application.ShopService;
import jakarta.servlet.http.HttpServletRequest;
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

/** 客户商城接口控制器，提供客户商城相关的 HTTP 接口。 */
@RestController
@RequestMapping("/api/customer")
@PreAuthorize("hasRole('CUSTOMER')")
public class CustomerShopController {
    private final ShopService shop;

    /**
     * 构造客户商城控制器。
     *
     * @param shop 商城
     */
    public CustomerShopController(ShopService shop) {
        this.shop = shop;
    }

    /**
     * 查询积分。
     *
     * @param jwt 登录用户 JWT
     * @return 余额响应
     */
    @GetMapping("/points")
    public ShopDtos.BalanceResponse points(@AuthenticationPrincipal Jwt jwt) {
        return shop.balance(userId(jwt));
    }

    /**
     * 查询流水。
     *
     * @param jwt 登录用户 JWT
     * @return 流水Entry列表
     */
    @GetMapping("/points/ledger")
    public List<ShopDtos.LedgerEntry> ledger(@AuthenticationPrincipal Jwt jwt) {
        return shop.ledger(userId(jwt));
    }

    /**
     * 兑换客户商城。
     *
     * @param jwt 登录用户 JWT
     * @param request 兑换请求参数
     * @return 兑换响应
     */
    @PostMapping("/shop/redemptions")
    @ResponseStatus(HttpStatus.CREATED)
    public ShopDtos.RedemptionResponse redeem(
            @AuthenticationPrincipal Jwt jwt,
            @Valid @RequestBody ShopDtos.RedeemRequest request
    ) {
        return shop.redeem(userId(jwt), request.productId());
    }

    /**
     * 客户商城相关操作。
     *
     * @param jwt 登录用户 JWT
     * @return 兑换响应列表
     */
    @GetMapping("/shop/redemptions")
    public List<ShopDtos.RedemptionResponse> redemptions(@AuthenticationPrincipal Jwt jwt) {
        return shop.listForUser(userId(jwt));
    }

    /**
     * 取消客户商城。
     *
     * @param jwt 登录用户 JWT
     * @param id ID
     * @param request HTTP 请求
     * @return 兑换响应
     */
    @PostMapping("/shop/redemptions/{id}/cancel")
    public ShopDtos.RedemptionResponse cancel(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable long id,
            HttpServletRequest request
    ) {
        return shop.cancel(userId(jwt), id, true, clientIp(request));
    }

    private long userId(Jwt jwt) {
        return Long.parseLong(jwt.getClaimAsString("uid"));
    }

    private String clientIp(HttpServletRequest request) {
        String forwarded = request.getHeader("X-Forwarded-For");
        return forwarded == null || forwarded.isBlank() ? request.getRemoteAddr() : forwarded.split(",")[0].trim();
    }
}
