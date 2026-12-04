package com.wedding.platform.system.account.application;

import com.wedding.platform.platform.audit.AuditLogService;
import com.wedding.platform.platform.security.JwtService;
import com.wedding.platform.platform.web.ApiException;
import com.wedding.platform.platform.web.PageResponse;
import com.wedding.platform.operations.site.application.HomepageCache;
import com.wedding.platform.system.account.persistence.entity.CreatorProfile;
import com.wedding.platform.system.account.persistence.entity.CustomerProfile;
import com.wedding.platform.system.account.persistence.entity.ProfessionalRole;
import com.wedding.platform.system.account.persistence.entity.SystemRole;
import com.wedding.platform.system.account.persistence.entity.SystemUser;
import com.wedding.platform.system.account.persistence.repository.CreatorProfileRepository;
import com.wedding.platform.system.account.persistence.repository.CustomerProfileRepository;
import com.wedding.platform.system.account.persistence.repository.PermissionRepository;
import com.wedding.platform.system.account.persistence.repository.ProfessionalRoleRepository;
import com.wedding.platform.system.account.persistence.repository.SystemRoleRepository;
import com.wedding.platform.system.account.persistence.repository.SystemUserRepository;
import com.wedding.platform.system.account.web.AccountDtos;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.Instant;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

@Service
public class AccountService {

    private final SystemUserRepository userRepository;
    private final SystemRoleRepository roleRepository;
    private final ProfessionalRoleRepository professionalRoleRepository;
    private final CreatorProfileRepository creatorProfileRepository;
    private final CustomerProfileRepository customerProfileRepository;
    private final PermissionRepository permissionRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final AuditLogService auditLogService;
    private final HomepageCache homepageCache;

    public AccountService(
            SystemUserRepository userRepository,
            SystemRoleRepository roleRepository,
            ProfessionalRoleRepository professionalRoleRepository,
            CreatorProfileRepository creatorProfileRepository,
            CustomerProfileRepository customerProfileRepository,
            PermissionRepository permissionRepository,
            PasswordEncoder passwordEncoder,
            JwtService jwtService,
            AuditLogService auditLogService,
            HomepageCache homepageCache
    ) {
        this.userRepository = userRepository;
        this.roleRepository = roleRepository;
        this.professionalRoleRepository = professionalRoleRepository;
        this.creatorProfileRepository = creatorProfileRepository;
        this.customerProfileRepository = customerProfileRepository;
        this.permissionRepository = permissionRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
        this.auditLogService = auditLogService;
        this.homepageCache = homepageCache;
    }

    @Transactional(noRollbackFor = ApiException.class)
    public AccountDtos.LoginResponse login(AccountDtos.LoginRequest request, String ipAddress) {
        SystemUser user = userRepository.findByMobileAndDeletedFalse(request.mobile()).orElse(null);
        if (user == null) {
            auditLogService.record(null, null, "ACCOUNT", "LOGIN_FAILED", "SYS_USER", null, "Unknown mobile", ipAddress);
            throw new ApiException(HttpStatus.UNAUTHORIZED, "INVALID_CREDENTIALS", "Mobile or password is incorrect");
        }
        if (!"ACTIVE".equals(user.getAccountStatus())
                || !passwordEncoder.matches(request.password(), user.getPasswordHash())) {
            auditLogService.record(user.getId(), user.getAccountType(), "ACCOUNT", "LOGIN_FAILED", "SYS_USER", user.getId(), "Invalid credentials", ipAddress);
            throw new ApiException(HttpStatus.UNAUTHORIZED, "INVALID_CREDENTIALS", "Mobile or password is incorrect");
        }

        user.setLastLoginAt(Instant.now());
        userRepository.saveAndFlush(user);
        List<String> permissions = permissions(user.getId());
        JwtService.IssuedToken token = jwtService.issue(user, permissions);
        auditLogService.record(user.getId(), user.getAccountType(), "ACCOUNT", "LOGIN", "SYS_USER", user.getId(), "Login succeeded", ipAddress);
        return new AccountDtos.LoginResponse(token.value(), token.expiresAt(), toResponse(user, permissions));
    }

    @Transactional
    public AccountDtos.LoginResponse registerCustomer(
            AccountDtos.RegisterCustomerRequest request,
            String ipAddress
    ) {
        if (userRepository.existsByMobile(request.mobile())) {
            throw new ApiException(HttpStatus.CONFLICT, "MOBILE_EXISTS",
                    "This mobile number is already registered");
        }
        SystemRole customerRole = roleRepository.findByCodeAndStatus("CUSTOMER", "ACTIVE")
                .orElseThrow(() -> new ApiException(HttpStatus.INTERNAL_SERVER_ERROR, "ROLE_MISSING",
                        "Customer role is not configured"));

        SystemUser user = new SystemUser();
        user.setMobile(request.mobile());
        user.setPasswordHash(passwordEncoder.encode(request.password()));
        user.setDisplayName(request.nickname().trim());
        user.setAccountType("CUSTOMER");
        user.setAccountStatus("ACTIVE");
        user.setMustChangePassword(false);
        user.setProfileCompleted(true);
        user.setDeleted(false);
        user.setRoles(new HashSet<>(Set.of(customerRole)));
        user = userRepository.saveAndFlush(user);

        CustomerProfile profile = new CustomerProfile();
        profile.setUserId(user.getId());
        profile.setNickname(request.nickname().trim());
        customerProfileRepository.save(profile);

        List<String> permissions = permissions(user.getId());
        JwtService.IssuedToken token = jwtService.issue(user, permissions);
        auditLogService.record(
                user.getId(),
                user.getAccountType(),
                "ACCOUNT",
                "REGISTER_CUSTOMER",
                "SYS_USER",
                user.getId(),
                "Customer account registered",
                ipAddress
        );
        return new AccountDtos.LoginResponse(token.value(), token.expiresAt(), toResponse(user, permissions));
    }

    @Transactional(readOnly = true)
    public AccountDtos.AccountResponse getCurrentUser(Long userId) {
        SystemUser user = getUser(userId);
        return toResponse(user, permissions(userId));
    }

    @Transactional
    public AccountDtos.AccountResponse changePassword(Long userId, AccountDtos.ChangePasswordRequest request) {
        SystemUser user = getUser(userId);
        if (!passwordEncoder.matches(request.currentPassword(), user.getPasswordHash())) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "CURRENT_PASSWORD_INVALID", "Current password is incorrect");
        }
        if (passwordEncoder.matches(request.newPassword(), user.getPasswordHash())) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "PASSWORD_UNCHANGED", "New password must be different");
        }
        user.setPasswordHash(passwordEncoder.encode(request.newPassword()));
        user.setMustChangePassword(false);
        userRepository.saveAndFlush(user);
        auditLogService.record(userId, user.getAccountType(), "ACCOUNT", "CHANGE_PASSWORD", "SYS_USER", userId, "Password changed", null);
        return toResponse(user, permissions(userId));
    }

    @Transactional
    public AccountDtos.AccountResponse updateProfile(Long userId, AccountDtos.UpdateProfileRequest request) {
        SystemUser user = getUser(userId);
        user.setDisplayName(request.displayName().trim());
        user.setAvatarPath(request.avatarPath().trim());
        user.setProfileCompleted(true);

        if ("CREATOR".equals(user.getAccountType())) {
            CreatorProfile profile = creatorProfileRepository.findById(userId).orElseGet(() -> {
                CreatorProfile created = new CreatorProfile();
                created.setUserId(userId);
                return created;
            });
            profile.setPositionText(request.positionText().trim());
            profile.setServiceArea(trimToNull(request.serviceArea()));
            profile.setIntroduction(trimToNull(request.introduction()));
            creatorProfileRepository.save(profile);
        }
        userRepository.saveAndFlush(user);
        auditLogService.record(userId, user.getAccountType(), "ACCOUNT", "UPDATE_PROFILE", "SYS_USER", userId, "Profile completed", null);
        if ("CREATOR".equals(user.getAccountType())) {
            homepageCache.invalidateAfterCommit();
        }
        return toResponse(user, permissions(userId));
    }

    @Transactional
    public AccountDtos.AccountResponse updateCustomerProfile(
            Long userId,
            AccountDtos.UpdateCustomerProfileRequest request
    ) {
        userRepository.lockById(userId).orElseThrow(() -> new ApiException(HttpStatus.UNAUTHORIZED, "ACCOUNT_NOT_FOUND", "Account is not available"));
        SystemUser user = getUser(userId);
        if (!"CUSTOMER".equals(user.getAccountType())) {
            throw new ApiException(HttpStatus.FORBIDDEN, "CUSTOMER_ACCOUNT_REQUIRED",
                    "Only customer accounts can update customer profiles");
        }
        String nickname = request.nickname().trim();
        if (request.version() != null && !request.version().equals(user.getVersion())) {
            throw new ApiException(HttpStatus.CONFLICT, "PROFILE_VERSION_CONFLICT", "资料已更新，请重新加载后再保存");
        }
        if (request.avatarPath() != null) {
            String avatar = request.avatarPath().trim();
            if (!avatar.isEmpty() && !avatar.matches("^/api/public/avatars/" + userId + "/[0-9a-fA-F-]{36}\\.(jpg|png|webp)$")) {
                throw new ApiException(HttpStatus.BAD_REQUEST, "AVATAR_PATH_INVALID", "请使用当前账号上传的头像");
            }
            user.setAvatarPath(trimToNull(avatar));
        }
        user.setDisplayName(nickname);
        user.setProfileCompleted(true);
        user.setUpdatedAt(java.time.Instant.now());
        userRepository.saveAndFlush(user);

        CustomerProfile profile = customerProfileRepository.findById(userId).orElseGet(() -> {
            CustomerProfile created = new CustomerProfile();
            created.setUserId(userId);
            return created;
        });
        profile.setNickname(nickname);
        if (request.contactPhone() != null) profile.setContactPhone(trimToNull(request.contactPhone()));
        if (request.city() != null) profile.setCity(trimToNull(request.city()));
        if (request.birthDate() != null) profile.setBirthDate(parseBirthDate(request.birthDate()));
        customerProfileRepository.save(profile);

        auditLogService.record(
                userId,
                user.getAccountType(),
                "ACCOUNT",
                "UPDATE_CUSTOMER_PROFILE",
                "SYS_USER",
                userId,
                "Customer profile updated",
                null
        );
        return toResponse(user, permissions(userId));
    }

    @Transactional(readOnly = true)
    public List<AccountDtos.AccountResponse> listCreators() {
        return userRepository.findAllByAccountTypeAndDeletedFalseOrderByCreatedAtDesc("CREATOR").stream()
                .map(user -> toResponse(user, permissions(user.getId())))
                .toList();
    }

    @Transactional(readOnly = true)
    public PageResponse<AccountDtos.AccountResponse> listCreatorsPaged(String keyword, int page, int size) {
        List<AccountDtos.AccountResponse> filtered = listCreators().stream()
                .filter(creator -> {
                    java.util.List<String> fields = new java.util.ArrayList<>(java.util.Arrays.asList(
                            creator.displayName(), creator.mobile()));
                    if (creator.professionalRoles() != null) {
                        creator.professionalRoles().forEach(role -> fields.add(role.name()));
                    }
                    return PageResponse.matches(keyword, fields);
                })
                .toList();
        return PageResponse.of(filtered, page, size);
    }

    @Transactional(readOnly = true)
    public List<AccountDtos.AccountResponse> listCustomers() {
        return userRepository.findAllByAccountTypeAndDeletedFalseOrderByCreatedAtDesc("CUSTOMER").stream()
                .map(user -> toResponse(user, permissions(user.getId())))
                .toList();
    }

    @Transactional(readOnly = true)
    public PageResponse<AccountDtos.AccountResponse> listCustomersPaged(String keyword, int page, int size) {
        List<AccountDtos.AccountResponse> filtered = listCustomers().stream()
                .filter(customer -> PageResponse.matches(keyword, customer.nickname(), customer.displayName(), customer.mobile()))
                .toList();
        return PageResponse.of(filtered, page, size);
    }

    @Transactional
    public AccountDtos.AccountResponse createCreator(
            Long operatorId,
            AccountDtos.CreateCreatorRequest request,
            String ipAddress
    ) {
        if (userRepository.existsByMobile(request.mobile())) {
            throw new ApiException(HttpStatus.CONFLICT, "MOBILE_EXISTS", "This mobile number is already registered");
        }
        SystemRole creatorRole = roleRepository.findByCodeAndStatus("CREATOR", "ACTIVE")
                .orElseThrow(() -> new ApiException(HttpStatus.INTERNAL_SERVER_ERROR, "ROLE_MISSING", "Creator role is not configured"));
        List<ProfessionalRole> professionalRoles = professionalRoleRepository.findAllById(request.professionalRoleIds());
        if (professionalRoles.size() != new HashSet<>(request.professionalRoleIds()).size()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "PROFESSIONAL_ROLE_INVALID", "One or more professional roles are invalid");
        }

        SystemUser user = new SystemUser();
        user.setMobile(request.mobile());
        user.setPasswordHash(passwordEncoder.encode(request.initialPassword()));
        user.setDisplayName(trimToNull(request.displayName()));
        user.setAccountType("CREATOR");
        user.setAccountStatus("ACTIVE");
        user.setMustChangePassword(true);
        user.setProfileCompleted(false);
        user.setDeleted(false);
        user.setRoles(new HashSet<>(Set.of(creatorRole)));
        user.setProfessionalRoles(new HashSet<>(professionalRoles));
        user = userRepository.saveAndFlush(user);

        auditLogService.record(operatorId, "ADMIN", "ACCOUNT", "CREATE_CREATOR", "SYS_USER", user.getId(), "Creator account opened", ipAddress);
        return toResponse(user, permissions(user.getId()));
    }

    @Transactional
    public AccountDtos.AccountResponse updateCreatorStatus(Long operatorId, Long creatorId, String status, String ipAddress) {
        SystemUser user = getCreator(creatorId);
        user.setAccountStatus(status);
        userRepository.saveAndFlush(user);
        auditLogService.record(operatorId, "ADMIN", "ACCOUNT", "UPDATE_CREATOR_STATUS", "SYS_USER", creatorId, status, ipAddress);
        homepageCache.invalidateAfterCommit();
        return toResponse(user, permissions(creatorId));
    }

    @Transactional
    public AccountDtos.AccountResponse updateCreatorRoles(
            Long operatorId,
            Long creatorId,
            AccountDtos.UpdateCreatorRolesRequest request,
            String ipAddress
    ) {
        SystemUser user = getCreator(creatorId);
        if (request.version() == null || !user.getVersion().equals(request.version())) {
            throw new ApiException(HttpStatus.CONFLICT, "CREATOR_VERSION_CONFLICT",
                    "创作者资料已被其他人修改，请重新加载后再保存");
        }
        List<Long> roleIds = request.professionalRoleIds().stream().distinct().toList();
        List<ProfessionalRole> professionalRoles = professionalRoleRepository.findAllById(roleIds).stream()
                .filter(role -> !Boolean.TRUE.equals(role.getDeleted()) && "ACTIVE".equals(role.getStatus()))
                .toList();
        if (professionalRoles.size() != roleIds.size()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "PROFESSIONAL_ROLE_INVALID",
                    "有职业角色不存在或已停用");
        }
        user.getProfessionalRoles().clear();
        user.getProfessionalRoles().addAll(professionalRoles);
        userRepository.saveAndFlush(user);
        auditLogService.record(operatorId, "ADMIN", "ACCOUNT", "UPDATE_CREATOR_ROLES",
                "SYS_USER", creatorId, "Updated professional roles", ipAddress);
        homepageCache.invalidateAfterCommit();
        return toResponse(user, permissions(creatorId));
    }

    @Transactional
    public AccountDtos.AccountResponse resetCreatorPassword(Long operatorId, Long creatorId, String password, String ipAddress) {
        SystemUser user = getCreator(creatorId);
        user.setPasswordHash(passwordEncoder.encode(password));
        user.setMustChangePassword(true);
        userRepository.saveAndFlush(user);
        auditLogService.record(operatorId, "ADMIN", "ACCOUNT", "RESET_CREATOR_PASSWORD", "SYS_USER", creatorId, "Initial password reset", ipAddress);
        return toResponse(user, permissions(creatorId));
    }

    @Transactional
    public AccountDtos.AccountResponse updateCustomerStatus(
            Long operatorId,
            Long customerId,
            String status,
            String ipAddress
    ) {
        SystemUser user = getCustomer(customerId);
        user.setAccountStatus(status);
        userRepository.saveAndFlush(user);
        auditLogService.record(operatorId, "ADMIN", "ACCOUNT", "UPDATE_CUSTOMER_STATUS",
                "SYS_USER", customerId, status, ipAddress);
        return toResponse(user, permissions(customerId));
    }

    @Transactional
    public AccountDtos.AccountResponse resetCustomerPassword(
            Long operatorId,
            Long customerId,
            String password,
            String ipAddress
    ) {
        SystemUser user = getCustomer(customerId);
        user.setPasswordHash(passwordEncoder.encode(password));
        user.setMustChangePassword(true);
        userRepository.saveAndFlush(user);
        auditLogService.record(operatorId, "ADMIN", "ACCOUNT", "RESET_CUSTOMER_PASSWORD",
                "SYS_USER", customerId, "Customer password reset; change required at next login", ipAddress);
        return toResponse(user, permissions(customerId));
    }

    @Transactional
    public void deleteCreator(
            Long operatorId,
            Long creatorId,
            Long version,
            String ipAddress
    ) {
        SystemUser user = getCreator(creatorId);
        if (version == null || !user.getVersion().equals(version)) {
            throw new ApiException(HttpStatus.CONFLICT, "CREATOR_VERSION_CONFLICT",
                    "The creator account was updated by another user; reload it before deleting");
        }

        user.setAccountStatus("DISABLED");
        user.setDeleted(true);
        user.setDeletedAt(Instant.now());
        userRepository.saveAndFlush(user);
        auditLogService.record(operatorId, "ADMIN", "ACCOUNT", "DELETE_CREATOR",
                "SYS_USER", creatorId, "Creator account logically deleted", ipAddress);
        homepageCache.invalidateAfterCommit();
    }

    @Transactional(readOnly = true)
    public List<AccountDtos.ProfessionalRoleResponse> listProfessionalRoles() {
        return professionalRoleRepository.findAllByStatusAndDeletedFalseOrderBySortOrderAsc("ACTIVE").stream()
                .map(role -> new AccountDtos.ProfessionalRoleResponse(role.getId(), role.getName(), role.getDescription()))
                .toList();
    }

    public SystemUser getUser(Long userId) {
        return userRepository.findById(userId)
                .filter(user -> !Boolean.TRUE.equals(user.getDeleted()))
                .orElseThrow(() -> new ApiException(HttpStatus.UNAUTHORIZED, "ACCOUNT_NOT_FOUND", "Account is not available"));
    }

    private SystemUser getCreator(Long userId) {
        SystemUser user = getUser(userId);
        if (!"CREATOR".equals(user.getAccountType())) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "NOT_CREATOR", "The selected account is not a creator");
        }
        return user;
    }

    private SystemUser getCustomer(Long userId) {
        SystemUser user = getUser(userId);
        if (!"CUSTOMER".equals(user.getAccountType())) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "NOT_CUSTOMER",
                    "The selected account is not a customer");
        }
        return user;
    }

    private List<String> permissions(Long userId) {
        return permissionRepository.findResourcesByUserId(userId);
    }

    private AccountDtos.AccountResponse toResponse(SystemUser user, List<String> permissions) {
        CreatorProfile profile = "CREATOR".equals(user.getAccountType())
                ? creatorProfileRepository.findById(user.getId()).orElse(null)
                : null;
        CustomerProfile customerProfile = "CUSTOMER".equals(user.getAccountType())
                ? customerProfileRepository.findById(user.getId()).orElse(null)
                : null;
        List<String> roles = user.getRoles().stream().map(SystemRole::getCode).sorted().toList();
        List<AccountDtos.ProfessionalRoleResponse> professionalRoles = user.getProfessionalRoles().stream()
                .filter(role -> !Boolean.TRUE.equals(role.getDeleted()))
                .sorted(Comparator.comparing(ProfessionalRole::getSortOrder))
                .map(role -> new AccountDtos.ProfessionalRoleResponse(role.getId(), role.getName(), role.getDescription()))
                .toList();
        boolean setupRequired = Boolean.TRUE.equals(user.getMustChangePassword()) || !Boolean.TRUE.equals(user.getProfileCompleted());
        return new AccountDtos.AccountResponse(
                user.getId(),
                user.getMobile(),
                user.getDisplayName(),
                customerProfile == null ? null : customerProfile.getNickname(),
                user.getAvatarPath(),
                customerProfile == null ? null : customerProfile.getContactPhone(),
                customerProfile == null ? null : customerProfile.getCity(),
                customerProfile == null ? null : customerProfile.getBirthDate(),
                user.getAccountType(),
                user.getAccountStatus(),
                Boolean.TRUE.equals(user.getMustChangePassword()),
                Boolean.TRUE.equals(user.getProfileCompleted()),
                setupRequired,
                profile == null ? null : profile.getPositionText(),
                profile == null ? null : profile.getServiceArea(),
                profile == null ? null : profile.getIntroduction(),
                roles,
                permissions,
                professionalRoles,
                user.getVersion(),
                user.getLastLoginAt(),
                user.getCreatedAt()
        );
    }

    private LocalDate parseBirthDate(String value) {
        String trimmed = value == null ? "" : value.trim();
        if (trimmed.isEmpty()) {
            return null;
        }
        LocalDate parsed;
        try {
            parsed = LocalDate.parse(trimmed);
        } catch (DateTimeParseException ex) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "BIRTH_DATE_INVALID", "出生日期格式不正确");
        }
        if (parsed.isAfter(LocalDate.now())) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "BIRTH_DATE_INVALID", "出生日期不能是未来日期");
        }
        return parsed;
    }

    private String trimToNull(String value) {
        return StringUtils.hasText(value) ? value.trim() : null;
    }
}
