package com.wedding.platform.system.account.web;

import com.wedding.platform.system.account.application.AccountService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Auth接口控制器，提供Auth相关的 HTTP 接口。 */
@RestController
@RequestMapping("/api")
public class AuthController {

    private final AccountService accountService;

    /**
     * 构造Auth控制器。
     *
     * @param accountService 账号服务
     */
    public AuthController(AccountService accountService) {
        this.accountService = accountService;
    }

    /**
     * 登录。
     *
     * @param request 登录请求参数
     * @param servletRequest servlet请求
     * @return 登录响应
     */
    @PostMapping("/auth/login")
    public AccountDtos.LoginResponse login(
            @Valid @RequestBody AccountDtos.LoginRequest request,
            HttpServletRequest servletRequest
    ) {
        return accountService.login(request, clientIp(servletRequest));
    }

    /**
     * 注册。
     *
     * @param request 注册客户请求参数
     * @param servletRequest servlet请求
     * @return 登录响应
     */
    @PostMapping("/auth/register")
    public AccountDtos.LoginResponse register(
            @Valid @RequestBody AccountDtos.RegisterCustomerRequest request,
            HttpServletRequest servletRequest
    ) {
        return accountService.registerCustomer(request, clientIp(servletRequest));
    }

    /**
     * 获取当前登录用户。
     *
     * @param jwt 登录用户 JWT
     * @return 账号响应
     */
    @GetMapping("/auth/me")
    public AccountDtos.AccountResponse me(@AuthenticationPrincipal Jwt jwt) {
        return accountService.getCurrentUser(userId(jwt));
    }

    /**
     * 变更密码。
     *
     * @param jwt 登录用户 JWT
     * @param request 变更密码请求参数
     * @return 账号响应
     */
    @PutMapping("/account/password")
    public AccountDtos.AccountResponse changePassword(
            @AuthenticationPrincipal Jwt jwt,
            @Valid @RequestBody AccountDtos.ChangePasswordRequest request
    ) {
        return accountService.changePassword(userId(jwt), request);
    }

    /**
     * 更新资料。
     *
     * @param jwt 登录用户 JWT
     * @param request 更新资料请求参数
     * @return 账号响应
     */
    @PutMapping("/account/profile")
    public AccountDtos.AccountResponse updateProfile(
            @AuthenticationPrincipal Jwt jwt,
            @Valid @RequestBody AccountDtos.UpdateProfileRequest request
    ) {
        return accountService.updateProfile(userId(jwt), request);
    }

    /**
     * 更新客户资料。
     *
     * @param jwt 登录用户 JWT
     * @param request 更新客户资料请求参数
     * @return 账号响应
     */
    @PutMapping("/account/customer-profile")
    public AccountDtos.AccountResponse updateCustomerProfile(
            @AuthenticationPrincipal Jwt jwt,
            @Valid @RequestBody AccountDtos.UpdateCustomerProfileRequest request
    ) {
        return accountService.updateCustomerProfile(userId(jwt), request);
    }

    static Long userId(Jwt jwt) {
        return Long.valueOf(jwt.getClaimAsString("uid"));
    }

    private String clientIp(HttpServletRequest request) {
        String forwarded = request.getHeader("X-Forwarded-For");
        return forwarded == null || forwarded.isBlank() ? request.getRemoteAddr() : forwarded.split(",")[0].trim();
    }
}
