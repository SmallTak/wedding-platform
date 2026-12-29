package com.wedding.platform.content.publication.application;

import com.wedding.platform.content.collection.persistence.entity.CollectionCreator;
import com.wedding.platform.content.collection.persistence.entity.CollectionTag;
import com.wedding.platform.content.collection.persistence.entity.ContentCategory;
import com.wedding.platform.content.collection.persistence.entity.ContentTag;
import com.wedding.platform.content.collection.persistence.entity.WorkCollection;
import com.wedding.platform.content.collection.persistence.repository.CollectionCreatorRepository;
import com.wedding.platform.content.collection.persistence.repository.CollectionTagRepository;
import com.wedding.platform.content.collection.persistence.repository.ContentCategoryRepository;
import com.wedding.platform.content.collection.persistence.repository.ContentTagRepository;
import com.wedding.platform.content.collection.persistence.repository.WorkCollectionRepository;
import com.wedding.platform.content.media.persistence.entity.CollectionPhoto;
import com.wedding.platform.content.media.persistence.entity.MediaAsset;
import com.wedding.platform.content.media.persistence.repository.CollectionPhotoRepository;
import com.wedding.platform.content.media.persistence.repository.MediaAssetRepository;
import com.wedding.platform.content.publication.web.PublicAccessDtos;
import com.wedding.platform.content.publication.web.PublicCollectionDtos;
import com.wedding.platform.customer.favorite.CustomerFavoriteRepository;
import com.wedding.platform.content.shared.ContentVisibility;
import com.wedding.platform.content.shared.PublishStatus;
import com.wedding.platform.content.shared.ReviewStatus;
import com.wedding.platform.platform.web.ApiException;
import com.wedding.platform.system.account.persistence.entity.ProfessionalRole;
import com.wedding.platform.system.account.persistence.entity.SystemUser;
import com.wedding.platform.system.account.persistence.repository.SystemUserRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/** 公开作品集业务服务，处理公开作品集相关业务逻辑。 */
@Service
public class PublicCollectionService {

    private static final int MAX_PAGE_SIZE = 60;

    private final WorkCollectionRepository collectionRepository;
    private final ContentCategoryRepository categoryRepository;
    private final ContentTagRepository tagRepository;
    private final CollectionTagRepository collectionTagRepository;
    private final CollectionCreatorRepository collectionCreatorRepository;
    private final CollectionPhotoRepository photoRepository;
    private final MediaAssetRepository assetRepository;
    private final SystemUserRepository userRepository;
    private final PublicContentAccessService contentAccessService;
    private final CustomerFavoriteRepository favoriteRepository;

    /**
     * 构造公开作品集服务。
     *
     * @param collectionRepository 作品集仓储
     * @param categoryRepository 分类仓储
     * @param tagRepository 标签仓储
     * @param collectionTagRepository 作品集标签仓储
     * @param collectionCreatorRepository 作品集创作者仓储
     * @param photoRepository 照片仓储
     * @param assetRepository 资源仓储
     * @param userRepository 用户仓储
     * @param contentAccessService 内容访问服务
     * @param favoriteRepository 收藏仓储
     */
    public PublicCollectionService(
            WorkCollectionRepository collectionRepository,
            ContentCategoryRepository categoryRepository,
            ContentTagRepository tagRepository,
            CollectionTagRepository collectionTagRepository,
            CollectionCreatorRepository collectionCreatorRepository,
            CollectionPhotoRepository photoRepository,
            MediaAssetRepository assetRepository,
            SystemUserRepository userRepository,
            PublicContentAccessService contentAccessService,
            CustomerFavoriteRepository favoriteRepository
    ) {
        this.collectionRepository = collectionRepository;
        this.categoryRepository = categoryRepository;
        this.tagRepository = tagRepository;
        this.collectionTagRepository = collectionTagRepository;
        this.collectionCreatorRepository = collectionCreatorRepository;
        this.photoRepository = photoRepository;
        this.assetRepository = assetRepository;
        this.userRepository = userRepository;
        this.contentAccessService = contentAccessService;
        this.favoriteRepository = favoriteRepository;
    }

    /**
     * 查询分类。
     *
     * @return 分类汇总列表
     */
    @Transactional(readOnly = true)
    public List<PublicCollectionDtos.CategorySummary> categories() {
        return categoryRepository.findActiveHierarchy().stream()
                .map(category -> new PublicCollectionDtos.CategorySummary(category.getId(), category.getName(), null, true))
                .toList();
    }

    /**
     * 查询作品集。
     *
     * @param page 页码（从 0 开始）
     * @param size 每页条数
     * @param keyword 搜索关键词
     * @param categoryId 分类ID
     * @return 作品集分页结果
     */
    @Transactional(readOnly = true)
    public PublicCollectionDtos.CollectionPage collections(
            int page,
            int size,
            String keyword,
            Long categoryId
    ) {
        if (page < 0 || size < 1 || size > MAX_PAGE_SIZE) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "PAGE_INVALID",
                    "Page must be at least 0 and size must be between 1 and " + MAX_PAGE_SIZE);
        }
        Page<WorkCollection> result = collectionRepository.findPublicCollections(
                PublishStatus.PUBLISHED,
                ContentVisibility.PUBLIC,
                categoryId,
                trimToNull(keyword),
                PageRequest.of(page, size)
        );
        return new PublicCollectionDtos.CollectionPage(
                result.getContent().stream().map(this::toSummary).toList(),
                result.getNumber(),
                result.getSize(),
                result.getTotalElements(),
                result.getTotalPages()
        );
    }

    /**
     * 查询最新作品集。
     *
     * @param size 每页条数
     * @return 作品集汇总列表
     */
    @Transactional(readOnly = true)
    public List<PublicCollectionDtos.CollectionSummary> latestCollections(int size) {
        int limitedSize = Math.max(1, Math.min(size, MAX_PAGE_SIZE));
        return collectionRepository.findLatestPublicCollections(
                        PublishStatus.PUBLISHED,
                        ContentVisibility.PUBLIC,
                        PageRequest.of(0, limitedSize))
                .stream()
                .map(this::toSummary)
                .toList();
    }

    /**
     * 按ID列表查询作品集。
     *
     * @param ids ID列表
     * @return 作品集汇总列表
     */
    @Transactional(readOnly = true)
    public List<PublicCollectionDtos.CollectionSummary> collectionsByIds(List<Long> ids) {
        if (ids.isEmpty()) {
            return List.of();
        }
        Map<Long, WorkCollection> byId = collectionRepository.findAllById(ids).stream()
                .filter(collection -> !Boolean.TRUE.equals(collection.getDeleted()))
                .filter(collection -> PublishStatus.PUBLISHED == collection.getPublishStatus())
                .filter(collection -> ContentVisibility.PUBLIC == collection.getVisibility())
                .collect(Collectors.toMap(WorkCollection::getId, Function.identity()));
        return ids.stream()
                .map(byId::get)
                .filter(collection -> collection != null)
                .map(this::toSummary)
                .toList();
    }

    /**
     * 判断是否公开作品集。
     *
     * @param collectionId 作品集ID
     * @return 判断结果
     */
    @Transactional(readOnly = true)
    public boolean isPublicCollection(Long collectionId) {
        return collectionRepository.findByIdAndDeletedFalseAndPublishStatusAndVisibility(
                        collectionId,
                        PublishStatus.PUBLISHED,
                        ContentVisibility.PUBLIC)
                .isPresent();
    }

    /**
     * 查询作品集。
     *
     * @param collectionId 作品集ID
     * @param accessToken 访问令牌
     * @return 作品集详情
     */
    @Transactional(readOnly = true)
    public PublicCollectionDtos.CollectionDetail collection(Long collectionId, String accessToken) {
        WorkCollection collection = collectionRepository
                .findByIdAndDeletedFalseAndPublishStatus(collectionId, PublishStatus.PUBLISHED)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "PUBLIC_COLLECTION_NOT_FOUND",
                        "Published collection was not found"));
        requireAccess(collection, accessToken);
        List<CollectionPhoto> photos = photoRepository
                .findAllByCollectionIdAndDeletedFalseAndReviewStatusOrderBySortOrderAscIdAsc(
                        collectionId,
                        ReviewStatus.APPROVED
                );
        Map<Long, MediaAsset> assets = assetRepository.findAllById(
                        photos.stream().map(CollectionPhoto::getAssetId).toList())
                .stream()
                .collect(Collectors.toMap(MediaAsset::getId, Function.identity()));
        List<PublicCollectionDtos.PublicPhoto> publicPhotos = photos.stream()
                .map(photo -> {
                    MediaAsset asset = assets.get(photo.getAssetId());
                    if (asset == null) {
                        return null;
                    }
                    return new PublicCollectionDtos.PublicPhoto(
                            photo.getId(),
                            asset.getWidth(),
                            asset.getHeight(),
                            originalImageUrl(photo.getId()),
                            publicUrl(asset.getPreviewPath()),
                            publicUrl(asset.getThumbnailPath()),
                            photo.getSortOrder(),
                            photo.getCompareGroup(),
                            photo.getCompareRole()
                    );
                })
                .filter(photo -> photo != null)
                .toList();
        boolean inquirySourceAvailable = Boolean.FALSE.equals(collection.getDeleted())
                && collection.getVisibility() == ContentVisibility.PUBLIC
                && collection.getPublishStatus() == PublishStatus.PUBLISHED
                && collection.getReviewStatus() == ReviewStatus.APPROVED;
        String heroPhotoUrl = photos.stream()
                .filter(photo -> photo.getId().equals(collection.getHeroPhotoId()))
                .map(photo -> assets.get(photo.getAssetId()))
                .filter(asset -> asset != null && Boolean.FALSE.equals(asset.getDeleted())
                        && "SUCCESS".equals(asset.getProcessStatus()))
                .map(MediaAsset::getPreviewPath)
                .filter(path -> path != null && !path.isBlank())
                .map(this::publicUrl)
                .findFirst().orElse(null);
        return new PublicCollectionDtos.CollectionDetail(
                toSummary(collection, heroPhotoUrl), publicPhotos, inquirySourceAvailable, afterLine(collection));
    }

    /**
     * 解锁公开作品集。
     *
     * @param collectionId 作品集ID
     * @param request 访问请求参数
     * @param clientAddress 客户端地址
     * @return Issued会话
     */
    @Transactional
    public PublicContentAccessService.IssuedSession unlock(
            Long collectionId,
            PublicAccessDtos.AccessRequest request,
            String clientAddress
    ) {
        WorkCollection collection = collectionRepository
                .findByIdAndDeletedFalseAndPublishStatus(collectionId, PublishStatus.PUBLISHED)
                .filter(item -> ContentVisibility.PASSWORD == item.getVisibility())
                .orElseThrow(() -> new ApiException(HttpStatus.UNAUTHORIZED, "CONTENT_ACCESS_INVALID",
                        "The access password is incorrect"));
        return contentAccessService.unlock(
                PublicContentAccessService.ContentType.COLLECTION,
                collectionId,
                collection.getVersion(),
                collection.getAccessPasswordHash(),
                request.password(),
                clientAddress
        );
    }

    /** 作品写了用作品的一句，没写用分类默认，都没有就不浮字。 */
    private String afterLine(WorkCollection collection) {
        if (StringUtils.hasText(collection.getAfterLine())) {
            return collection.getAfterLine().trim();
        }
        return categoryRepository.findById(collection.getCategoryId())
                .map(ContentCategory::getAfterLine)
                .filter(StringUtils::hasText)
                .map(String::trim)
                .orElse(null);
    }

    private PublicCollectionDtos.CollectionSummary toSummary(WorkCollection collection) {
        return toSummary(collection, null);
    }

    private PublicCollectionDtos.CollectionSummary toSummary(WorkCollection collection, String heroPhotoUrl) {
        ContentCategory category = categoryRepository.findById(collection.getCategoryId()).orElse(null);
        PublicCollectionDtos.CategorySummary categorySummary = category == null
                ? null
                : new PublicCollectionDtos.CategorySummary(category.getId(), category.getName(), category.getParentId(), true);

        List<CollectionTag> tagRelations = collectionTagRepository.findAllByCollectionId(collection.getId());
        Map<Long, ContentTag> tagsById = tagRepository.findAllById(tagRelations.stream()
                        .map(relation -> relation.getId().getTagId())
                        .toList())
                .stream()
                .collect(Collectors.toMap(ContentTag::getId, Function.identity()));
        List<PublicCollectionDtos.TagSummary> tags = tagRelations.stream()
                .map(relation -> tagsById.get(relation.getId().getTagId()))
                .filter(tag -> tag != null && !Boolean.TRUE.equals(tag.getDeleted()))
                .sorted(Comparator.comparing(ContentTag::getSortOrder).thenComparing(ContentTag::getId))
                .map(tag -> new PublicCollectionDtos.TagSummary(tag.getId(), tag.getName()))
                .toList();

        List<CollectionCreator> creatorRelations = collectionCreatorRepository.findAllByCollectionId(
                collection.getId());
        Map<Long, SystemUser> users = new HashMap<>();
        userRepository.findAllById(creatorRelations.stream()
                        .map(relation -> relation.getId().getCreatorUserId())
                        .toList())
                .forEach(user -> users.put(user.getId(), user));
        List<PublicCollectionDtos.CreatorSummary> creators = creatorRelations.stream()
                .map(relation -> users.get(relation.getId().getCreatorUserId()))
                .filter(user -> user != null
                        && !Boolean.TRUE.equals(user.getDeleted())
                        && "ACTIVE".equals(user.getAccountStatus()))
                .map(user -> new PublicCollectionDtos.CreatorSummary(
                        user.getId(),
                        user.getDisplayName(),
                        user.getProfessionalRoles().stream()
                                .filter(role -> !Boolean.TRUE.equals(role.getDeleted()))
                                .sorted(Comparator.comparing(ProfessionalRole::getSortOrder))
                                .map(ProfessionalRole::getName)
                                .toList()
                ))
                .toList();

        String coverOriginalUrl = null;
        String coverPreviewUrl = null;
        String coverThumbnailUrl = null;
        if (collection.getCoverPhotoId() != null) {
            CollectionPhoto cover = photoRepository
                    .findByIdAndCollectionIdAndDeletedFalse(collection.getCoverPhotoId(), collection.getId())
                    .filter(photo -> ReviewStatus.APPROVED == photo.getReviewStatus())
                    .orElse(null);
            if (cover != null) {
                MediaAsset asset = assetRepository.findById(cover.getAssetId()).orElse(null);
                if (asset != null) {
                    coverOriginalUrl = originalImageUrl(cover.getId());
                    coverPreviewUrl = publicUrl(asset.getPreviewPath());
                    coverThumbnailUrl = publicUrl(asset.getThumbnailPath());
                }
            }
        }

        return new PublicCollectionDtos.CollectionSummary(
                collection.getId(),
                collection.getTitle(),
                collection.getDescription(),
                collection.getEventDate(),
                collection.getRegionCode(),
                collection.getLocationText(),
                categorySummary,
                tags,
                coverOriginalUrl,
                coverPreviewUrl,
                coverThumbnailUrl,
                collection.getCoverFocusX(),
                collection.getCoverFocusY(),
                heroPhotoUrl,
                collection.getPublishedAt(),
                collection.getFeatured(),
                collection.getPinned(),
                creators,
                favoriteRepository.countByCollectionIdAndDeletedFalse(collection.getId()),
                photoRepository.existsByCollectionIdAndDeletedFalseAndCompareGroupIsNotNull(collection.getId())
        );
    }

    private String trimToNull(String value) {
        return StringUtils.hasText(value) ? value.trim() : null;
    }

    private String publicUrl(String relativePath) {
        return "/media/" + relativePath.replace('\\', '/');
    }

    private String originalImageUrl(Long photoId) {
        return "/api/public/images/photos/" + photoId + "/original";
    }

    private void requireAccess(WorkCollection collection, String accessToken) {
        if (ContentVisibility.PUBLIC == collection.getVisibility()) {
            return;
        }
        if (ContentVisibility.PASSWORD == collection.getVisibility()) {
            if (contentAccessService.isValid(
                    accessToken,
                    PublicContentAccessService.ContentType.COLLECTION,
                    collection.getId(),
                    collection.getVersion())) {
                return;
            }
            throw new ApiException(HttpStatus.UNAUTHORIZED, "CONTENT_ACCESS_REQUIRED",
                    "An access password is required");
        }
        throw new ApiException(HttpStatus.NOT_FOUND, "PUBLIC_COLLECTION_NOT_FOUND",
                "Published collection was not found");
    }
}
