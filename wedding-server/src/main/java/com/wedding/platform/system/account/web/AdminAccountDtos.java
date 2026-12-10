package com.wedding.platform.system.account.web;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.time.Instant;
import java.util.List;

/** 后台账号与角色管理数据传输对象。 */
public final class AdminAccountDtos {

    private AdminAccountDtos() {
    }

    /** 开通后台账号请求：手机号即登录账号。 */
    public record CreateAccountRequest(
            @NotBlank(message = "手机号不能为空")
            @Pattern(regexp = "^1\\d{10}$", message = "手机号须为 11 位大陆号码") String mobile,
            @NotBlank(message = "初始密码不能为空")
            @Size(min = 8, max = 72, message = "初始密码须为 8 至 72 位") String initialPassword,
            @Size(max = 100, message = "姓名过长") String displayName,
            @NotEmpty(message = "至少选择一个角色") List<Long> roleIds
    ) {
    }

    /** 编辑后台账号请求：姓名与角色。 */
    public record UpdateAccountRequest(
            @Size(max = 100, message = "姓名过长") String displayName,
            @NotEmpty(message = "至少选择一个角色") List<Long> roleIds
    ) {
    }

    /** 角色引用。 */
    public record RoleRef(Long id, String code, String name) {
    }

    /** 后台账号响应，不含密码。 */
    public record AdminAccountResponse(
            Long id,
            String mobile,
            String displayName,
            String accountStatus,
            boolean superAdmin,
            List<RoleRef> roles,
            Instant lastLoginAt,
            Instant createdAt
    ) {
    }

    /** 新建/编辑角色请求。 */
    public record RoleRequest(
            @NotBlank(message = "角色名称不能为空")
            @Size(max = 100, message = "角色名称过长") String name,
            List<String> permissions
    ) {
    }

    /** 角色响应，含权限点与绑定账号数。 */
    public record RoleResponse(
            Long id,
            String code,
            String name,
            boolean builtin,
            boolean locked,
            long userCount,
            List<String> permissions
    ) {
    }

    /** 权限点响应。 */
    public record PermissionResponse(String resource, String name) {
    }
}
