package com.wedding.platform.system.account.web;

import com.wedding.platform.shop.application.BirthdayNotifyService;
import com.wedding.platform.shop.web.ShopDtos;
import com.wedding.platform.system.account.application.AccountService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** 客户管理端接口控制器，提供客户管理端相关的 HTTP 接口。 */
@RestController
@RequestMapping("/api/admin/customers")
@PreAuthorize("hasRole('ADMIN') and hasAuthority('/accounts/customers')")
public class CustomerAdminController {

    private final AccountService accountService;
    private final BirthdayNotifyService birthdayNotify;

    /**
     * 构造客户管理端控制器。
     *
     * @param accountService 账号服务
     * @param birthdayNotify 生日通知
     */
    public CustomerAdminController(AccountService accountService, BirthdayNotifyService birthdayNotify) {
        this.accountService = accountService;
        this.birthdayNotify = birthdayNotify;
    }

    /**
     * 查询客户。
     *
     * @param keyword 搜索关键词
     * @param page 页码（从 0 开始）
     * @param size 每页条数
     * @return 对象
     */
    @GetMapping
    public Object customers(
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) Integer page,
            @RequestParam(required = false) Integer size
    ) {
        if (page == null) return accountService.listCustomers();
        return accountService.listCustomersPaged(keyword, page, size == null ? 20 : size);
    }

    /**
     * 查询生日配置。
     *
     * @return 生日配置响应
     */
    @GetMapping("/birthday-config")
    public ShopDtos.BirthdayConfigResponse birthdayConfig() {
        return birthdayNotify.config();
    }

    @org.springframework.web.bind.annotation.PutMapping("/birthday-config")
    /**
     * 更新生日配置。
     *
     * @param jwt 登录用户 JWT
     * @param request 生日配置请求参数
     * @param servletRequest servlet请求
     * @return 生日配置响应
     */
    public ShopDtos.BirthdayConfigResponse updateBirthdayConfig(
            @AuthenticationPrincipal Jwt jwt,
            @Valid @RequestBody ShopDtos.BirthdayConfigRequest request,
            HttpServletRequest servletRequest
    ) {
        return birthdayNotify.updateConfig(AuthController.userId(jwt), request, clientIp(servletRequest));
    }

    /**
     * 发送生日Blessing。
     *
     * @param jwt 登录用户 JWT
     * @param customerId 客户ID
     * @param servletRequest servlet请求
     * @return 生日发送响应
     */
    @PostMapping("/{customerId}/birthday-blessing")
    public ShopDtos.BirthdaySendResponse sendBirthdayBlessing(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable Long customerId,
            HttpServletRequest servletRequest
    ) {
        return birthdayNotify.sendBlessing(AuthController.userId(jwt), customerId, clientIp(servletRequest));
    }

    /**
     * 更新状态。
     *
     * @param jwt 登录用户 JWT
     * @param customerId 客户ID
     * @param request 更新账号状态请求参数
     * @param servletRequest servlet请求
     * @return 账号响应
     */
    @PatchMapping("/{customerId}/status")
    public AccountDtos.AccountResponse updateStatus(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable Long customerId,
            @Valid @RequestBody AccountDtos.UpdateAccountStatusRequest request,
            HttpServletRequest servletRequest
    ) {
        return accountService.updateCustomerStatus(
                AuthController.userId(jwt), customerId, request.status(), clientIp(servletRequest));
    }

    /**
     * 重置密码。
     *
     * @param jwt 登录用户 JWT
     * @param customerId 客户ID
     * @param request 已重置密码请求参数
     * @param servletRequest servlet请求
     * @return 账号响应
     */
    @PostMapping("/{customerId}/reset-password")
    public AccountDtos.AccountResponse resetPassword(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable Long customerId,
            @Valid @RequestBody AccountDtos.ResetPasswordRequest request,
            HttpServletRequest servletRequest
    ) {
        return accountService.resetCustomerPassword(
                AuthController.userId(jwt), customerId, request.initialPassword(), clientIp(servletRequest));
    }

    private String clientIp(HttpServletRequest request) {
        String forwarded = request.getHeader("X-Forwarded-For");
        return forwarded == null || forwarded.isBlank()
                ? request.getRemoteAddr()
                : forwarded.split(",")[0].trim();
    }
}
