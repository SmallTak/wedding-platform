package com.wedding.platform.system.account.web;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

/** 账号数据传输对象定义，包含账号接口的请求与响应结构。 */
public final class AccountDtos {

    private AccountDtos() {
    }

    /**
     * 登录请求记录。
     *
     * @param mobile 手机号
     * @param password 密码
     */
    public record LoginRequest(
            @NotBlank(message = "Mobile is required")
            @Pattern(regexp = "^1\\d{10}$", message = "Mobile must be an 11-digit mainland China number")
            String mobile,
            @NotBlank(message = "Password is required") String password
    ) {
    }

    /**
     * 登录响应记录。
     *
     * @param accessToken 访问令牌
     * @param expiresAt 过期时间
     * @param user 用户
     */
    public record LoginResponse(String accessToken, Instant expiresAt, AccountResponse user) {
    }

    /**
     * 注册客户请求记录。
     *
     * @param mobile 手机号
     * @param password 密码
     * @param nickname 昵称
     */
    public record RegisterCustomerRequest(
            @NotBlank(message = "Mobile is required")
            @Pattern(regexp = "^1\\d{10}$", message = "Mobile must be an 11-digit mainland China number")
            String mobile,
            @NotBlank(message = "Password is required")
            @Size(min = 8, max = 72, message = "Password must contain 8 to 72 characters")
            String password,
            @NotBlank(message = "Nickname is required")
            @Size(max = 100, message = "Nickname is too long")
            String nickname
    ) {
    }

    /**
     * 变更密码请求记录。
     *
     * @param currentPassword 电流密码
     * @param newPassword new密码
     */
    public record ChangePasswordRequest(
            @NotBlank(message = "Current password is required") String currentPassword,
            @NotBlank(message = "New password is required")
            @Size(min = 8, max = 72, message = "New password must contain 8 to 72 characters")
            String newPassword
    ) {
    }

    /**
     * 更新资料请求记录。
     *
     * @param displayName 展示名称
     * @param avatarPath 头像路径
     * @param positionText 职位文本
     * @param serviceArea 服务面积
     * @param introduction 介绍
     */
    public record UpdateProfileRequest(
            @NotBlank(message = "Display name is required")
            @Size(max = 100, message = "Display name is too long")
            String displayName,
            @NotBlank(message = "Avatar path is required")
            @Size(max = 500, message = "Avatar path is too long")
            String avatarPath,
            @NotBlank(message = "Position is required")
            @Size(max = 100, message = "Position is too long")
            String positionText,
            @Size(max = 300, message = "Service area is too long") String serviceArea,
            @Size(max = 1000, message = "Introduction is too long") String introduction
    ) {
    }

    /**
     * 更新客户资料请求记录。
     *
     * @param nickname 昵称
     * @param avatarPath 头像路径
     * @param contactPhone 联系人电话
     * @param city 城市
     * @param birthDate 出生日期
     * @param version 版本号
     */
    public record UpdateCustomerProfileRequest(
            @NotBlank(message = "Nickname is required")
            @Size(max = 100, message = "Nickname is too long")
            String nickname,
            @Size(max = 500) String avatarPath,
            @Pattern(regexp = "^$|^1\\d{10}$", message = "请输入有效的联系手机号") String contactPhone,
            @Size(max = 100) String city,
            @Pattern(regexp = "^$|^\\d{4}-\\d{2}-\\d{2}$", message = "出生日期格式不正确") String birthDate,
            @jakarta.validation.constraints.PositiveOrZero Long version
    ) {
    }

    /**
     * 创建创作者请求记录。
     *
     * @param mobile 手机号
     * @param initialPassword 初始密码
     * @param displayName 展示名称
     * @param professionalRoleIds 专业角色ID列表
     */
    public record CreateCreatorRequest(
            @NotBlank(message = "Mobile is required")
            @Pattern(regexp = "^1\\d{10}$", message = "Mobile must be an 11-digit mainland China number")
            String mobile,
            @NotBlank(message = "Initial password is required")
            @Size(min = 8, max = 72, message = "Initial password must contain 8 to 72 characters")
            String initialPassword,
            @Size(max = 100, message = "Display name is too long") String displayName,
            @NotEmpty(message = "At least one professional role is required") List<Long> professionalRoleIds
    ) {
    }

    /**
     * 更新账号状态请求记录。
     *
     * @param status 状态
     */
    public record UpdateAccountStatusRequest(
            @NotBlank(message = "Status is required")
            @Pattern(regexp = "ACTIVE|DISABLED", message = "Status must be ACTIVE or DISABLED") String status
    ) {
    }

    /**
     * 更新创作者角色请求记录。
     *
     * @param version 版本号
     * @param professionalRoleIds 专业角色ID列表
     */
    public record UpdateCreatorRolesRequest(
            @NotNull(message = "Version is required") Long version,
            @NotEmpty(message = "At least one professional role is required") List<Long> professionalRoleIds
    ) {
    }

    /**
     * 已重置密码请求记录。
     *
     * @param initialPassword 初始密码
     */
    public record ResetPasswordRequest(
            @NotBlank(message = "Initial password is required")
            @Size(min = 8, max = 72, message = "Initial password must contain 8 to 72 characters")
            String initialPassword
    ) {
    }

    /**
     * 专业角色响应记录。
     *
     * @param id ID
     * @param name 名称
     * @param description 描述
     */
    public record ProfessionalRoleResponse(Long id, String name, String description) {
    }

    /**
     * 账号响应记录。
     *
     * @param id ID
     * @param mobile 手机号
     * @param displayName 展示名称
     * @param nickname 昵称
     * @param avatarPath 头像路径
     * @param contactPhone 联系人电话
     * @param city 城市
     * @param birthDate 出生日期
     * @param birthdayToday 今天是否按阴历过生日
     * @param accountType 账号类型
     * @param accountStatus 账号状态
     * @param mustChangePassword 是否must变更密码
     * @param profileCompleted 是否资料已完成
     * @param setupRequired 是否设置Required
     * @param positionText 职位文本
     * @param serviceArea 服务面积
     * @param introduction 介绍
     * @param roles 角色
     * @param permissions 权限
     * @param professionalRoles 专业角色
     * @param version 版本号
     * @param lastLoginAt last登录时间
     * @param createdAt 创建时间
     */
    public record AccountResponse(
            Long id,
            String mobile,
            String displayName,
            String nickname,
            String avatarPath,
            String contactPhone,
            String city,
            LocalDate birthDate,
            boolean birthdayToday,
            String accountType,
            String accountStatus,
            boolean mustChangePassword,
            boolean profileCompleted,
            boolean setupRequired,
            String positionText,
            String serviceArea,
            String introduction,
            List<String> roles,
            List<String> permissions,
            List<ProfessionalRoleResponse> professionalRoles,
            Long version,
            Instant lastLoginAt,
            Instant createdAt
    ) {
    }
}
