package com.wedding.platform.operations.site.application;

import com.wedding.platform.content.collection.persistence.repository.ContentCategoryRepository;
import com.wedding.platform.operations.inquiry.persistence.entity.InquiryActivityType;
import com.wedding.platform.operations.inquiry.web.InquiryDtos;
import com.wedding.platform.operations.site.persistence.entity.HomepageServiceCatalog;
import com.wedding.platform.operations.site.persistence.repository.HomepageServiceCatalogRepository;
import com.wedding.platform.operations.site.web.ServiceCatalogDtos;
import com.wedding.platform.platform.audit.AuditLogService;
import com.wedding.platform.platform.web.ApiException;
import com.wedding.platform.system.account.persistence.repository.SystemUserRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.ObjectMapper;

import java.time.Instant;
import java.util.*;
import java.util.stream.Collectors;
import java.util.function.Function;

/** 服务目录业务服务，处理服务目录相关业务逻辑。 */
@Service
public class ServiceCatalogService {
    private final HomepageServiceCatalogRepository repository;
    private final ContentCategoryRepository categoryRepository;
    private final SystemUserRepository userRepository;
    private final ObjectMapper mapper;
    private final HomepageCache homepageCache;
    private final AuditLogService auditLog;

    /**
     * 构造服务目录服务。
     *
     * @param repository 首页服务目录仓储
     * @param categoryRepository 分类仓储
     * @param userRepository 用户仓储
     * @param mapper 对象映射器
     * @param homepageCache 首页缓存
     * @param auditLog 审计日志
     */
    public ServiceCatalogService(HomepageServiceCatalogRepository repository,
            ContentCategoryRepository categoryRepository, SystemUserRepository userRepository,
            ObjectMapper mapper, HomepageCache homepageCache, AuditLogService auditLog) {
        this.repository = repository;
        this.categoryRepository = categoryRepository;
        this.userRepository = userRepository;
        this.mapper = mapper;
        this.homepageCache = homepageCache;
        this.auditLog = auditLog;
    }

    /**
     * 获取服务目录设置。
     *
     * @param adminId 管理端ID
     * @return 设置
     */
    @Transactional(readOnly = true)
    public ServiceCatalogDtos.Settings settings(Long adminId) {
        requireAdmin(adminId);
        return toSettings(catalog());
    }

    /**
     * 查询公开分组。
     *
     * @return 分组列表
     */
    @Transactional(readOnly = true)
    public List<ServiceCatalogDtos.Group> publicGroups() {
        Set<Long> activeCategories = categoryRepository
                .findActiveHierarchy()
                .stream().map(category -> category.getId()).collect(Collectors.toSet());
        return resolvedGroups(catalog()).stream().filter(ServiceCatalogDtos.Group::visible)
                .map(group -> new ServiceCatalogDtos.Group(group.id(), group.label(), group.english(),
                        group.description(), true,
                        group.categoryIds().stream().filter(activeCategories::contains).toList(),
                        group.options().stream().filter(ServiceCatalogDtos.Item::visible)
                                .filter(item -> item.categoryId() == null || activeCategories.contains(item.categoryId())).toList()))
                .toList();
    }

    /**
     * 查询参考分类。
     *
     * @param categoryId 分类ID
     * @return 是否成功
     */
    @Transactional(readOnly = true)
    public boolean referencesCategory(Long categoryId) {
        return groups(catalog()).stream().anyMatch(group -> group.categoryIds().contains(categoryId)
                || group.options().stream().anyMatch(item -> categoryId.equals(item.categoryId())));
    }

    /**
     * 更新服务目录。
     *
     * @param adminId 管理端ID
     * @param request 更新请求参数
     * @param ip IP地址
     * @return 设置
     */
    @Transactional
    public ServiceCatalogDtos.Settings update(Long adminId, ServiceCatalogDtos.UpdateRequest request, String ip) {
        requireAdmin(adminId);
        HomepageServiceCatalog catalog = catalog();
        if (!catalog.getVersion().equals(request.version())) {
            throw new ApiException(HttpStatus.CONFLICT, "VERSION_CONFLICT", "服务配置已被其他人修改，请重新加载后再发布");
        }
        validate(request.groups(), groups(catalog()));
        List<ServiceCatalogDtos.Group> normalized = request.groups().stream().map(group ->
                new ServiceCatalogDtos.Group(group.id(), group.label().trim(), group.english().trim(),
                        group.description().trim(), group.visible(), List.copyOf(group.categoryIds()),
                        group.options().stream().map(item -> new ServiceCatalogDtos.Item(item.id(),
                                item.label().trim(), item.value(), item.visible(), item.categoryId())).toList())).toList();
        catalog.setContentJson(mapper.writeValueAsString(normalized));
        catalog.setUpdatedBy(adminId);
        catalog.setUpdatedAt(Instant.now());
        repository.saveAndFlush(catalog);
        auditLog.record(adminId, "ADMIN", "SITE", "UPDATE_SERVICES", "HOMEPAGE_SERVICE_CATALOG", 1L,
                "发布服务板块配置，共 " + normalized.size() + " 个板块", ip);
        homepageCache.invalidateAfterCommit();
        return toSettings(catalog);
    }

    private void validate(List<ServiceCatalogDtos.Group> requested, List<ServiceCatalogDtos.Group> existing) {
        Set<String> groupIds = new HashSet<>();
        Set<String> itemIds = new HashSet<>();
        Set<Long> categoryIds = categoryRepository.findAllByDeletedFalseOrderBySortOrderAscCreatedAtAsc()
                .stream().map(category -> category.getId()).collect(Collectors.toSet());
        for (var group : requested) {
            if (!groupIds.add(group.id())) invalid("板块标识重复，请重新加载后重试");
            if (new HashSet<>(group.categoryIds()).size() != group.categoryIds().size()) invalid("同一板块不能重复关联分类");
            if (!categoryIds.containsAll(group.categoryIds())) invalid("关联分类已删除或不存在，请移除后重试");
            for (var item : group.options()) {
                if (!itemIds.add(item.id())) invalid("服务项目标识重复，请重新加载后重试");
                if (item.categoryId() != null) {
                    var category = categoryRepository.findByIdAndDeletedFalse(item.categoryId())
                            .orElseThrow(() -> new ApiException(HttpStatus.BAD_REQUEST, "SERVICE_CONFIG_INVALID", "服务项目关联的分类不存在"));
                    if (!group.categoryIds().contains(category.getId())
                            && (category.getParentId() == null || !group.categoryIds().contains(category.getParentId()))) {
                        invalid("服务项目必须属于本板块关联的分类");
                    }
                }
            }
        }
        // Retire published configuration by hiding it, keeping IDs and history available.
        for (var old : existing) {
            var group = requested.stream().filter(item -> item.id().equals(old.id())).findFirst()
                    .orElseThrow(() -> new ApiException(HttpStatus.BAD_REQUEST, "SERVICE_CONFIG_INVALID", "已有板块不能直接移除，请使用隐藏"));
            Set<String> retained = group.options().stream().map(ServiceCatalogDtos.Item::id).collect(Collectors.toSet());
            if (!retained.containsAll(old.options().stream().map(ServiceCatalogDtos.Item::id).toList())) {
                invalid("已有服务项目不能直接移除，请使用隐藏");
            }
        }
    }

    private void invalid(String message) {
        throw new ApiException(HttpStatus.BAD_REQUEST, "SERVICE_CONFIG_INVALID", message);
    }

    private HomepageServiceCatalog catalog() {
        return repository.findById(1L).orElseThrow(() ->
                new ApiException(HttpStatus.SERVICE_UNAVAILABLE, "SERVICE_CONFIG_UNAVAILABLE", "服务配置暂不可用"));
    }

    private List<ServiceCatalogDtos.Group> groups(HomepageServiceCatalog catalog) {
        return mapper.readValue(catalog.getContentJson(), new TypeReference<List<ServiceCatalogDtos.Group>>() { });
    }

    private List<ServiceCatalogDtos.Group> resolvedGroups(HomepageServiceCatalog catalog) {
        var categories = categoryRepository.findAllByDeletedFalseOrderBySortOrderAscCreatedAtAsc().stream()
                .collect(Collectors.toMap(com.wedding.platform.content.collection.persistence.entity.ContentCategory::getId, Function.identity()));
        return groups(catalog).stream().map(group -> {
            var items = group.options().stream().map(item -> {
                var category = categories.get(item.categoryId());
                return new ServiceCatalogDtos.Item(item.id(), category == null ? item.label() : category.getName(),
                        item.value(), item.visible(), item.categoryId());
            }).toList();
            return new ServiceCatalogDtos.Group(group.id(), group.label(), group.english(),
                    group.description(), group.visible(), group.categoryIds(), items);
        }).toList();
    }

    private ServiceCatalogDtos.Settings toSettings(HomepageServiceCatalog catalog) {
        Map<String, List<InquiryDtos.Option>> activityGroups = new LinkedHashMap<>();
        for (InquiryActivityType type : InquiryActivityType.values()) {
            activityGroups.computeIfAbsent(type.group(), ignored -> new ArrayList<>())
                    .add(new InquiryDtos.Option(type.name(), type.label()));
        }
        return new ServiceCatalogDtos.Settings(catalog.getVersion(), resolvedGroups(catalog),
                categoryRepository.findAllByDeletedFalseOrderBySortOrderAscCreatedAtAsc().stream()
                        .map(category -> new ServiceCatalogDtos.Category(category.getId(), category.getName(), category.getStatus(),
                                null, true)).toList(),
                activityGroups.entrySet().stream().map(entry -> new InquiryDtos.ActivityGroup(entry.getKey(), entry.getValue())).toList());
    }

    private void requireAdmin(Long adminId) {
        var admin = userRepository.findById(adminId)
                .filter(user -> !Boolean.TRUE.equals(user.getDeleted()) && "ACTIVE".equals(user.getAccountStatus()))
                .orElseThrow(() -> new ApiException(HttpStatus.UNAUTHORIZED, "ACCOUNT_NOT_FOUND", "Account is not available"));
        if (!"ADMIN".equals(admin.getAccountType())) {
            throw new ApiException(HttpStatus.FORBIDDEN, "HOMEPAGE_ACCESS_DENIED", "Only administrators can configure services");
        }
    }
}
