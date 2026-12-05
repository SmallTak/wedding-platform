package com.wedding.platform.operations.site.application;

import com.wedding.platform.content.collection.persistence.repository.ContentCategoryRepository;
import com.wedding.platform.operations.site.persistence.entity.BrandProfile;
import com.wedding.platform.operations.site.persistence.repository.BrandProfileRepository;
import com.wedding.platform.operations.site.web.HomepageDtos;
import com.wedding.platform.platform.audit.AuditLogService;
import com.wedding.platform.platform.web.ApiException;
import com.wedding.platform.system.account.persistence.entity.SystemUser;
import com.wedding.platform.system.account.persistence.repository.SystemUserRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.node.ObjectNode;

import java.util.List;

/** 品牌资料业务服务，处理品牌资料相关业务逻辑。 */
@Service
public class BrandProfileService {

    private static final long PROFILE_ID = 1L;

    private final BrandProfileRepository repository;
    private final ContentCategoryRepository categoryRepository;
    private final SystemUserRepository userRepository;
    private final ObjectMapper mapper;
    private final HomepageCache homepageCache;
    private final AuditLogService auditLogService;

    /**
     * 构造品牌资料服务。
     *
     * @param repository 品牌资料仓储
     * @param categoryRepository 分类仓储
     * @param userRepository 用户仓储
     * @param mapper 对象映射器
     * @param homepageCache 首页缓存
     * @param auditLogService 审计日志服务
     */
    public BrandProfileService(
            BrandProfileRepository repository,
            ContentCategoryRepository categoryRepository,
            SystemUserRepository userRepository,
            ObjectMapper mapper,
            HomepageCache homepageCache,
            AuditLogService auditLogService
    ) {
        this.repository = repository;
        this.categoryRepository = categoryRepository;
        this.userRepository = userRepository;
        this.mapper = mapper;
        this.homepageCache = homepageCache;
        this.auditLogService = auditLogService;
    }

    /**
     * 查询公开关于。
     *
     * @return 关于
     */
    @Transactional(readOnly = true)
    public HomepageDtos.About publicAbout() {
        return toAbout(profile());
    }

    /**
     * 获取品牌资料设置。
     *
     * @param adminId 管理端ID
     * @return 关于设置
     */
    @Transactional(readOnly = true)
    public HomepageDtos.AboutSettings settings(Long adminId) {
        requireAdmin(adminId);
        BrandProfile profile = profile();
        HomepageDtos.About about = toAbout(profile);
        return new HomepageDtos.AboutSettings(about.summary(), about.offerings(), profile.getVersion());
    }

    /**
     * 更新品牌资料。
     *
     * @param adminId 管理端ID
     * @param request 更新关于请求参数
     * @param ipAddress IP地址
     * @return 关于设置
     */
    @Transactional
    public HomepageDtos.AboutSettings update(
            Long adminId,
            HomepageDtos.UpdateAboutRequest request,
            String ipAddress
    ) {
        SystemUser admin = requireAdmin(adminId);
        BrandProfile profile = profile();
        if (!profile.getVersion().equals(request.version())) {
            throw new ApiException(HttpStatus.CONFLICT, "BRAND_PROFILE_VERSION_CONFLICT",
                    "介绍已被其他人修改，请重新加载后再发布");
        }
        String summary = request.summary().trim();
        ObjectNode stored = mapper.createObjectNode();
        stored.put("summary", summary);
        profile.setContentJson(mapper.writeValueAsString(stored));
        profile.setUpdatedBy(adminId);
        repository.saveAndFlush(profile);
        auditLogService.record(
                adminId,
                admin.getAccountType(),
                "SITE",
                "UPDATE_BRAND_PROFILE",
                "BRAND_PROFILE",
                profile.getId(),
                "发布糖诗美学介绍",
                ipAddress
        );
        homepageCache.invalidateAfterCommit();
        return new HomepageDtos.AboutSettings(summary, offerings(), profile.getVersion());
    }

    private HomepageDtos.About toAbout(BrandProfile profile) {
        return new HomepageDtos.About(readSummary(profile), offerings());
    }

    private String readSummary(BrandProfile profile) {
        JsonNode summary = mapper.readTree(profile.getContentJson()).get("summary");
        return summary == null || summary.isNull() ? "" : summary.asText().trim();
    }

    private List<HomepageDtos.Offering> offerings() {
        return categoryRepository.findActiveHierarchy().stream()
                .map(category -> new HomepageDtos.Offering(category.getId(), category.getName()))
                .toList();
    }

    private BrandProfile profile() {
        return repository.findById(PROFILE_ID)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "BRAND_PROFILE_NOT_FOUND",
                        "糖诗美学介绍还没有准备好"));
    }

    private SystemUser requireAdmin(Long adminId) {
        SystemUser admin = userRepository.findById(adminId)
                .filter(user -> !Boolean.TRUE.equals(user.getDeleted()))
                .filter(user -> "ACTIVE".equals(user.getAccountStatus()))
                .orElseThrow(() -> new ApiException(HttpStatus.UNAUTHORIZED, "ACCOUNT_NOT_FOUND",
                        "Account is not available"));
        if (!"ADMIN".equals(admin.getAccountType())) {
            throw new ApiException(HttpStatus.FORBIDDEN, "HOMEPAGE_ACCESS_DENIED",
                    "Only administrators can configure the public homepage");
        }
        return admin;
    }
}
