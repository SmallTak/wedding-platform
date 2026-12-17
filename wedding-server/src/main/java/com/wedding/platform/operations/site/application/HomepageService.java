package com.wedding.platform.operations.site.application;

import com.wedding.platform.operations.site.persistence.entity.HomepageCarouselItem.Channel;
import com.wedding.platform.content.collection.persistence.entity.WorkCollection;
import com.wedding.platform.content.collection.persistence.repository.WorkCollectionRepository;
import com.wedding.platform.content.media.persistence.entity.CollectionPhoto;
import com.wedding.platform.content.media.persistence.entity.MediaAsset;
import com.wedding.platform.content.media.persistence.repository.CollectionPhotoRepository;
import com.wedding.platform.content.media.persistence.repository.MediaAssetRepository;
import com.wedding.platform.content.publication.application.PublicCollectionService;
import com.wedding.platform.content.publication.web.PublicCollectionDtos;
import com.wedding.platform.content.shared.ContentVisibility;
import com.wedding.platform.content.shared.PublishStatus;
import com.wedding.platform.content.shared.ReviewStatus;
import com.wedding.platform.operations.feedback.application.PublicFeedbackService;
import com.wedding.platform.operations.feedback.web.PublicFeedbackDtos;
import com.wedding.platform.operations.site.persistence.entity.HomepageCarouselItem;
import com.wedding.platform.operations.site.persistence.entity.HomepageFeature;
import com.wedding.platform.operations.site.persistence.entity.HomepageFeatureTargetType;
import com.wedding.platform.operations.site.persistence.repository.HomepageCarouselItemRepository;
import com.wedding.platform.operations.site.persistence.repository.HomepageFeatureRepository;
import com.wedding.platform.operations.site.web.HomepageDtos;
import com.wedding.platform.platform.audit.AuditLogService;
import com.wedding.platform.platform.web.ApiException;
import com.wedding.platform.system.account.persistence.entity.SystemUser;
import com.wedding.platform.system.account.persistence.repository.SystemUserRepository;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** 首页业务服务，处理首页相关业务逻辑。 */
@Service
public class HomepageService {

    private static final int FEEDBACK_LIMIT = 6;
    private static final int COLLECTION_LIMIT = 6;
    private static final int CAROUSEL_LIMIT = 5;
    private static final int CAROUSEL_CANDIDATE_LIMIT = 300;
    private static final String ACTIVE = "ACTIVE";
    private static final String INACTIVE = "INACTIVE";

    private final HomepageFeatureRepository featureRepository;
    private final HomepageCarouselItemRepository carouselRepository;
    private final CollectionPhotoRepository photoRepository;
    private final MediaAssetRepository assetRepository;
    private final WorkCollectionRepository workCollectionRepository;
    private final PublicCollectionService collectionService;
    private final PublicFeedbackService feedbackService;
    private final SystemUserRepository userRepository;
    private final AuditLogService auditLogService;
    private final HomepageCache homepageCache;
    private final ServiceCatalogService serviceCatalogService;
    private final BrandProfileService brandProfileService;

    /**
     * 构造首页服务。
     *
     * @param featureRepository 特性仓储
     * @param carouselRepository 轮播图仓储
     * @param photoRepository 照片仓储
     * @param assetRepository 资源仓储
     * @param workCollectionRepository 作品作品集仓储
     * @param collectionService 作品集服务
     * @param feedbackService 反馈服务
     * @param userRepository 用户仓储
     * @param auditLogService 审计日志服务
     * @param homepageCache 首页缓存
     * @param serviceCatalogService 服务目录服务
     * @param brandProfileService 品牌资料服务
     */
    public HomepageService(
            HomepageFeatureRepository featureRepository,
            HomepageCarouselItemRepository carouselRepository,
            CollectionPhotoRepository photoRepository,
            MediaAssetRepository assetRepository,
            WorkCollectionRepository workCollectionRepository,
            PublicCollectionService collectionService,
            PublicFeedbackService feedbackService,
            SystemUserRepository userRepository,
            AuditLogService auditLogService,
            HomepageCache homepageCache,
            ServiceCatalogService serviceCatalogService,
            BrandProfileService brandProfileService
    ) {
        this.featureRepository = featureRepository;
        this.carouselRepository = carouselRepository;
        this.photoRepository = photoRepository;
        this.assetRepository = assetRepository;
        this.workCollectionRepository = workCollectionRepository;
        this.collectionService = collectionService;
        this.feedbackService = feedbackService;
        this.userRepository = userRepository;
        this.auditLogService = auditLogService;
        this.homepageCache = homepageCache;
        this.serviceCatalogService = serviceCatalogService;
        this.brandProfileService = brandProfileService;
    }

    /**
     * 查询公开首页。
     *
     * @return 公开首页
     */
    @Transactional(readOnly = true)
    public HomepageDtos.PublicHomepage publicHomepage() {
        return cachedPublicHomepage().body();
    }

    /**
     * 查询cached公开首页。
     *
     * @return 缓存Entry
     */
    @Transactional(readOnly = true)
    public HomepageCache.CacheEntry<HomepageDtos.PublicHomepage> cachedPublicHomepage() {
        return homepageCache.publicHomepage(this::buildPublicHomepage);
    }

    private HomepageDtos.PublicHomepage buildPublicHomepage() {
        List<PublicCollectionDtos.CollectionSummary> collections = collectionService.latestCollections(COLLECTION_LIMIT);
        List<PublicFeedbackDtos.Feedback> feedback = configuredFeedback();
        if (feedback.isEmpty()) {
            feedback = feedbackService.latest(3);
        }
        return new HomepageDtos.PublicHomepage(
                carouselSlides(Channel.WEB),
                carouselSlides(Channel.MINIAPP),
                collections,
                feedback,
                heroPhotos(),
                serviceCatalogService.publicGroups(),
                brandProfileService.publicAbout()
        );
    }

    /**
     * 查询选项。
     *
     * @param adminId 管理端ID
     * @return 特性选项
     */
    @Transactional(readOnly = true)
    public HomepageDtos.FeatureOptions options(Long adminId) {
        requireAdmin(adminId);
        return new HomepageDtos.FeatureOptions(
                feedbackService.latest(100),
                featureRepository.findAllByDeletedFalseOrderByTargetTypeAscPinnedDescSortOrderAscIdAsc()
                        .stream()
                        .filter(feature -> ACTIVE.equals(feature.getStatus()))
                        .map(this::toItem)
                        .toList()
        );
    }

    /**
     * 替换首页。
     *
     * @param adminId 管理端ID
     * @param request 替换特性请求参数
     * @param ipAddress IP地址
     * @return 特性选项
     */
    @Transactional
    public HomepageDtos.FeatureOptions replace(
            Long adminId,
            HomepageDtos.ReplaceFeaturesRequest request,
            String ipAddress
    ) {
        SystemUser admin = requireAdmin(adminId);
        validateItems(request.items());
        Instant now = Instant.now();
        Map<String, HomepageFeature> existingByTarget = new LinkedHashMap<>();
        featureRepository.findAll().forEach(feature -> {
            existingByTarget.put(featureKey(feature.getTargetType(), feature.getTargetId()), feature);
            feature.setStatus(INACTIVE);
            feature.setDeleted(true);
            feature.setDeletedAt(now);
            feature.setUpdatedBy(adminId);
        });
        List<HomepageFeature> features = request.items().stream()
                .map(item -> {
                    HomepageFeature feature = existingByTarget.getOrDefault(
                            featureKey(item.targetType(), item.targetId()),
                            new HomepageFeature());
                    feature.setTargetType(item.targetType());
                    feature.setTargetId(item.targetId());
                    feature.setSortOrder(item.sortOrder());
                    feature.setPinned(item.pinned());
                    feature.setStatus(ACTIVE);
                    if (feature.getCreatedBy() == null) {
                        feature.setCreatedBy(adminId);
                    }
                    feature.setUpdatedBy(adminId);
                    feature.setDeleted(false);
                    feature.setDeletedAt(null);
                    return feature;
                })
                .toList();
        featureRepository.saveAll(existingByTarget.values());
        featureRepository.saveAll(features);
        auditLogService.record(
                adminId,
                admin.getAccountType(),
                "SITE",
                "REPLACE_HOMEPAGE_FEATURES",
                "HOMEPAGE_FEATURE",
                null,
                "Configured " + features.size() + " homepage features",
                ipAddress
        );
        homepageCache.invalidateAfterCommit();
        return options(adminId);
    }

    /**
     * 查询轮播图选项。
     *
     * @param adminId 管理端ID
     * @return 轮播图选项
     */
    @Transactional(readOnly = true)
    public HomepageDtos.CarouselOptions carouselOptions(Long adminId, Channel channel) {
        requireAdmin(adminId);
        return buildCarouselOptions(channel);
    }

    /**
     * 替换轮播图。
     *
     * @param adminId 管理端ID
     * @param request 替换轮播图请求参数
     * @param ipAddress IP地址
     * @return 轮播图选项
     */
    @Transactional
    public HomepageDtos.CarouselOptions replaceCarousel(
            Long adminId,
            Channel channel,
            HomepageDtos.ReplaceCarouselRequest request,
            String ipAddress
    ) {
        SystemUser admin = requireAdmin(adminId);
        validateCarouselItems(channel, request.items());
        Instant now = Instant.now();
        Map<Long, HomepageCarouselItem> existingByPhoto = new LinkedHashMap<>();
        carouselRepository.findAllByChannel(channel).forEach(item -> {
            existingByPhoto.put(item.getPhotoId(), item);
            item.setStatus(INACTIVE);
            item.setDeleted(true);
            item.setDeletedAt(now);
            item.setUpdatedBy(adminId);
        });
        List<HomepageCarouselItem> items = request.items().stream()
                .map(requestItem -> {
                    HomepageCarouselItem item = existingByPhoto.getOrDefault(
                            requestItem.photoId(),
                            new HomepageCarouselItem());
                    item.setChannel(channel);
                    item.setPhotoId(requestItem.photoId());
                    item.setSortOrder(requestItem.sortOrder());
                    item.setFocalX(requestItem.focalX());
                    item.setFocalY(requestItem.focalY());
                    item.setStatus(ACTIVE);
                    if (item.getCreatedBy() == null) {
                        item.setCreatedBy(adminId);
                    }
                    item.setUpdatedBy(adminId);
                    item.setDeleted(false);
                    item.setDeletedAt(null);
                    return item;
                })
                .toList();
        carouselRepository.saveAll(existingByPhoto.values());
        carouselRepository.saveAll(items);
        auditLogService.record(
                adminId,
                admin.getAccountType(),
                "SITE",
                "REPLACE_HOMEPAGE_CAROUSEL",
                "HOMEPAGE_CAROUSEL",
                null,
                "Configured " + items.size() + " " + channel + " homepage carousel photos",
                ipAddress
        );
        homepageCache.invalidateAfterCommit();
        return buildCarouselOptions(channel);
    }

    private List<PublicFeedbackDtos.Feedback> configuredFeedback() {
        List<Long> ids = featureRepository
                .findAllByTargetTypeAndStatusAndDeletedFalseOrderByPinnedDescSortOrderAscIdAsc(
                        HomepageFeatureTargetType.FEEDBACK,
                        ACTIVE)
                .stream()
                .map(HomepageFeature::getTargetId)
                .toList();
        return feedbackService.byIds(ids).stream().limit(FEEDBACK_LIMIT).toList();
    }

    private List<HomepageDtos.CarouselSlide> carouselSlides(Channel channel) {
        List<HomepageDtos.CarouselSlide> configured = configuredCarousel(channel);
        if (!configured.isEmpty()) {
            return configured;
        }
        return automaticCarousel(channel);
    }

    private List<HomepageDtos.CarouselSlide> configuredCarousel(Channel channel) {
        return carouselRepository.findAllByChannelAndStatusAndDeletedFalseOrderBySortOrderAscIdAsc(channel, ACTIVE)
                .stream()
                .map(this::toCarouselItem)
                .filter(HomepageDtos.CarouselItem::valid)
                .limit(CAROUSEL_LIMIT)
                .map(this::toSlide)
                .toList();
    }

    private List<HomepageDtos.CarouselSlide> automaticCarousel(Channel channel) {
        return workCollectionRepository.findHomepageCarouselCandidates(
                        ReviewStatus.APPROVED,
                        PublishStatus.PUBLISHED,
                        ContentVisibility.PUBLIC,
                        PageRequest.of(0, channel == Channel.MINIAPP ? CAROUSEL_CANDIDATE_LIMIT : CAROUSEL_LIMIT))
                .stream()
                .map(this::automaticCarouselItem)
                .filter(item -> item != null && item.valid())
                .filter(item -> acceptsDimensions(channel, item.width(), item.height()))
                .limit(CAROUSEL_LIMIT)
                .map(this::toSlide)
                .toList();
    }

    private HomepageDtos.CarouselOptions buildCarouselOptions(Channel channel) {
        List<WorkCollection> collections = workCollectionRepository.findHomepageCarouselCandidates(
                ReviewStatus.APPROVED,
                PublishStatus.PUBLISHED,
                ContentVisibility.PUBLIC,
                PageRequest.of(0, CAROUSEL_CANDIDATE_LIMIT)
        );
        List<HomepageDtos.CarouselCandidate> candidates = collections.stream()
                .map(this::toCarouselCandidate)
                .filter(candidate -> candidate != null && acceptsDimensions(channel, candidate.width(), candidate.height()))
                .toList();
        List<HomepageDtos.CarouselItem> items = carouselRepository
                .findAllByChannelAndStatusAndDeletedFalseOrderBySortOrderAscIdAsc(channel, ACTIVE)
                .stream()
                .map(this::toCarouselItem)
                .toList();
        return new HomepageDtos.CarouselOptions(candidates, items);
    }

    private boolean acceptsDimensions(Channel channel, Integer width, Integer height) {
        return channel != Channel.MINIAPP || (width != null && height != null && width > 0 && height > width);
    }

    private void validateCarouselItems(Channel channel, List<HomepageDtos.CarouselItemRequest> items) {
        Set<Long> photoIds = new HashSet<>();
        for (HomepageDtos.CarouselItemRequest item : items) {
            if (!photoIds.add(item.photoId())) {
                throw new ApiException(HttpStatus.BAD_REQUEST, "HOMEPAGE_CAROUSEL_DUPLICATE",
                        "The same photo cannot be configured twice");
            }
            var candidate = requirePublicCarouselCandidate(item.photoId());
            if (!acceptsDimensions(channel, candidate.width(), candidate.height())) {
                throw new ApiException(HttpStatus.BAD_REQUEST, "MINIAPP_PORTRAIT_REQUIRED", "小程序轮播仅支持高度大于宽度的竖图");
            }
        }
    }

    private HomepageDtos.CarouselCandidate requirePublicCarouselCandidate(Long photoId) {
        CollectionPhoto photo = photoRepository.findById(photoId)
                .orElseThrow(() -> invalidCarouselTarget(photoId));
        WorkCollection collection = workCollectionRepository.findById(photo.getCollectionId()).orElse(null);
        MediaAsset asset = assetRepository.findById(photo.getAssetId()).orElse(null);
        HomepageDtos.CarouselCandidate candidate = toCarouselCandidate(collection, photo, asset);
        if (candidate == null) {
            throw invalidCarouselTarget(photoId);
        }
        return candidate;
    }

    private HomepageDtos.CarouselCandidate toCarouselCandidate(WorkCollection collection) {
        CollectionPhoto cover = collection.getCoverPhotoId() == null
                ? null
                : photoRepository.findById(collection.getCoverPhotoId()).orElse(null);
        MediaAsset asset = cover == null
                ? null
                : assetRepository.findById(cover.getAssetId()).orElse(null);
        return toCarouselCandidate(collection, cover, asset);
    }

    private HomepageDtos.CarouselCandidate toCarouselCandidate(
            WorkCollection collection,
            CollectionPhoto photo,
            MediaAsset asset
    ) {
        if (carouselInvalidReason(collection, photo, asset) != null) {
            return null;
        }
        return new HomepageDtos.CarouselCandidate(
                photo.getId(),
                collection.getId(),
                collection.getTitle(),
                collection.getDescription(),
                collection.getEventDate(),
                collection.getLocationText(),
                originalImageUrl(photo.getId()),
                publicUrl(asset.getPreviewPath()),
                publicUrl(asset.getThumbnailPath()),
                asset.getWidth(),
                asset.getHeight()
        );
    }

    private HomepageDtos.CarouselItem toCarouselItem(HomepageCarouselItem item) {
        CollectionPhoto photo = photoRepository.findById(item.getPhotoId()).orElse(null);
        WorkCollection collection = photo == null ? null : workCollectionRepository.findById(photo.getCollectionId()).orElse(null);
        MediaAsset asset = photo == null ? null : assetRepository.findById(photo.getAssetId()).orElse(null);
        String invalidReason = carouselInvalidReason(collection, photo, asset);
        if (invalidReason == null && !acceptsDimensions(item.getChannel(), asset.getWidth(), asset.getHeight())) {
            invalidReason = "MINIAPP_PORTRAIT_REQUIRED";
        }
        return new HomepageDtos.CarouselItem(
                item.getId(),
                item.getPhotoId(),
                collection == null ? null : collection.getId(),
                collection == null ? null : collection.getTitle(),
                collection == null ? null : collection.getDescription(),
                collection == null ? null : collection.getEventDate(),
                collection == null ? null : collection.getLocationText(),
                photo == null ? null : originalImageUrl(photo.getId()),
                asset == null ? null : publicUrlOrNull(asset.getPreviewPath()),
                asset == null ? null : publicUrlOrNull(asset.getThumbnailPath()),
                asset == null ? null : asset.getWidth(),
                asset == null ? null : asset.getHeight(),
                item.getSortOrder(),
                item.getFocalX(),
                item.getFocalY(),
                invalidReason == null,
                invalidReason,
                item.getVersion()
        );
    }

    private HomepageDtos.CarouselItem automaticCarouselItem(WorkCollection collection) {
        CollectionPhoto photo = photoRepository
                .findFirstByCollectionIdAndDeletedFalseAndReviewStatusOrderBySortOrderAscIdAsc(
                        collection.getId(), ReviewStatus.APPROVED)
                .orElse(null);
        MediaAsset asset = photo == null
                ? null
                : assetRepository.findById(photo.getAssetId()).orElse(null);
        String invalidReason = carouselInvalidReason(collection, photo, asset);
        if (invalidReason != null) {
            return null;
        }
        return new HomepageDtos.CarouselItem(
                null,
                photo.getId(),
                collection.getId(),
                collection.getTitle(),
                collection.getDescription(),
                collection.getEventDate(),
                collection.getLocationText(),
                originalImageUrl(photo.getId()),
                publicUrl(asset.getPreviewPath()),
                publicUrl(asset.getThumbnailPath()),
                asset.getWidth(),
                asset.getHeight(),
                0,
                java.math.BigDecimal.valueOf(50),
                java.math.BigDecimal.valueOf(50),
                true,
                null,
                null
        );
    }

    private HomepageDtos.CarouselSlide toSlide(HomepageDtos.CarouselItem item) {
        return new HomepageDtos.CarouselSlide(
                item.photoId(),
                item.collectionId(),
                item.collectionTitle(),
                item.description(),
                item.eventDate(),
                item.locationText(),
                item.originalUrl(),
                item.previewUrl(),
                item.thumbnailUrl(),
                item.width(),
                item.height(),
                item.focalX(),
                item.focalY()
        );
    }

    private String carouselInvalidReason(
            WorkCollection collection,
            CollectionPhoto photo,
            MediaAsset asset
    ) {
        if (collection == null
                || Boolean.TRUE.equals(collection.getDeleted())) {
            return "COLLECTION_NOT_AVAILABLE";
        }
        if (collection.getCoverPhotoId() == null) {
            return "COLLECTION_COVER_REQUIRED";
        }
        if (ReviewStatus.APPROVED != collection.getReviewStatus()
                || PublishStatus.PUBLISHED != collection.getPublishStatus()
                || ContentVisibility.PUBLIC != collection.getVisibility()) {
            return "COLLECTION_NOT_PUBLIC";
        }
        if (photo == null
                || !collection.getId().equals(photo.getCollectionId())
                || Boolean.TRUE.equals(photo.getDeleted())
                || ReviewStatus.APPROVED != photo.getReviewStatus()) {
            return "COLLECTION_COVER_REQUIRED";
        }
        if (asset == null
                || Boolean.TRUE.equals(asset.getDeleted())
                || !"SUCCESS".equals(asset.getProcessStatus())
                || asset.getOriginalPath() == null
                || asset.getPreviewPath() == null
                || asset.getThumbnailPath() == null) {
            return "ASSET_NOT_AVAILABLE";
        }
        return null;
    }

    private ApiException invalidCarouselTarget(Long photoId) {
        return new ApiException(HttpStatus.BAD_REQUEST, "HOMEPAGE_CAROUSEL_TARGET_INVALID",
                "Homepage carousel photos must belong to approved, public, published collections: "
                        + photoId);
    }

    private String publicUrl(String relativePath) {
        return "/media/" + relativePath.replace('\\', '/');
    }

    private String publicUrlOrNull(String relativePath) {
        return relativePath == null ? null : publicUrl(relativePath);
    }

    private String originalImageUrl(Long photoId) {
        return "/api/public/images/photos/" + photoId + "/original";
    }

    private void validateItems(List<HomepageDtos.FeatureItemRequest> items) {
        Set<String> uniqueTargets = new HashSet<>();
        int feedbackCount = 0;
        for (HomepageDtos.FeatureItemRequest item : items) {
            String key = item.targetType() + ":" + item.targetId();
            if (!uniqueTargets.add(key)) {
                throw new ApiException(HttpStatus.BAD_REQUEST, "HOMEPAGE_FEATURE_DUPLICATE",
                        "The same homepage target cannot be configured twice");
            }
            if (item.targetType() == HomepageFeatureTargetType.FEEDBACK) {
                feedbackCount++;
                if (!feedbackService.isPublicFeedback(item.targetId())) {
                    throw invalidTarget(item);
                }
            } else {
                throw invalidTarget(item);
            }
        }
        if (feedbackCount > FEEDBACK_LIMIT) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "HOMEPAGE_FEATURE_LIMIT",
                    "Homepage feature limit is 6 feedback items");
        }
    }

    private ApiException invalidTarget(HomepageDtos.FeatureItemRequest item) {
        return new ApiException(HttpStatus.BAD_REQUEST, "HOMEPAGE_FEATURE_TARGET_INVALID",
                "Homepage features must reference currently published public content: "
                        + item.targetType() + " " + item.targetId());
    }

    private boolean isPublicFeature(HomepageFeature feature) {
        return feature.getTargetType() == HomepageFeatureTargetType.FEEDBACK
                && feedbackService.isPublicFeedback(feature.getTargetId());
    }

    private String featureKey(HomepageFeatureTargetType targetType, Long targetId) {
        return targetType + ":" + targetId;
    }

    private HomepageDtos.FeatureItem toItem(HomepageFeature feature) {
        boolean valid = isPublicFeature(feature);
        String title = feature.getTargetType() == HomepageFeatureTargetType.FEEDBACK
                ? feedbackService.adminTitle(feature.getTargetId())
                : null;
        return new HomepageDtos.FeatureItem(
                feature.getId(),
                feature.getTargetType(),
                feature.getTargetId(),
                feature.getSortOrder(),
                feature.getPinned(),
                feature.getVersion(),
                valid,
                valid ? null : "评价已取消公开或所属作品集未公开，首页不会展示",
                title
        );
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

    private List<HomepageDtos.HeroPhoto> heroPhotos() {
        return photoRepository.findAllHeroPhotos().stream()
                .map(photo -> {
                    MediaAsset asset = assetRepository.findById(photo.getAssetId())
                            .filter(a -> !Boolean.TRUE.equals(a.getDeleted()))
                            .filter(a -> "SUCCESS".equals(a.getProcessStatus()))
                            .orElse(null);
                    if (asset == null) {
                        return null;
                    }
                    return new HomepageDtos.HeroPhoto(
                            photo.getId(),
                            photo.getCollectionId(),
                            originalImageUrl(photo.getId()),
                            publicUrl(asset.getPreviewPath()),
                            publicUrl(asset.getThumbnailPath()),
                            asset.getWidth(),
                            asset.getHeight()
                    );
                })
                .filter(photo -> photo != null)
                .toList();
    }
}
