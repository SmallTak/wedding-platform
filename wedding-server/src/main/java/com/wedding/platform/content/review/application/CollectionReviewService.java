package com.wedding.platform.content.review.application;

import com.wedding.platform.content.collection.application.CollectionService;
import com.wedding.platform.content.collection.persistence.entity.ContentCategory;
import com.wedding.platform.content.collection.persistence.entity.WorkCollection;
import com.wedding.platform.content.collection.persistence.repository.ContentCategoryRepository;
import com.wedding.platform.content.collection.persistence.repository.WorkCollectionRepository;
import com.wedding.platform.content.media.application.CollectionPhotoService;
import com.wedding.platform.content.media.persistence.entity.CollectionPhoto;
import com.wedding.platform.content.media.persistence.entity.MediaAsset;
import com.wedding.platform.content.media.persistence.repository.CollectionPhotoRepository;
import com.wedding.platform.content.media.persistence.repository.MediaAssetRepository;
import com.wedding.platform.content.publication.application.PublicContentAccessService;
import com.wedding.platform.content.review.web.ReviewDtos;
import com.wedding.platform.content.review.persistence.entity.ReviewItem;
import com.wedding.platform.content.review.persistence.entity.ReviewItemStatus;
import com.wedding.platform.content.review.persistence.entity.ReviewItemType;
import com.wedding.platform.content.review.persistence.entity.ReviewTargetType;
import com.wedding.platform.content.shared.ContentVisibility;
import com.wedding.platform.content.shared.PublishStatus;
import com.wedding.platform.content.shared.ReviewStatus;
import com.wedding.platform.operations.notification.application.UserNotificationService;
import com.wedding.platform.operations.notification.persistence.entity.UserNotificationRelatedType;
import com.wedding.platform.operations.notification.persistence.entity.UserNotificationType;
import com.wedding.platform.operations.site.application.HomepageCache;
import com.wedding.platform.platform.audit.AuditLogService;
import com.wedding.platform.platform.web.ApiException;
import com.wedding.platform.system.account.persistence.entity.SystemUser;
import com.wedding.platform.system.account.persistence.repository.SystemUserRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.Instant;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;

/** 作品集审核业务服务，处理作品集审核相关业务逻辑。 */
@Service
public class CollectionReviewService {

    private static final int MAX_PAGE_SIZE = 100;

    private final WorkCollectionRepository collectionRepository;
    private final CollectionPhotoRepository photoRepository;
    private final MediaAssetRepository assetRepository;
    private final ContentCategoryRepository categoryRepository;
    private final SystemUserRepository userRepository;
    private final com.wedding.platform.content.collection.persistence.repository.CollectionCreatorRepository
            collectionCreatorRepository;
    private final CollectionService collectionService;
    private final CollectionPhotoService photoService;
    private final AuditLogService auditLogService;
    private final ReviewRevisionService reviewRevisionService;
    private final PublicContentAccessService contentAccessService;
    private final UserNotificationService notificationService;
    private final HomepageCache homepageCache;

    /**
     * 构造作品集审核服务。
     *
     * @param collectionRepository 作品集仓储
     * @param photoRepository 照片仓储
     * @param assetRepository 资源仓储
     * @param categoryRepository 分类仓储
     * @param userRepository 用户仓储
     * @param collectionCreatorRepository 作品集创作者仓储
     * @param collectionService 作品集服务
     * @param photoService 照片服务
     * @param auditLogService 审计日志服务
     * @param reviewRevisionService 审核修订服务
     * @param contentAccessService 内容访问服务
     * @param notificationService 通知服务
     * @param homepageCache 首页缓存
     */
    public CollectionReviewService(
            WorkCollectionRepository collectionRepository,
            CollectionPhotoRepository photoRepository,
            MediaAssetRepository assetRepository,
            ContentCategoryRepository categoryRepository,
            SystemUserRepository userRepository,
            com.wedding.platform.content.collection.persistence.repository.CollectionCreatorRepository
                    collectionCreatorRepository,
            CollectionService collectionService,
            CollectionPhotoService photoService,
            AuditLogService auditLogService,
            ReviewRevisionService reviewRevisionService,
            PublicContentAccessService contentAccessService,
            UserNotificationService notificationService,
            HomepageCache homepageCache
    ) {
        this.collectionRepository = collectionRepository;
        this.photoRepository = photoRepository;
        this.assetRepository = assetRepository;
        this.categoryRepository = categoryRepository;
        this.userRepository = userRepository;
        this.collectionCreatorRepository = collectionCreatorRepository;
        this.collectionService = collectionService;
        this.photoService = photoService;
        this.auditLogService = auditLogService;
        this.reviewRevisionService = reviewRevisionService;
        this.contentAccessService = contentAccessService;
        this.notificationService = notificationService;
        this.homepageCache = homepageCache;
    }

    /**
     * 提交作品集审核。
     *
     * @param operatorId operatorID
     * @param collectionId 作品集ID
     * @param request 版本请求参数
     * @param ipAddress IP地址
     * @return 审核详情响应
     */
    @Transactional
    public ReviewDtos.ReviewDetailResponse submit(
            Long operatorId,
            Long collectionId,
            ReviewDtos.VersionRequest request,
            String ipAddress
    ) {
        SystemUser actor = getActor(operatorId);
        WorkCollection collection = getCollection(collectionId);
        requireAccess(actor, collection);
        requireEditable(collection);
        requireVersion(collection, request.version());
        if (ReviewStatus.PENDING == collection.getReviewStatus()) {
            throw new ApiException(HttpStatus.CONFLICT, "COLLECTION_ALREADY_PENDING",
                    "The collection is already pending review");
        }

        List<CollectionPhoto> photos = activePhotos(collectionId);
        // 补位前保留历史内容，避免将新封面作为旧版已审值。
        reviewRevisionService.ensureCollectionBaseline(collection, photos);
        requireSubmissionReady(collection, photos);
        if (collection.getReviewStatus() == ReviewStatus.DRAFT
                && reviewRevisionService.matchesApprovedCollection(collection, photos)) {
            collection.setReviewStatus(ReviewStatus.APPROVED);
            collection.setPublishStatus(PublishStatus.READY);
            collection.setRejectionReason(null);
            saveCollection(collection, operatorId);
            auditLogService.record(operatorId, actor.getAccountType(), "COLLECTION_REVIEW", "RESTORE_APPROVED",
                    "WORK_COLLECTION", collectionId, "Restored unchanged approved content", ipAddress);
            return detail(operatorId, collectionId);
        }
        reviewRevisionService.submitCollection(collection, photos, operatorId);
        Instant now = Instant.now();
        for (CollectionPhoto photo : photos) {
            if (ReviewStatus.DRAFT == photo.getReviewStatus()
                    || ReviewStatus.REJECTED == photo.getReviewStatus()) {
                photo.setReviewStatus(ReviewStatus.PENDING);
                photo.setRejectionReason(null);
                photo.setSubmittedAt(now);
                photo.setReviewedAt(null);
                photo.setReviewedBy(null);
                photo.setUpdatedBy(operatorId);
            }
        }
        photoRepository.saveAll(photos);

        List<ReviewItem> currentFields = reviewRevisionService.currentItems(
                ReviewTargetType.COLLECTION, collectionId, ReviewItemType.FIELD);
        ReviewItem rejectedField = currentFields.stream()
                .filter(item -> ReviewItemStatus.REJECTED == item.getStatus())
                .findFirst()
                .orElse(null);
        collection.setReviewStatus(rejectedField == null
                ? ReviewStatus.PENDING
                : ReviewStatus.PARTIALLY_REJECTED);
        collection.setRejectionReason(rejectedField == null ? null : rejectedField.getRejectionReason());
        collection.setSubmittedAt(now);
        collection.setReviewedAt(null);
        collection.setReviewedBy(null);
        if (PublishStatus.READY == collection.getPublishStatus()) {
            collection.setPublishStatus(PublishStatus.UNPUBLISHED);
        }
        saveCollection(collection, operatorId);
        notificationService.notifyAdmins(
                operatorId,
                UserNotificationType.COLLECTION_REVIEW_TASK,
                "作品集待审核",
                "作品集“" + collection.getTitle() + "”已提交审核，请及时处理。",
                UserNotificationRelatedType.COLLECTION_REVIEW,
                collectionId
        );
        auditLogService.record(operatorId, actor.getAccountType(), "COLLECTION_REVIEW", "SUBMIT_COLLECTION",
                "WORK_COLLECTION", collectionId, "Collection submitted for review", ipAddress);
        return detail(operatorId, collectionId);
    }

    /**
     * 分页查询作品集审核列表。
     *
     * @param operatorId operatorID
     * @param page 页码（从 0 开始）
     * @param size 每页条数
     * @param keyword 搜索关键词
     * @param reviewStatus 审核状态
     * @param publishStatus 发布状态
     * @return 审核队列响应
     */
    @Transactional(readOnly = true)
    public ReviewDtos.ReviewQueueResponse list(
            Long operatorId,
            int page,
            int size,
            String keyword,
            ReviewStatus reviewStatus,
            PublishStatus publishStatus
    ) {
        requireAdmin(getActor(operatorId));
        if (page < 0 || size < 1 || size > MAX_PAGE_SIZE) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "PAGE_INVALID",
                    "Page must be at least 0 and size must be between 1 and " + MAX_PAGE_SIZE);
        }
        Page<WorkCollection> result = collectionRepository.findWorkflowCollections(
                reviewStatus,
                publishStatus,
                trimToNull(keyword),
                ReviewStatus.PENDING,
                ReviewStatus.PARTIALLY_REJECTED,
                PublishStatus.READY,
                PageRequest.of(page, size)
        );
        return new ReviewDtos.ReviewQueueResponse(
                result.getContent().stream().map(this::toQueueItem).toList(),
                result.getNumber(),
                result.getSize(),
                result.getTotalElements(),
                result.getTotalPages()
        );
    }

    /**
     * 查询作品集审核详情。
     *
     * @param operatorId operatorID
     * @param collectionId 作品集ID
     * @return 审核详情响应
     */
    @Transactional
    public ReviewDtos.ReviewDetailResponse detail(Long operatorId, Long collectionId) {
        SystemUser actor = getActor(operatorId);
        WorkCollection collection = getCollection(collectionId);
        if (!"ADMIN".equals(actor.getAccountType())) {
            requireAccess(actor, collection);
        }
        reviewRevisionService.ensureCollectionBaseline(collection, activePhotos(collectionId));
        return new ReviewDtos.ReviewDetailResponse(
                collectionService.getCollection(operatorId, collectionId),
                photoService.listPhotos(operatorId, collectionId),
                reviewRevisionService.history(ReviewTargetType.COLLECTION, collectionId)
        );
    }

    /**
     * 审核照片。
     *
     * @param operatorId operatorID
     * @param collectionId 作品集ID
     * @param request 审核照片请求参数
     * @param ipAddress IP地址
     * @return 审核详情响应
     */
    @Transactional
    public ReviewDtos.ReviewDetailResponse reviewPhotos(
            Long operatorId,
            Long collectionId,
            ReviewDtos.ReviewPhotosRequest request,
            String ipAddress
    ) {
        SystemUser actor = getActor(operatorId);
        requireAdmin(actor);
        WorkCollection collection = getCollection(collectionId);
        requireVersion(collection, request.version());
        ReviewStatus previousStatus = collection.getReviewStatus();
        reviewRevisionService.ensureCollectionBaseline(collection, activePhotos(collectionId));
        if (ReviewStatus.PENDING != collection.getReviewStatus()
                && ReviewStatus.PARTIALLY_REJECTED != collection.getReviewStatus()) {
            throw new ApiException(HttpStatus.CONFLICT, "COLLECTION_NOT_PENDING",
                    "Only a pending collection can receive photo review decisions");
        }
        if (ReviewDtos.PhotoDecision.REJECT == request.decision() && !StringUtils.hasText(request.reason())) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "REJECTION_REASON_REQUIRED",
                    "A rejection reason is required");
        }
        if (new HashSet<>(request.photoIds()).size() != request.photoIds().size()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "PHOTO_REVIEW_SELECTION_INVALID",
                    "Photo ids must not contain duplicates");
        }

        Map<Long, CollectionPhoto> photosById = new HashMap<>();
        activePhotos(collectionId).forEach(photo -> photosById.put(photo.getId(), photo));
        List<CollectionPhoto> selected = request.photoIds().stream().map(photosById::get).toList();
        if (selected.stream().anyMatch(photo -> photo == null || ReviewStatus.PENDING != photo.getReviewStatus())) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "PHOTO_REVIEW_SELECTION_INVALID",
                    "Every selected photo must be pending review in this collection");
        }

        Instant now = Instant.now();
        ReviewStatus targetStatus = ReviewDtos.PhotoDecision.APPROVE == request.decision()
                ? ReviewStatus.APPROVED
                : ReviewStatus.REJECTED;
        String reason = targetStatus == ReviewStatus.REJECTED ? request.reason().trim() : null;
        Map<Long, ReviewItem> reviewItemsByPhotoId = reviewRevisionService.currentItems(
                        ReviewTargetType.COLLECTION,
                        collectionId,
                        ReviewItemType.PHOTO
                ).stream()
                .collect(java.util.stream.Collectors.toMap(ReviewItem::getBusinessId, item -> item));
        List<Long> reviewItemIds = selected.stream()
                .map(CollectionPhoto::getId)
                .map(reviewItemsByPhotoId::get)
                .filter(item -> item != null && ReviewItemStatus.PENDING == item.getStatus())
                .map(ReviewItem::getId)
                .toList();
        if (reviewItemIds.size() != selected.size()) {
            throw new ApiException(HttpStatus.CONFLICT, "PHOTO_REVIEW_REVISION_MISSING",
                    "Reload the collection because its current photo review revision is incomplete");
        }
        reviewRevisionService.reviewItems(
                ReviewTargetType.COLLECTION,
                collectionId,
                ReviewItemType.PHOTO,
                reviewItemIds,
                ReviewDtos.PhotoDecision.APPROVE == request.decision()
                        ? ReviewDtos.ReviewDecision.APPROVE
                        : ReviewDtos.ReviewDecision.REJECT,
                reason,
                operatorId
        );
        for (CollectionPhoto photo : selected) {
            photo.setReviewStatus(targetStatus);
            photo.setRejectionReason(reason);
            photo.setReviewedAt(now);
            photo.setReviewedBy(operatorId);
            photo.setUpdatedBy(operatorId);
        }
        photoRepository.saveAll(selected);
        recalculateCollection(collection, operatorId, now);
        notifyCollectionReviewResult(collection, operatorId, previousStatus);
        auditLogService.record(operatorId, actor.getAccountType(), "COLLECTION_REVIEW",
                targetStatus == ReviewStatus.APPROVED ? "APPROVE_PHOTOS" : "REJECT_PHOTOS",
                "WORK_COLLECTION", collectionId,
                (targetStatus == ReviewStatus.APPROVED ? "Approved " : "Rejected ")
                        + selected.size() + " collection photos",
                ipAddress);
        return detail(operatorId, collectionId);
    }

    /**
     * 审核字段。
     *
     * @param operatorId operatorID
     * @param collectionId 作品集ID
     * @param request 审核字段请求参数
     * @param ipAddress IP地址
     * @return 审核详情响应
     */
    @Transactional
    public ReviewDtos.ReviewDetailResponse reviewFields(
            Long operatorId,
            Long collectionId,
            ReviewDtos.ReviewFieldsRequest request,
            String ipAddress
    ) {
        SystemUser actor = getActor(operatorId);
        requireAdmin(actor);
        WorkCollection collection = getCollection(collectionId);
        requireVersion(collection, request.version());
        ReviewStatus previousStatus = collection.getReviewStatus();
        reviewRevisionService.ensureCollectionBaseline(collection, activePhotos(collectionId));
        if (ReviewStatus.PENDING != collection.getReviewStatus()
                && ReviewStatus.PARTIALLY_REJECTED != collection.getReviewStatus()) {
            throw new ApiException(HttpStatus.CONFLICT, "COLLECTION_NOT_PENDING",
                    "Only a submitted collection can receive field review decisions");
        }
        reviewRevisionService.reviewItems(
                ReviewTargetType.COLLECTION,
                collectionId,
                ReviewItemType.FIELD,
                request.reviewItemIds(),
                request.decision(),
                request.reason(),
                operatorId
        );
        recalculateCollection(collection, operatorId, Instant.now());
        notifyCollectionReviewResult(collection, operatorId, previousStatus);
        auditLogService.record(operatorId, actor.getAccountType(), "COLLECTION_REVIEW",
                request.decision() == ReviewDtos.ReviewDecision.APPROVE
                        ? "APPROVE_COLLECTION_FIELDS"
                        : "REJECT_COLLECTION_FIELDS",
                "WORK_COLLECTION", collectionId,
                request.decision() == ReviewDtos.ReviewDecision.APPROVE
                        ? "Approved " + request.reviewItemIds().size() + " collection fields"
                        : request.reason().trim(),
                ipAddress);
        return detail(operatorId, collectionId);
    }

    /**
     * 通过作品集。
     *
     * @param operatorId operatorID
     * @param collectionId 作品集ID
     * @param request 版本请求参数
     * @param ipAddress IP地址
     * @return 审核详情响应
     */
    @Transactional
    public ReviewDtos.ReviewDetailResponse approveCollection(
            Long operatorId,
            Long collectionId,
            ReviewDtos.VersionRequest request,
            String ipAddress
    ) {
        SystemUser actor = getActor(operatorId);
        requireAdmin(actor);
        WorkCollection collection = collectionRepository.lockById(collectionId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "COLLECTION_NOT_FOUND",
                        "Work collection was not found"));
        requireVersion(collection, request.version());
        ReviewStatus previousStatus = collection.getReviewStatus();
        List<CollectionPhoto> photos = activePhotos(collectionId);
        requireEditable(collection);
        reviewRevisionService.ensureCollectionBaseline(collection, photos);
        requireSubmissionReady(collection, photos);
        if (photos.stream().anyMatch(photo -> ReviewStatus.APPROVED != photo.getReviewStatus())) {
            throw new ApiException(HttpStatus.CONFLICT, "COLLECTION_PHOTOS_NOT_APPROVED",
                    "Every active photo must be approved before the collection can be approved");
        }
        List<ReviewItem> pendingFields = reviewRevisionService.currentItems(
                        ReviewTargetType.COLLECTION, collectionId, ReviewItemType.FIELD).stream()
                .filter(item -> ReviewItemStatus.PENDING == item.getStatus())
                .toList();
        if (!pendingFields.isEmpty()) {
            reviewRevisionService.reviewAllPendingFields(
                    ReviewTargetType.COLLECTION,
                    collectionId,
                    ReviewDtos.ReviewDecision.APPROVE,
                    null,
                    operatorId
            );
        }
        if (!reviewRevisionService.matchesApprovedCollection(collection, photos)) {
            throw new ApiException(HttpStatus.CONFLICT, "COLLECTION_FIELDS_NOT_APPROVED",
                    "Every current collection field must be approved before the collection can be approved");
        }
        Instant now = Instant.now();
        approveCollectionState(collection, operatorId, now);
        notifyCollectionReviewResult(collection, operatorId, previousStatus);
        auditLogService.record(operatorId, actor.getAccountType(), "COLLECTION_REVIEW", "APPROVE_COLLECTION",
                "WORK_COLLECTION", collectionId, "Collection metadata approved", ipAddress);
        return detail(operatorId, collectionId);
    }

    /**
     * 拒绝作品集。
     *
     * @param operatorId operatorID
     * @param collectionId 作品集ID
     * @param request Reject作品集请求参数
     * @param ipAddress IP地址
     * @return 审核详情响应
     */
    @Transactional
    public ReviewDtos.ReviewDetailResponse rejectCollection(
            Long operatorId,
            Long collectionId,
            ReviewDtos.RejectCollectionRequest request,
            String ipAddress
    ) {
        SystemUser actor = getActor(operatorId);
        requireAdmin(actor);
        WorkCollection collection = getCollection(collectionId);
        requireVersion(collection, request.version());
        ReviewStatus previousStatus = collection.getReviewStatus();
        reviewRevisionService.ensureCollectionBaseline(collection, activePhotos(collectionId));
        if (ReviewStatus.PENDING != collection.getReviewStatus()
                && ReviewStatus.PARTIALLY_REJECTED != collection.getReviewStatus()) {
            throw new ApiException(HttpStatus.CONFLICT, "COLLECTION_NOT_PENDING",
                    "Only a pending collection can be rejected");
        }
        reviewRevisionService.reviewAllPendingFields(
                ReviewTargetType.COLLECTION,
                collectionId,
                ReviewDtos.ReviewDecision.REJECT,
                request.reason(),
                operatorId
        );
        collection.setReviewStatus(ReviewStatus.PARTIALLY_REJECTED);
        collection.setRejectionReason(request.reason().trim());
        collection.setReviewedAt(Instant.now());
        collection.setReviewedBy(operatorId);
        saveCollection(collection, operatorId);
        notifyCollectionReviewResult(collection, operatorId, previousStatus);
        auditLogService.record(operatorId, actor.getAccountType(), "COLLECTION_REVIEW", "REJECT_COLLECTION",
                "WORK_COLLECTION", collectionId, request.reason().trim(), ipAddress);
        return detail(operatorId, collectionId);
    }

    /**
     * 发布作品集审核。
     *
     * @param operatorId operatorID
     * @param collectionId 作品集ID
     * @param request 发布作品集请求参数
     * @param ipAddress IP地址
     * @return 审核详情响应
     */
    @Transactional
    public ReviewDtos.ReviewDetailResponse publish(
            Long operatorId,
            Long collectionId,
            ReviewDtos.PublishCollectionRequest request,
            String ipAddress
    ) {
        SystemUser actor = getActor(operatorId);
        requireAdmin(actor);
        WorkCollection collection = getCollection(collectionId);
        requireVersion(collection, request.version());
        boolean publishableStatus = PublishStatus.READY == collection.getPublishStatus()
                || PublishStatus.OFFLINE == collection.getPublishStatus();
        if (ReviewStatus.APPROVED != collection.getReviewStatus() || !publishableStatus) {
            throw new ApiException(HttpStatus.CONFLICT, "COLLECTION_NOT_READY",
                    "The collection must be fully approved before publishing");
        }
        List<CollectionPhoto> photos = activePhotos(collectionId);
        requireSubmissionReady(collection, photos);
        if (photos.stream().anyMatch(photo -> ReviewStatus.APPROVED != photo.getReviewStatus())) {
            throw new ApiException(HttpStatus.CONFLICT, "COLLECTION_PHOTOS_NOT_APPROVED",
                    "Every active photo must be approved before publishing");
        }
        if (!reviewRevisionService.matchesApprovedCollection(collection, photos)) {
            throw new ApiException(HttpStatus.CONFLICT, "COLLECTION_FIELDS_NOT_APPROVED",
                    "Every current collection field must be approved before publishing");
        }

        Instant now = Instant.now();
        collection.setVisibility(request.visibility());
        collection.setAccessPasswordHash(ContentVisibility.PASSWORD == request.visibility()
                ? contentAccessService.encodePassword(request.accessPassword())
                : null);
        collection.setFeatured(request.featured());
        collection.setPinned(request.pinned());
        collection.setSortOrder(request.sortOrder());
        collection.setPublishStatus(PublishStatus.PUBLISHED);
        collection.setPublishedAt(now);
        collection.setPublishedBy(operatorId);
        collection.setOfflineReason(null);
        saveCollection(collection, operatorId);
        notificationService.notifyCollectionCreators(
                collectionId,
                operatorId,
                UserNotificationType.COLLECTION_PUBLISHED,
                "作品集已发布",
                "作品集“" + collection.getTitle() + "”已发布到官网。",
                UserNotificationRelatedType.COLLECTION
        );
        auditLogService.record(operatorId, actor.getAccountType(), "COLLECTION_PUBLICATION", "PUBLISH_COLLECTION",
                "WORK_COLLECTION", collectionId, "Collection published as " + request.visibility(), ipAddress);
        homepageCache.invalidateAfterCommit();
        return detail(operatorId, collectionId);
    }

    /**
     * 作品集审核相关操作。
     *
     * @param operatorId operatorID
     * @param collectionId 作品集ID
     * @param request Offline作品集请求参数
     * @param ipAddress IP地址
     * @return 审核详情响应
     */
    @Transactional
    public ReviewDtos.ReviewDetailResponse offline(
            Long operatorId,
            Long collectionId,
            ReviewDtos.OfflineCollectionRequest request,
            String ipAddress
    ) {
        SystemUser actor = getActor(operatorId);
        requireAdmin(actor);
        WorkCollection collection = getCollection(collectionId);
        requireVersion(collection, request.version());
        if (PublishStatus.PUBLISHED != collection.getPublishStatus()) {
            throw new ApiException(HttpStatus.CONFLICT, "COLLECTION_NOT_PUBLISHED",
                    "Only a published collection can be taken offline");
        }
        collection.setPublishStatus(PublishStatus.OFFLINE);
        collection.setOfflineReason(request.reason().trim());
        saveCollection(collection, operatorId);
        notificationService.notifyCollectionCreators(
                collectionId,
                operatorId,
                UserNotificationType.COLLECTION_OFFLINE,
                "作品集已下架",
                "作品集“" + collection.getTitle() + "”已从官网下架。原因：" + collection.getOfflineReason(),
                UserNotificationRelatedType.COLLECTION
        );
        auditLogService.record(operatorId, actor.getAccountType(), "COLLECTION_PUBLICATION", "OFFLINE_COLLECTION",
                "WORK_COLLECTION", collectionId, request.reason().trim(), ipAddress);
        homepageCache.invalidateAfterCommit();
        return detail(operatorId, collectionId);
    }

    /**
     * 查询作品集审核仪表盘数据。
     *
     * @param operatorId operatorID
     * @return 仪表盘Overview响应
     */
    @Transactional(readOnly = true)
    public ReviewDtos.DashboardOverviewResponse dashboard(Long operatorId) {
        requireAdmin(getActor(operatorId));
        List<ReviewDtos.ReviewQueueItem> recent = collectionRepository
                .findTop5ByDeletedFalseAndReviewStatusInOrderBySubmittedAtDescUpdatedAtDesc(
                        List.of(ReviewStatus.PENDING, ReviewStatus.PARTIALLY_REJECTED))
                .stream()
                .map(this::toQueueItem)
                .toList();
        return new ReviewDtos.DashboardOverviewResponse(
                collectionRepository.countByDeletedFalseAndReviewStatus(ReviewStatus.PENDING),
                collectionRepository.countByDeletedFalseAndReviewStatus(ReviewStatus.PARTIALLY_REJECTED),
                collectionRepository.countByDeletedFalseAndPublishStatus(PublishStatus.READY),
                collectionRepository.countByDeletedFalseAndPublishStatus(PublishStatus.PUBLISHED),
                recent
        );
    }

    private void recalculateCollection(WorkCollection collection, Long operatorId, Instant reviewedAt) {
        List<CollectionPhoto> photos = activePhotos(collection.getId());
        List<ReviewItem> fields = reviewRevisionService.currentItems(
                ReviewTargetType.COLLECTION, collection.getId(), ReviewItemType.FIELD);
        boolean hasPendingFields = fields.stream()
                .anyMatch(item -> ReviewItemStatus.PENDING == item.getStatus());
        boolean hasRejectedFields = fields.stream()
                .anyMatch(item -> ReviewItemStatus.REJECTED == item.getStatus());
        if (photos.stream().anyMatch(photo -> ReviewStatus.REJECTED == photo.getReviewStatus())
                || hasRejectedFields) {
            collection.setReviewStatus(ReviewStatus.PARTIALLY_REJECTED);
            collection.setRejectionReason(fields.stream()
                    .filter(item -> ReviewItemStatus.REJECTED == item.getStatus())
                    .map(ReviewItem::getRejectionReason)
                    .filter(StringUtils::hasText)
                    .findFirst()
                    .orElse(null));
        } else if (photos.stream().anyMatch(photo -> ReviewStatus.PENDING == photo.getReviewStatus())
                || hasPendingFields) {
            collection.setReviewStatus(ReviewStatus.PENDING);
            collection.setRejectionReason(null);
        } else if (reviewRevisionService.matchesApprovedCollection(collection, photos)) {
            approveCollectionState(collection, operatorId, reviewedAt);
            return;
        } else {
            collection.setReviewStatus(ReviewStatus.DRAFT);
            collection.setRejectionReason(null);
        }
        collection.setReviewedAt(reviewedAt);
        collection.setReviewedBy(operatorId);
        saveCollection(collection, operatorId);
    }

    private void approveCollectionState(WorkCollection collection, Long operatorId, Instant reviewedAt) {
        collection.setReviewStatus(ReviewStatus.APPROVED);
        collection.setPublishStatus(PublishStatus.READY);
        collection.setRejectionReason(null);
        collection.setReviewedAt(reviewedAt);
        collection.setReviewedBy(operatorId);
        saveCollection(collection, operatorId);
    }

    private void notifyCollectionReviewResult(
            WorkCollection collection,
            Long operatorId,
            ReviewStatus previousStatus
    ) {
        if (previousStatus == collection.getReviewStatus()) {
            return;
        }
        if (ReviewStatus.APPROVED == collection.getReviewStatus()) {
            notificationService.notifyCollectionCreators(
                    collection.getId(),
                    operatorId,
                    UserNotificationType.COLLECTION_REVIEW_APPROVED,
                    "作品集审核已通过",
                    "作品集“" + collection.getTitle() + "”的审核已通过，可以继续发布或上架。",
                    UserNotificationRelatedType.COLLECTION_REVIEW
            );
        } else if (ReviewStatus.PARTIALLY_REJECTED == collection.getReviewStatus()) {
            notificationService.notifyCollectionCreators(
                    collection.getId(),
                    operatorId,
                    UserNotificationType.COLLECTION_REVIEW_REJECTED,
                    "作品集审核需要修改",
                    "作品集“" + collection.getTitle() + "”的审核未完全通过。原因："
                            + (collection.getRejectionReason() == null
                            ? "请查看审核详情"
                            : collection.getRejectionReason()),
                    UserNotificationRelatedType.COLLECTION_REVIEW
            );
        }
    }

    private ReviewDtos.ReviewQueueItem toQueueItem(WorkCollection collection) {
        List<CollectionPhoto> photos = activePhotos(collection.getId());
        List<ReviewItem> fields = reviewRevisionService.currentItems(
                ReviewTargetType.COLLECTION, collection.getId(), ReviewItemType.FIELD);
        String categoryName = categoryRepository.findById(collection.getCategoryId())
                .map(ContentCategory::getName)
                .orElse("未分类");
        Long coverPhotoId = null;
        String coverThumbnailUrl = null;
        if (collection.getCoverPhotoId() != null) {
            CollectionPhoto cover = photos.stream()
                    .filter(photo -> photo.getId().equals(collection.getCoverPhotoId()))
                    .findFirst()
                    .orElse(null);
            if (cover != null) {
                coverPhotoId = cover.getId();
                coverThumbnailUrl = assetRepository.findById(cover.getAssetId())
                        .map(MediaAsset::getThumbnailPath)
                        .filter(path -> !path.isBlank())
                        .map(this::publicUrl)
                        .orElse(null);
            }
        }
        return new ReviewDtos.ReviewQueueItem(
                collection.getId(),
                collection.getTitle(),
                categoryName,
                coverPhotoId,
                coverThumbnailUrl,
                collection.getReviewStatus(),
                collection.getPublishStatus(),
                collection.getRejectionReason(),
                collection.getSubmittedAt(),
                collection.getUpdatedAt(),
                collection.getVersion(),
                countItemStatus(fields, ReviewItemStatus.PENDING),
                countItemStatus(fields, ReviewItemStatus.REJECTED),
                countItemStatus(fields, ReviewItemStatus.APPROVED),
                photos.size(),
                countStatus(photos, ReviewStatus.PENDING),
                countStatus(photos, ReviewStatus.REJECTED),
                countStatus(photos, ReviewStatus.APPROVED)
        );
    }

    private long countStatus(List<CollectionPhoto> photos, ReviewStatus status) {
        return photos.stream().filter(photo -> status == photo.getReviewStatus()).count();
    }

    private long countItemStatus(List<ReviewItem> items, ReviewItemStatus status) {
        return items.stream().filter(item -> status == item.getStatus()).count();
    }

    private void requireSubmissionReady(WorkCollection collection, List<CollectionPhoto> photos) {
        if (photos.isEmpty()) {
            throw new ApiException(HttpStatus.CONFLICT, "COLLECTION_PHOTOS_REQUIRED",
                    "Upload at least one photo before submitting the collection");
        }
        boolean coverAvailable = collection.getCoverPhotoId() != null
                && photos.stream().anyMatch(photo -> photo.getId().equals(collection.getCoverPhotoId()));
        if (!coverAvailable) {
            // Auto-fallback: default to the first photo (sort order) as cover so
            // creators are not blocked by a missing manual cover selection.
            collection.setCoverPhotoId(photos.get(0).getId());
        }
    }

    private List<CollectionPhoto> activePhotos(Long collectionId) {
        return photoRepository.findAllByCollectionIdAndDeletedFalseOrderBySortOrderAscIdAsc(collectionId);
    }

    private WorkCollection getCollection(Long collectionId) {
        return collectionRepository.findByIdAndDeletedFalse(collectionId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "COLLECTION_NOT_FOUND",
                        "Work collection was not found"));
    }

    private SystemUser getActor(Long userId) {
        return userRepository.findById(userId)
                .filter(user -> !Boolean.TRUE.equals(user.getDeleted()))
                .filter(user -> "ACTIVE".equals(user.getAccountStatus()))
                .orElseThrow(() -> new ApiException(HttpStatus.UNAUTHORIZED, "ACCOUNT_NOT_FOUND",
                        "Account is not available"));
    }

    private void requireAdmin(SystemUser actor) {
        if (!"ADMIN".equals(actor.getAccountType())) {
            throw new ApiException(HttpStatus.FORBIDDEN, "ADMIN_REQUIRED",
                    "Only administrators can review and publish collections");
        }
    }

    private void requireAccess(SystemUser actor, WorkCollection collection) {
        if ("ADMIN".equals(actor.getAccountType())
                || collection.getCreatedBy().equals(actor.getId())
                || collectionCreatorRepository.existsByCollectionIdAndCreatorUserId(
                        collection.getId(), actor.getId())) {
            return;
        }
        throw new ApiException(HttpStatus.FORBIDDEN, "COLLECTION_ACCESS_DENIED",
                "You do not participate in this work collection");
    }

    private void requireEditable(WorkCollection collection) {
        if (PublishStatus.PUBLISHED == collection.getPublishStatus()) {
            throw new ApiException(HttpStatus.CONFLICT, "COLLECTION_PUBLISHED_LOCKED",
                    "Published collection details are locked until the collection is taken offline");
        }
    }

    private void requireVersion(WorkCollection collection, Long requestVersion) {
        if (requestVersion == null || !collection.getVersion().equals(requestVersion)) {
            throw new ApiException(HttpStatus.CONFLICT, "COLLECTION_VERSION_CONFLICT",
                    "The collection was updated by another user; reload it before saving");
        }
    }

    private void saveCollection(WorkCollection collection, Long operatorId) {
        collection.setUpdatedBy(operatorId);
        collection.setUpdatedAt(Instant.now());
        collectionRepository.saveAndFlush(collection);
    }

    private String trimToNull(String value) {
        return StringUtils.hasText(value) ? value.trim() : null;
    }

    private String publicUrl(String relativePath) {
        return "/media/" + relativePath.replace('\\', '/');
    }
}
