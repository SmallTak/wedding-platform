package com.wedding.platform.system.account.application;

import com.wedding.platform.platform.audit.AuditLogService;
import com.wedding.platform.platform.web.ApiException;
import com.wedding.platform.platform.web.PageResponse;
import com.wedding.platform.system.account.persistence.entity.SystemRole;
import com.wedding.platform.system.account.persistence.entity.SystemUser;
import com.wedding.platform.system.account.persistence.repository.SystemRoleRepository;
import com.wedding.platform.system.account.persistence.repository.SystemUserRepository;
import com.wedding.platform.system.account.web.AdminAccountDtos;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.Instant;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * 后台账号与角色管理服务。仅超级管理员可调用（控制器层鉴权），
 * 这里再做防自锁校验：不能停用/删除/降权自己，不能移除最后一个超级管理员。
 */
@Service
public class AdminAccountService {

    /** 内置角色不可删除。 */
    private static final Set<String> BUILTIN_CODES = Set.of("ADMIN", "CREATOR", "CUSTOMER");
    /** 可分配的后台模块权限点（与菜单/接口鉴权一致）。 */
    private static final List<String> MODULE_RESOURCES = List.of(
            "/dashboard", "/content/collections", "/review/collections", "/accounts/creators",
            "/accounts/customers", "/shop/products", "/config/content",
            "/operations/feedback", "/site/home", "/analytics", "/notifications",
            "/operations/inquiries", "/operations/reservations");

    private final SystemUserRepository userRepository;
    private final SystemRoleRepository roleRepository;
    private final PasswordEncoder passwordEncoder;
    private final AuditLogService audit;
    private final JdbcTemplate jdbc;

    /** 构造后台账号管理服务。 */
    public AdminAccountService(SystemUserRepository userRepository, SystemRoleRepository roleRepository,
                               PasswordEncoder passwordEncoder, AuditLogService audit, JdbcTemplate jdbc) {
        this.userRepository = userRepository;
        this.roleRepository = roleRepository;
        this.passwordEncoder = passwordEncoder;
        this.audit = audit;
        this.jdbc = jdbc;
    }

    /** 分页查询后台账号（account_type=ADMIN），支持姓名/手机号/角色搜索。 */
    @Transactional(readOnly = true)
    public PageResponse<AdminAccountDtos.AdminAccountResponse> listAccounts(String keyword, int page, int size) {
        List<AdminAccountDtos.AdminAccountResponse> filtered = userRepository
                .findAllByAccountTypeAndDeletedFalseOrderByCreatedAtDesc("ADMIN").stream()
                .map(this::toResponse)
                .filter(account -> PageResponse.matches(keyword, account.displayName(), account.mobile(),
                        String.join(" ", account.roles().stream().map(AdminAccountDtos.RoleRef::name).toList())))
                .toList();
        return PageResponse.of(filtered, page, size);
    }

    /** 开通后台账号：手机号即登录账号，初始密码哈希存储、首次登录须改密。 */
    @Transactional
    public AdminAccountDtos.AdminAccountResponse createAccount(Long operatorId,
            AdminAccountDtos.CreateAccountRequest request, String ip) {
        if (userRepository.existsByMobile(request.mobile())) {
            throw new ApiException(HttpStatus.CONFLICT, "MOBILE_EXISTS", "该手机号已存在");
        }
        SystemUser user = new SystemUser();
        user.setMobile(request.mobile());
        user.setPasswordHash(passwordEncoder.encode(request.initialPassword()));
        user.setDisplayName(trimToNull(request.displayName()));
        user.setAccountType("ADMIN");
        user.setAccountStatus("ACTIVE");
        user.setMustChangePassword(true);
        user.setProfileCompleted(true);
        user.setDeleted(false);
        user.setRoles(resolveRoles(request.roleIds()));
        user = userRepository.saveAndFlush(user);
        audit.record(operatorId, "ADMIN", "ACCOUNT", "CREATE_ADMIN_ACCOUNT", "SYS_USER", user.getId(), "后台账号开通", ip);
        return toResponse(user);
    }

    /** 编辑后台账号姓名与角色；不能把自己降出超级管理员。 */
    @Transactional
    public AdminAccountDtos.AdminAccountResponse updateAccount(Long operatorId, Long accountId,
            AdminAccountDtos.UpdateAccountRequest request, String ip) {
        SystemUser user = getAdminAccount(accountId);
        Set<SystemRole> roles = resolveRoles(request.roleIds());
        if (isSuper(user)) {
            // 超级管理员角色不可通过编辑移除，防自锁/降权。
            user.getRoles().stream().filter(role -> "ADMIN".equals(role.getCode())).forEach(roles::add);
        }
        user.setDisplayName(trimToNull(request.displayName()));
        user.getRoles().clear();
        user.getRoles().addAll(roles);
        userRepository.saveAndFlush(user);
        audit.record(operatorId, "ADMIN", "ACCOUNT", "UPDATE_ADMIN_ACCOUNT", "SYS_USER", accountId, "后台账号编辑", ip);
        return toResponse(user);
    }

    /** 启用/停用后台账号；不能停用自己或最后一个超级管理员。 */
    @Transactional
    public AdminAccountDtos.AdminAccountResponse updateStatus(Long operatorId, Long accountId, String status, String ip) {
        SystemUser user = getAdminAccount(accountId);
        if ("DISABLED".equals(status)) {
            guardNotSelf(operatorId, accountId, "不能停用自己");
            if (isSuper(user)) guardNotLastSuper();
        }
        user.setAccountStatus(status);
        userRepository.saveAndFlush(user);
        audit.record(operatorId, "ADMIN", "ACCOUNT", "UPDATE_ADMIN_STATUS", "SYS_USER", accountId, status, ip);
        return toResponse(user);
    }

    /** 重置后台账号密码，下次登录须改密。 */
    @Transactional
    public AdminAccountDtos.AdminAccountResponse resetPassword(Long operatorId, Long accountId, String password, String ip) {
        SystemUser user = getAdminAccount(accountId);
        user.setPasswordHash(passwordEncoder.encode(password));
        user.setMustChangePassword(true);
        userRepository.saveAndFlush(user);
        audit.record(operatorId, "ADMIN", "ACCOUNT", "RESET_ADMIN_PASSWORD", "SYS_USER", accountId, "后台账号密码重置", ip);
        return toResponse(user);
    }

    /** 删除后台账号（逻辑删除）；不能删除自己或最后一个超级管理员。 */
    @Transactional
    public void deleteAccount(Long operatorId, Long accountId, String ip) {
        SystemUser user = getAdminAccount(accountId);
        guardNotSelf(operatorId, accountId, "不能删除自己");
        if (isSuper(user)) guardNotLastSuper();
        user.setAccountStatus("DISABLED");
        user.setDeleted(true);
        user.setDeletedAt(Instant.now());
        userRepository.saveAndFlush(user);
        audit.record(operatorId, "ADMIN", "ACCOUNT", "DELETE_ADMIN_ACCOUNT", "SYS_USER", accountId, "后台账号删除", ip);
    }

    /** 查询全部可维护角色（含内置）及各自权限点。 */
    @Transactional(readOnly = true)
    public List<AdminAccountDtos.RoleResponse> listRoles() {
        return roleRepository.findAll().stream()
                .filter(role -> !Set.of("CUSTOMER", "CREATOR").contains(role.getCode()))
                .sorted(Comparator.comparing(role -> BUILTIN_CODES.contains(role.getCode()) ? 0 : 1))
                .map(this::toRoleResponse)
                .toList();
    }

    /** 查询可分配权限点。 */
    @Transactional(readOnly = true)
    public List<AdminAccountDtos.PermissionResponse> listPermissions() {
        return jdbc.query("SELECT resource, name FROM system_permission WHERE status='ACTIVE' ORDER BY sort_order",
                (rs, row) -> new AdminAccountDtos.PermissionResponse(rs.getString(1), rs.getString(2)))
                .stream().filter(permission -> MODULE_RESOURCES.contains(permission.resource())).toList();
    }

    /** 新建角色并绑定权限点。 */
    @Transactional
    public AdminAccountDtos.RoleResponse createRole(Long operatorId, AdminAccountDtos.RoleRequest request, String ip) {
        SystemRole role = new SystemRole();
        role.setCode("ROLE_" + UUID.randomUUID().toString().substring(0, 8).toUpperCase());
        role.setName(request.name().trim());
        role.setStatus("ACTIVE");
        role = roleRepository.saveAndFlush(role);
        replacePermissions(role.getId(), request.permissions());
        audit.record(operatorId, "ADMIN", "ACCOUNT", "CREATE_ROLE", "SYSTEM_ROLE", role.getId(), "角色新建", ip);
        return toRoleResponse(role);
    }

    /** 编辑角色名称与权限点；超级管理员权限锁定不可改。 */
    @Transactional
    public AdminAccountDtos.RoleResponse updateRole(Long operatorId, Long roleId,
            AdminAccountDtos.RoleRequest request, String ip) {
        SystemRole role = getRole(roleId);
        if ("ADMIN".equals(role.getCode())) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "ROLE_LOCKED", "超级管理员角色不可修改");
        }
        role.setName(request.name().trim());
        roleRepository.saveAndFlush(role);
        replacePermissions(roleId, request.permissions());
        audit.record(operatorId, "ADMIN", "ACCOUNT", "UPDATE_ROLE", "SYSTEM_ROLE", roleId, "角色编辑", ip);
        return toRoleResponse(role);
    }

    /** 删除角色；内置角色与仍有账号绑定的角色不可删。 */
    @Transactional
    public void deleteRole(Long operatorId, Long roleId, String ip) {
        SystemRole role = getRole(roleId);
        if (BUILTIN_CODES.contains(role.getCode())) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "ROLE_BUILTIN", "内置角色不可删除");
        }
        if (userCount(roleId) > 0) {
            throw new ApiException(HttpStatus.CONFLICT, "ROLE_IN_USE", "该角色仍有账号绑定，请先调整账号角色");
        }
        jdbc.update("DELETE FROM system_role_permission WHERE role_id = ?", roleId);
        roleRepository.delete(role);
        audit.record(operatorId, "ADMIN", "ACCOUNT", "DELETE_ROLE", "SYSTEM_ROLE", roleId, "角色删除", ip);
    }

    private Set<SystemRole> resolveRoles(List<Long> roleIds) {
        List<Long> ids = roleIds.stream().distinct().toList();
        List<SystemRole> roles = roleRepository.findAllById(ids);
        if (roles.size() != ids.size()
                || roles.stream().anyMatch(role -> Set.of("ADMIN", "CREATOR", "CUSTOMER").contains(role.getCode()))) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "ROLE_INVALID", "有角色不存在或不可分配给后台账号");
        }
        // 新账号不绑 ADMIN（超级管理员）角色，权限只来自所选角色；
        // JWT 对后台账号补 ADMIN 基础角色满足各模块接口的 hasRole('ADMIN')。
        return new LinkedHashSet<>(roles);
    }

    private void replacePermissions(Long roleId, List<String> permissions) {
        List<String> resources = permissions == null ? List.of()
                : permissions.stream().distinct().filter(MODULE_RESOURCES::contains).toList();
        jdbc.update("DELETE FROM system_role_permission WHERE role_id = ?", roleId);
        for (String resource : resources) {
            jdbc.update("""
                    INSERT INTO system_role_permission (role_id, permission_id)
                    SELECT ?, id FROM system_permission WHERE resource = ? AND status = 'ACTIVE'
                    """, roleId, resource);
        }
    }

    private AdminAccountDtos.RoleResponse toRoleResponse(SystemRole role) {
        List<String> permissions = jdbc.queryForList("""
                SELECT p.resource FROM system_permission p
                JOIN system_role_permission rp ON rp.permission_id = p.id
                WHERE rp.role_id = ? AND p.status = 'ACTIVE' ORDER BY p.sort_order
                """, String.class, role.getId()).stream().filter(MODULE_RESOURCES::contains).toList();
        return new AdminAccountDtos.RoleResponse(role.getId(), role.getCode(), role.getName(),
                BUILTIN_CODES.contains(role.getCode()), "ADMIN".equals(role.getCode()),
                userCount(role.getId()), permissions);
    }

    private long userCount(Long roleId) {
        Long count = jdbc.queryForObject("""
                SELECT COUNT(*) FROM system_user_role ur JOIN sys_user u ON u.id = ur.user_id
                WHERE ur.role_id = ? AND u.is_deleted = FALSE
                """, Long.class, roleId);
        return count == null ? 0 : count;
    }

    private boolean isSuper(SystemUser user) {
        return user.getRoles().stream().anyMatch(role -> "ADMIN".equals(role.getCode()));
    }

    private void guardNotSelf(Long operatorId, Long accountId, String message) {
        if (operatorId.equals(accountId)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "SELF_LOCK_GUARD", message);
        }
    }

    private void guardNotLastSuper() {
        Long count = jdbc.queryForObject("""
                SELECT COUNT(*) FROM system_user_role ur
                JOIN system_role r ON r.id = ur.role_id AND r.code = 'ADMIN'
                JOIN sys_user u ON u.id = ur.user_id
                WHERE u.is_deleted = FALSE AND u.account_status = 'ACTIVE'
                """, Long.class);
        if (count == null || count <= 1) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "LAST_SUPER_ADMIN", "不能移除最后一个超级管理员");
        }
    }

    private SystemUser getAdminAccount(Long accountId) {
        SystemUser user = userRepository.findById(accountId)
                .filter(item -> !Boolean.TRUE.equals(item.getDeleted()))
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "ACCOUNT_NOT_FOUND", "账号不存在"));
        if (!"ADMIN".equals(user.getAccountType())) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "NOT_ADMIN_ACCOUNT", "该账号不是后台账号");
        }
        return user;
    }

    private SystemRole getRole(Long roleId) {
        return roleRepository.findById(roleId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "ROLE_NOT_FOUND", "角色不存在"));
    }

    private AdminAccountDtos.AdminAccountResponse toResponse(SystemUser user) {
        List<AdminAccountDtos.RoleRef> roles = user.getRoles().stream()
                .sorted(Comparator.comparing(SystemRole::getCode))
                .map(role -> new AdminAccountDtos.RoleRef(role.getId(), role.getCode(), role.getName()))
                .toList();
        return new AdminAccountDtos.AdminAccountResponse(user.getId(), user.getMobile(), user.getDisplayName(),
                user.getAccountStatus(), isSuper(user), roles, user.getLastLoginAt(), user.getCreatedAt());
    }

    private String trimToNull(String value) {
        return StringUtils.hasText(value) ? value.trim() : null;
    }
}
