package com.wedding.platform.system.account.web;

import com.wedding.platform.system.account.application.AccountService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** 创作者管理端接口控制器，提供创作者管理端相关的 HTTP 接口。 */
@RestController
@RequestMapping("/api/admin")
@PreAuthorize("hasAuthority('/accounts/creators')")
public class CreatorAdminController {

    private final AccountService accountService;

    /**
     * 构造创作者管理端控制器。
     *
     * @param accountService 账号服务
     */
    public CreatorAdminController(AccountService accountService) {
        this.accountService = accountService;
    }

    /**
     * 查询创作者。
     *
     * @param keyword 搜索关键词
     * @param page 页码（从 0 开始）
     * @param size 每页条数
     * @return 对象
     */
    @GetMapping("/creators")
    public Object creators(
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) Integer page,
            @RequestParam(required = false) Integer size
    ) {
        if (page == null) return accountService.listCreators();
        return accountService.listCreatorsPaged(keyword, page, size == null ? 20 : size);
    }

    /**
     * 创建创作者。
     *
     * @param jwt 登录用户 JWT
     * @param request 创建创作者请求参数
     * @param servletRequest servlet请求
     * @return 账号响应
     */
    @PostMapping("/creators")
    @ResponseStatus(HttpStatus.CREATED)
    public AccountDtos.AccountResponse createCreator(
            @AuthenticationPrincipal Jwt jwt,
            @Valid @RequestBody AccountDtos.CreateCreatorRequest request,
            HttpServletRequest servletRequest
    ) {
        return accountService.createCreator(AuthController.userId(jwt), request, clientIp(servletRequest));
    }

    /**
     * 更新状态。
     *
     * @param jwt 登录用户 JWT
     * @param creatorId 创作者ID
     * @param request 更新账号状态请求参数
     * @param servletRequest servlet请求
     * @return 账号响应
     */
    @PatchMapping("/creators/{creatorId}/status")
    public AccountDtos.AccountResponse updateStatus(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable Long creatorId,
            @Valid @RequestBody AccountDtos.UpdateAccountStatusRequest request,
            HttpServletRequest servletRequest
    ) {
        return accountService.updateCreatorStatus(AuthController.userId(jwt), creatorId, request.status(), clientIp(servletRequest));
    }

    /**
     * 更新专业角色。
     *
     * @param jwt 登录用户 JWT
     * @param creatorId 创作者ID
     * @param request 更新创作者角色请求参数
     * @param servletRequest servlet请求
     * @return 账号响应
     */
    @PutMapping("/creators/{creatorId}/professional-roles")
    public AccountDtos.AccountResponse updateProfessionalRoles(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable Long creatorId,
            @Valid @RequestBody AccountDtos.UpdateCreatorRolesRequest request,
            HttpServletRequest servletRequest
    ) {
        return accountService.updateCreatorRoles(AuthController.userId(jwt), creatorId, request, clientIp(servletRequest));
    }

    /**
     * 重置密码。
     *
     * @param jwt 登录用户 JWT
     * @param creatorId 创作者ID
     * @param request 已重置密码请求参数
     * @param servletRequest servlet请求
     * @return 账号响应
     */
    @PostMapping("/creators/{creatorId}/reset-password")
    public AccountDtos.AccountResponse resetPassword(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable Long creatorId,
            @Valid @RequestBody AccountDtos.ResetPasswordRequest request,
            HttpServletRequest servletRequest
    ) {
        return accountService.resetCreatorPassword(AuthController.userId(jwt), creatorId, request.initialPassword(), clientIp(servletRequest));
    }

    /**
     * 删除创作者。
     *
     * @param jwt 登录用户 JWT
     * @param creatorId 创作者ID
     * @param version 版本号
     * @param servletRequest servlet请求
     */
    @DeleteMapping("/creators/{creatorId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteCreator(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable Long creatorId,
            @RequestParam Long version,
            HttpServletRequest servletRequest
    ) {
        accountService.deleteCreator(AuthController.userId(jwt), creatorId, version, clientIp(servletRequest));
    }

    /**
     * 查询专业角色。
     *
     * @return 专业角色响应列表
     */
    @GetMapping("/professional-roles")
    public List<AccountDtos.ProfessionalRoleResponse> professionalRoles() {
        return accountService.listProfessionalRoles();
    }

    private String clientIp(HttpServletRequest request) {
        String forwarded = request.getHeader("X-Forwarded-For");
        return forwarded == null || forwarded.isBlank() ? request.getRemoteAddr() : forwarded.split(",")[0].trim();
    }
}
