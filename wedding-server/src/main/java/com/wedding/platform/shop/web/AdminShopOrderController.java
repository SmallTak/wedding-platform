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

/** 管理端商城订单接口控制器，提供管理端商城订单相关的 HTTP 接口。 */
@RestController
@PreAuthorize("hasRole('ADMIN') and hasAuthority('/shop/products')")
public class AdminShopOrderController {
    private final ShopOrderService orders;
    private final ShopPayConfigService payConfig;

    /**
     * 构造管理端商城订单控制器。
     *
     * @param orders 商城订单服务
     * @param payConfig 支付配置
     */
    public AdminShopOrderController(ShopOrderService orders, ShopPayConfigService payConfig) {
        this.orders = orders;
        this.payConfig = payConfig;
    }

    /**
     * 分页查询管理端商城订单列表。
     *
     * @param keyword 搜索关键词
     * @param status 状态
     * @param page 页码（从 0 开始）
     * @param size 每页条数
     * @return 对象
     */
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

    /**
     * 查询状态。
     *
     * @param jwt 登录用户 JWT
     * @param id ID
     * @param request 订单状态请求参数
     * @param servletRequest servlet请求
     * @return 订单响应
     */
    @PutMapping("/api/admin/shop/orders/{id}/status")
    public ShopOrderDtos.OrderResponse status(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable long id,
            @Valid @RequestBody ShopOrderDtos.OrderStatusRequest request,
            HttpServletRequest servletRequest
    ) {
        return orders.updateStatus(userId(jwt), id, request.status(), clientIp(servletRequest));
    }

    /**
     * 标记已支付。
     *
     * @param jwt 登录用户 JWT
     * @param id ID
     * @param servletRequest servlet请求
     * @return 订单响应
     */
    @PostMapping("/api/admin/shop/orders/{id}/mark-paid")
    public ShopOrderDtos.OrderResponse markPaid(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable long id,
            HttpServletRequest servletRequest
    ) {
        return orders.adminMarkPaid(userId(jwt), id, clientIp(servletRequest));
    }

    /**
     * 按核销码查询订单（核销前核对商品、金额、买家与状态）。
     *
     * @param code 核销码
     * @return 订单响应
     */
    @GetMapping("/api/admin/shop/orders/verify/{code}")
    public ShopOrderDtos.OrderResponse verifyLookup(@PathVariable String code) {
        return orders.verifyLookup(code);
    }

    /**
     * 确认核销：订单变已核销并记录核销时间与管理员，已核销的码拦截重复核销。
     *
     * @param jwt 登录用户 JWT
     * @param request 核销码请求参数
     * @param servletRequest servlet请求
     * @return 订单响应
     */
    @PostMapping("/api/admin/shop/orders/verify")
    public ShopOrderDtos.OrderResponse redeem(
            @AuthenticationPrincipal Jwt jwt,
            @Valid @RequestBody ShopOrderDtos.VerifyCodeRequest request,
            HttpServletRequest servletRequest
    ) {
        return orders.redeem(userId(jwt), request.code(), clientIp(servletRequest));
    }

    /**
     * 发起退款（支持部分/多次退款，金额与状态由服务端状态机校验）。
     *
     * @param jwt 登录用户 JWT
     * @param id 订单ID
     * @param request 退款请求（金额/原因/幂等键）
     * @param servletRequest servlet请求
     * @return 更新后的订单（含退款记录）
     */
    @PostMapping("/api/admin/shop/orders/{id}/refunds")
    public ShopOrderDtos.OrderResponse refund(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable long id,
            @Valid @RequestBody ShopOrderDtos.RefundRequest request,
            HttpServletRequest servletRequest
    ) {
        return orders.refund(userId(jwt), id, request, clientIp(servletRequest));
    }

    /**
     * 对账一笔退款中记录（查微信退款状态更新订单）。
     *
     * @param jwt 登录用户 JWT
     * @param id 订单ID
     * @param refundId 退款记录ID
     * @return 更新后的订单（含退款记录）
     */
    @PostMapping("/api/admin/shop/orders/{id}/refunds/{refundId}/sync")
    public ShopOrderDtos.OrderResponse syncRefund(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable long id,
            @PathVariable long refundId
    ) {
        return orders.syncRefund(userId(jwt), id, refundId);
    }

    /**
     * 支付配置。
     *
     * @return 支付配置响应
     */
    @GetMapping("/api/admin/shop/pay-config")
    public ShopOrderDtos.PayConfigResponse payConfig() {
        return payConfig.config();
    }

    /**
     * 更新支付配置。
     *
     * @param jwt 登录用户 JWT
     * @param request 支付配置请求参数
     * @param servletRequest servlet请求
     * @return 支付配置响应
     */
    @PutMapping("/api/admin/shop/pay-config")
    public ShopOrderDtos.PayConfigResponse updatePayConfig(
            @AuthenticationPrincipal Jwt jwt,
            @Valid @RequestBody ShopOrderDtos.PayConfigRequest request,
            HttpServletRequest servletRequest
    ) {
        return payConfig.update(userId(jwt), request, clientIp(servletRequest));
    }

    /**
     * 更新积分规则。
     *
     * @param jwt 登录用户 JWT
     * @param request 积分规则请求参数
     * @param servletRequest servlet请求
     * @return 支付配置响应
     */
    @PutMapping("/api/admin/shop/points-rule")
    public ShopOrderDtos.PayConfigResponse updatePointsRule(
            @AuthenticationPrincipal Jwt jwt,
            @Valid @RequestBody ShopOrderDtos.PointsRuleRequest request,
            HttpServletRequest servletRequest
    ) {
        return payConfig.updatePointsRule(userId(jwt), request.pointsPerYuan(), clientIp(servletRequest));
    }

    /**
     * 更新生日积分。
     *
     * @param jwt 登录用户 JWT
     * @param request 生日积分请求参数
     * @param servletRequest servlet请求
     * @return 支付配置响应
     */
    @PutMapping("/api/admin/shop/birthday-points")
    public ShopOrderDtos.PayConfigResponse updateBirthdayPoints(
            @AuthenticationPrincipal Jwt jwt,
            @Valid @RequestBody ShopOrderDtos.BirthdayPointsRequest request,
            HttpServletRequest servletRequest
    ) {
        return payConfig.updateBirthdayPoints(userId(jwt), request.birthdayPoints(), clientIp(servletRequest));
    }

    /**
     * 上传键。
     *
     * @param jwt 登录用户 JWT
     * @param kind 种类
     * @param file 文件
     * @param servletRequest servlet请求
     * @return 支付配置响应
     */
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
