package com.wedding.platform.system.account.web;

import com.wedding.platform.platform.web.PageResponse;
import com.wedding.platform.system.account.application.AdminAccountService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** 后台账号与角色管理接口，仅超级管理员可调用。 */
@RestController
@RequestMapping("/api/admin")
// 权限点实时查库：旧令牌缺新权限点时超级管理员刷新即可用，不必重新登录。
@PreAuthorize("hasRole('ADMIN') and (hasAuthority('/accounts/admins') or @permissionRepository.findResourcesByUserId(T(Long).valueOf(authentication.principal.claims['uid'])).contains('/accounts/admins'))")
public class AdminAccountController {

    private final AdminAccountService service;

    /** 构造后台账号管理控制器。 */
    public AdminAccountController(AdminAccountService service) {
        this.service = service;
    }

    /** 分页查询后台账号。 */
    @GetMapping("/accounts")
    public PageResponse<AdminAccountDtos.AdminAccountResponse> listAccounts(
            @RequestParam(required = false) String keyword,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return service.listAccounts(keyword, page, size);
    }

    /** 开通后台账号。 */
    @PostMapping("/accounts")
    @ResponseStatus(HttpStatus.CREATED)
    public AdminAccountDtos.AdminAccountResponse createAccount(@AuthenticationPrincipal Jwt jwt,
            @Valid @RequestBody AdminAccountDtos.CreateAccountRequest request, HttpServletRequest servletRequest) {
        return service.createAccount(AuthController.userId(jwt), request, clientIp(servletRequest));
    }

    /** 编辑后台账号姓名与角色。 */
    @PutMapping("/accounts/{accountId}")
    public AdminAccountDtos.AdminAccountResponse updateAccount(@AuthenticationPrincipal Jwt jwt,
            @PathVariable Long accountId, @Valid @RequestBody AdminAccountDtos.UpdateAccountRequest request,
            HttpServletRequest servletRequest) {
        return service.updateAccount(AuthController.userId(jwt), accountId, request, clientIp(servletRequest));
    }

    /** 启用/停用后台账号。 */
    @PatchMapping("/accounts/{accountId}/status")
    public AdminAccountDtos.AdminAccountResponse updateStatus(@AuthenticationPrincipal Jwt jwt,
            @PathVariable Long accountId, @Valid @RequestBody AccountDtos.UpdateAccountStatusRequest request,
            HttpServletRequest servletRequest) {
        return service.updateStatus(AuthController.userId(jwt), accountId, request.status(), clientIp(servletRequest));
    }

    /** 重置后台账号密码。 */
    @PostMapping("/accounts/{accountId}/reset-password")
    public AdminAccountDtos.AdminAccountResponse resetPassword(@AuthenticationPrincipal Jwt jwt,
            @PathVariable Long accountId, @Valid @RequestBody AccountDtos.ResetPasswordRequest request,
            HttpServletRequest servletRequest) {
        return service.resetPassword(AuthController.userId(jwt), accountId, request.initialPassword(), clientIp(servletRequest));
    }

    /** 删除后台账号。 */
    @DeleteMapping("/accounts/{accountId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteAccount(@AuthenticationPrincipal Jwt jwt, @PathVariable Long accountId,
            HttpServletRequest servletRequest) {
        service.deleteAccount(AuthController.userId(jwt), accountId, clientIp(servletRequest));
    }

    /** 查询角色列表。 */
    @GetMapping("/roles")
    public List<AdminAccountDtos.RoleResponse> listRoles() {
        return service.listRoles();
    }

    /** 新建角色。 */
    @PostMapping("/roles")
    @ResponseStatus(HttpStatus.CREATED)
    public AdminAccountDtos.RoleResponse createRole(@AuthenticationPrincipal Jwt jwt,
            @Valid @RequestBody AdminAccountDtos.RoleRequest request, HttpServletRequest servletRequest) {
        return service.createRole(AuthController.userId(jwt), request, clientIp(servletRequest));
    }

    /** 编辑角色。 */
    @PutMapping("/roles/{roleId}")
    public AdminAccountDtos.RoleResponse updateRole(@AuthenticationPrincipal Jwt jwt, @PathVariable Long roleId,
            @Valid @RequestBody AdminAccountDtos.RoleRequest request, HttpServletRequest servletRequest) {
        return service.updateRole(AuthController.userId(jwt), roleId, request, clientIp(servletRequest));
    }

    /** 删除角色。 */
    @DeleteMapping("/roles/{roleId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteRole(@AuthenticationPrincipal Jwt jwt, @PathVariable Long roleId,
            HttpServletRequest servletRequest) {
        service.deleteRole(AuthController.userId(jwt), roleId, clientIp(servletRequest));
    }

    /** 查询可分配权限点。 */
    @GetMapping("/permissions")
    public List<AdminAccountDtos.PermissionResponse> listPermissions() {
        return service.listPermissions();
    }

    private String clientIp(HttpServletRequest request) {
        String forwarded = request.getHeader("X-Forwarded-For");
        return forwarded == null || forwarded.isBlank() ? request.getRemoteAddr() : forwarded.split(",")[0].trim();
    }
}
