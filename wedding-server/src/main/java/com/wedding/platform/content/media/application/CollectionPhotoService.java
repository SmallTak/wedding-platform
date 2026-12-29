package com.wedding.platform.content.media.application;

import com.wedding.platform.content.collection.persistence.entity.WorkCollection;
import com.wedding.platform.content.collection.persistence.repository.CollectionCreatorRepository;
import com.wedding.platform.content.collection.persistence.repository.WorkCollectionRepository;
import com.wedding.platform.content.media.persistence.entity.CollectionPhoto;
import com.wedding.platform.content.media.persistence.entity.MediaAsset;
import com.wedding.platform.content.media.persistence.repository.CollectionPhotoRepository;
import com.wedding.platform.content.media.persistence.repository.MediaAssetRepository;
import com.wedding.platform.content.media.web.PhotoDtos;
import com.wedding.platform.content.review.application.ReviewRevisionService;
import com.wedding.platform.content.review.persistence.entity.ReviewTargetType;
import com.wedding.platform.content.shared.CompareRole;
import com.wedding.platform.content.shared.PublishStatus;
import com.wedding.platform.content.shared.ReviewStatus;
import com.wedding.platform.platform.audit.AuditLogService;
import com.wedding.platform.platform.file.CollectionImageStorageService;
import com.wedding.platform.platform.web.ApiException;
import com.wedding.platform.system.account.persistence.entity.SystemUser;
import com.wedding.platform.system.account.persistence.repository.SystemUserRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.multipart.MultipartFile;

import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Map;

/** 作品集照片业务服务，处理作品集照片相关业务逻辑。 */
@Service
public class CollectionPhotoService {

    private static final int MAX_BATCH_FILES = 50;

    private final WorkCollectionRepository collectionRepository;
    private final CollectionCreatorRepository collectionCreatorRepository;
    private final CollectionPhotoRepository photoRepository;
    private final MediaAssetRepository assetRepository;
    private final SystemUserRepository userRepository;
    private final CollectionImageStorageService storageService;
    private final AuditLogService auditLogService;
    private final ReviewRevisionService reviewRevisionService;

    /**
     * 构造作品集照片服务。
     *
     * @param collectionRepository 作品集仓储
     * @param collectionCreatorRepository 作品集创作者仓储
     * @param photoRepository 照片仓储
     * @param assetRepository 资源仓储
     * @param userRepository 用户仓储
     * @param storageService 存储服务
     * @param auditLogService 审计日志服务
     * @param reviewRevisionService 审核修订服务
     */
    public CollectionPhotoService(
            WorkCollectionRepository collectionRepository,
            CollectionCreatorRepository collectionCreatorRepository,
            CollectionPhotoRepository photoRepository,
            MediaAssetRepository assetRepository,
            SystemUserRepository userRepository,
            CollectionImageStorageService storageService,
            AuditLogService auditLogService,
            ReviewRevisionService reviewRevisionService
    ) {
        this.collectionRepository = collectionRepository;
        this.collectionCreatorRepository = collectionCreatorRepository;
        this.photoRepository = photoRepository;
        this.assetRepository = assetRepository;
        this.userRepository = userRepository;
        this.storageService = storageService;
        this.auditLogService = auditLogService;
        this.reviewRevisionService = reviewRevisionService;
    }

    /**
     * 分页查询照片。
     *
     * @param operatorId operatorID
     * @param collectionId 作品集ID
     * @return 照片Batch响应
     */
    @Transactional(readOnly = true)
    public PhotoDtos.PhotoBatchResponse listPhotos(Long operatorId, Long collectionId) {
        SystemUser actor = getActor(operatorId);
        WorkCollection collection = getCollection(collectionId);
        requireAccess(actor, collection);
        return toResponse(collection);
    }

    /**
     * 校验并获取上传访问。
     *
     * @param operatorId operatorID
     * @param collectionId 作品集ID
     * @param editable 布尔值
     */
    @Transactional(readOnly = true)
    public void requireUploadAccess(Long operatorId, Long collectionId, boolean editable) {
        SystemUser actor = getActor(operatorId);
        WorkCollection collection = getCollection(collectionId);
        requireAccess(actor, collection);
        if (editable) requireEditable(collection);
    }

    /** Called in the job completion transaction, after slow image processing has finished. */
    @Transactional
    public Long attachProcessedUpload(Long operatorId, Long collectionId,
                                      CollectionImageStorageService.StoredImage stored, String ipAddress) {
        SystemUser actor = getActor(operatorId);
        WorkCollection collection = getCollection(collectionId);
        requireAccess(actor, collection);
        requireEditable(collection);
        prepareContentChange(collection, operatorId);
        MediaAsset asset = new MediaAsset();
        asset.setOriginalName(stored.originalName());
        asset.setStorageName(stored.storageName());
        asset.setMimeType(stored.mimeType());
        asset.setFileSize(stored.fileSize());
        asset.setWidth(stored.width());
        asset.setHeight(stored.height());
        asset.setOriginalPath(stored.originalPath());
        asset.setPreviewPath(stored.previewPath());
        asset.setThumbnailPath(stored.thumbnailPath());
        asset.setChecksum(stored.checksum());
        asset.setProcessStatus("SUCCESS");
        asset.setCreatedBy(operatorId);
        asset.setUpdatedBy(operatorId);
        asset = assetRepository.saveAndFlush(asset);
        CollectionPhoto photo = new CollectionPhoto();
        photo.setCollectionId(collectionId);
        photo.setAssetId(asset.getId());
        photo.setSortOrder(photoRepository.findMaxSortOrder(collectionId) + 1);
        photo.setReviewStatus(ReviewStatus.DRAFT);
        photo.setCreatedBy(operatorId);
        photo.setUpdatedBy(operatorId);
        photo = photoRepository.saveAndFlush(photo);
        markContentChanged(collection, operatorId);
        bumpCollection(collection, operatorId);
        auditLogService.record(operatorId, actor.getAccountType(), "COLLECTION_PHOTO", "UPLOAD_PHOTOS",
                "WORK_COLLECTION", collectionId, "Uploaded 1 collection photo via direct upload", ipAddress);
        return photo.getId();
    }

    /**
     * 上传作品集照片。
     *
     * @param operatorId operatorID
     * @param collectionId 作品集ID
     * @param files 文件列表
     * @param ipAddress IP地址
     * @return 照片Batch响应
     */
    @Transactional
    public PhotoDtos.PhotoBatchResponse upload(
            Long operatorId,
            Long collectionId,
            List<MultipartFile> files,
            String ipAddress
    ) {
        SystemUser actor = getActor(operatorId);
        WorkCollection collection = getCollection(collectionId);
        requireAccess(actor, collection);
        requireEditable(collection);
        if (files == null || files.isEmpty() || files.size() > MAX_BATCH_FILES) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "IMAGE_BATCH_INVALID",
                    "Upload between 1 and " + MAX_BATCH_FILES + " images at a time");
        }
        prepareContentChange(collection, operatorId);

        List<CollectionImageStorageService.StoredImage> storedImages = new ArrayList<>();
        cleanupStoredImagesAfterRollback(storedImages);
        try {
            int sortOrder = photoRepository.findMaxSortOrder(collectionId) + 1;
            for (MultipartFile file : files) {
                CollectionImageStorageService.StoredImage stored = storageService.store(file);
                storedImages.add(stored);

                MediaAsset asset = new MediaAsset();
                asset.setOriginalName(stored.originalName());
                asset.setStorageName(stored.storageName());
                asset.setMimeType(stored.mimeType());
                asset.setFileSize(stored.fileSize());
                asset.setWidth(stored.width());
                asset.setHeight(stored.height());
                asset.setOriginalPath(stored.originalPath());
                asset.setPreviewPath(stored.previewPath());
                asset.setThumbnailPath(stored.thumbnailPath());
                asset.setChecksum(stored.checksum());
                asset.setProcessStatus("SUCCESS");
                asset.setCreatedBy(operatorId);
                asset.setUpdatedBy(operatorId);
                asset = assetRepository.saveAndFlush(asset);

                CollectionPhoto photo = new CollectionPhoto();
                photo.setCollectionId(collectionId);
                photo.setAssetId(asset.getId());
                photo.setSortOrder(sortOrder++);
                photo.setReviewStatus(ReviewStatus.DRAFT);
                photo.setCreatedBy(operatorId);
                photo.setUpdatedBy(operatorId);
                photoRepository.save(photo);
            }
            photoRepository.flush();
            markContentChanged(collection, operatorId);
            bumpCollection(collection, operatorId);
            auditLogService.record(operatorId, actor.getAccountType(), "COLLECTION_PHOTO", "UPLOAD_PHOTOS",
                    "WORK_COLLECTION", collectionId, "Uploaded " + files.size() + " collection photos", ipAddress);
            return toResponse(collection);
        } catch (RuntimeException exception) {
            storedImages.forEach(storageService::cleanup);
            throw exception;
        }
    }

    private void cleanupStoredImagesAfterRollback(
            List<CollectionImageStorageService.StoredImage> storedImages
    ) {
        if (!TransactionSynchronizationManager.isSynchronizationActive()) {
            return;
        }
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            /**
             * 请求完成后的清理处理。
             *
             * @param status 状态
             */
            @Override
            public void afterCompletion(int status) {
                if (status != STATUS_COMMITTED) {
                    storedImages.forEach(storageService::cleanup);
                }
            }
        });
    }

    /**
     * 重排作品集照片。
     *
     * @param operatorId operatorID
     * @param collectionId 作品集ID
     * @param request 重排照片请求参数
     * @param ipAddress IP地址
     * @return 照片Batch响应
     */
    @Transactional
    public PhotoDtos.PhotoBatchResponse reorder(
            Long operatorId,
            Long collectionId,
            PhotoDtos.ReorderPhotosRequest request,
            String ipAddress
    ) {
        SystemUser actor = getActor(operatorId);
        WorkCollection collection = getCollection(collectionId);
        requireAccess(actor, collection);
        requireEditable(collection);
        requireVersion(collection, request.version());

        List<CollectionPhoto> photos = photoRepository
                .findAllByCollectionIdAndDeletedFalseOrderBySortOrderAscIdAsc(collectionId);
        if (photos.size() != request.photoIds().size()
                || new HashSet<>(request.photoIds()).size() != request.photoIds().size()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "PHOTO_ORDER_INVALID",
                    "Photo order must contain every active photo exactly once");
        }
        Map<Long, CollectionPhoto> photosById = new HashMap<>();
        photos.forEach(photo -> photosById.put(photo.getId(), photo));
        List<CollectionPhoto> changedPhotos = new ArrayList<>();
        for (int index = 0; index < request.photoIds().size(); index++) {
            CollectionPhoto photo = photosById.get(request.photoIds().get(index));
            if (photo == null) {
                throw new ApiException(HttpStatus.BAD_REQUEST, "PHOTO_ORDER_INVALID",
                        "Photo order contains a photo outside this collection");
            }
            if (photo.getSortOrder() != index) {
                changedPhotos.add(photo);
            }
        }
        if (changedPhotos.isEmpty()) {
            return toResponse(collection);
        }

        prepareContentChange(collection, operatorId);
        for (int index = 0; index < request.photoIds().size(); index++) {
            CollectionPhoto photo = photosById.get(request.photoIds().get(index));
            photo.setSortOrder(index);
            photo.setUpdatedBy(operatorId);
        }
        changedPhotos.forEach(photo -> resetPhotoReview(photo, operatorId));
        photoRepository.saveAll(photos);
        markContentChanged(collection, operatorId);
        bumpCollection(collection, operatorId);
        auditLogService.record(operatorId, actor.getAccountType(), "COLLECTION_PHOTO", "REORDER_PHOTOS",
                "WORK_COLLECTION", collectionId, "Collection photos reordered", ipAddress);
        return toResponse(collection);
    }

    /**
     * 设置封面。
     *
     * @param operatorId operatorID
     * @param collectionId 作品集ID
     * @param request 已设置封面请求参数
     * @param ipAddress IP地址
     * @return 照片Batch响应
     */
    @Transactional
    public PhotoDtos.PhotoBatchResponse setCover(
            Long operatorId,
            Long collectionId,
            PhotoDtos.SetCoverRequest request,
            String ipAddress
    ) {
        SystemUser actor = getActor(operatorId);
        WorkCollection collection = collectionRepository.lockById(collectionId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "COLLECTION_NOT_FOUND",
                        "Work collection was not found"));
        requireAccess(actor, collection);
        requireEditable(collection);
        requireVersion(collection, request.getVersion());
        Long photoId = request.getPhotoId();
        photoRepository.findByIdAndCollectionIdAndDeletedFalse(photoId, collectionId)
                .orElseThrow(() -> new ApiException(HttpStatus.BAD_REQUEST, "COVER_PHOTO_INVALID",
                        "Cover photo must belong to this collection"));
        boolean sameCover = photoId.equals(collection.getCoverPhotoId());
        Double x = request.hasFocus() ? request.getCoverFocusX() : sameCover ? collection.getCoverFocusX() : null;
        Double y = request.hasFocus() ? request.getCoverFocusY() : sameCover ? collection.getCoverFocusY() : null;
        Long hero = request.hasHero() ? request.getHeroPhotoId() : collection.getHeroPhotoId();
        if (hero != null && photoRepository.findByIdAndCollectionIdAndDeletedFalse(hero, collectionId).isEmpty()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "HERO_PHOTO_INVALID",
                    "Hero photo must belong to this collection");
        }
        if (sameCover && Objects.equals(x, collection.getCoverFocusX())
                && Objects.equals(y, collection.getCoverFocusY()) && Objects.equals(hero, collection.getHeroPhotoId())) {
            return toResponse(collection);
        }

        prepareContentChange(collection, operatorId);
        // 先写入待审项的撤销和恢复，避免重算时查询审核项触发作品的中间版本更新。
        collectionRepository.flush();
        collection.setCoverPhotoId(photoId);
        collection.setCoverFocusX(x);
        collection.setCoverFocusY(y);
        collection.setHeroPhotoId(hero);
        markContentChanged(collection, operatorId);
        recalculateAfterPhotoChange(collection);
        bumpCollection(collection, operatorId);
        auditLogService.record(operatorId, actor.getAccountType(), "COLLECTION_PHOTO", "SET_COLLECTION_COVER",
                "WORK_COLLECTION", collectionId, "Collection cover photo updated", ipAddress);
        return toResponse(collection);
    }

    /**
     * 设置对比分组。
     *
     * @param operatorId operatorID
     * @param collectionId 作品集ID
     * @param request 已设置对比分组请求参数
     * @param ipAddress IP地址
     * @return 照片Batch响应
     */
    @Transactional
    public PhotoDtos.PhotoBatchResponse setCompareGroups(
            Long operatorId,
            Long collectionId,
            PhotoDtos.SetCompareGroupsRequest request,
            String ipAddress
    ) {
        SystemUser actor = getActor(operatorId);
        WorkCollection collection = getCollection(collectionId);
        requireAccess(actor, collection);
        // 对比标记是唯一允许在已发布状态下直接修改/取消的项，上传/删除/排序/封面仍走 requireEditable 锁定
        requireVersion(collection, request.version());

        List<CollectionPhoto> photos = photoRepository
                .findAllByCollectionIdAndDeletedFalseOrderBySortOrderAscIdAsc(collectionId);
        Map<Long, CollectionPhoto> photosById = new HashMap<>();
        photos.forEach(photo -> photosById.put(photo.getId(), photo));

        // 校验：每组两张必须属于本作品集、不能重复使用同一张图
        Map<Long, Integer> targetGroup = new HashMap<>();
        Map<Long, CompareRole> targetRole = new HashMap<>();
        int groupNo = 1;
        for (PhotoDtos.CompareGroupInput group : request.groups()) {
            if (group.beforePhotoId().equals(group.afterPhotoId())) {
                throw new ApiException(HttpStatus.BAD_REQUEST, "COMPARE_GROUP_INVALID",
                        "妆前和妆后不能是同一张图片");
            }
            for (Long photoId : List.of(group.beforePhotoId(), group.afterPhotoId())) {
                if (!photosById.containsKey(photoId)) {
                    throw new ApiException(HttpStatus.BAD_REQUEST, "COMPARE_GROUP_INVALID",
                            "对比图片必须属于当前作品集");
                }
                if (targetGroup.containsKey(photoId)) {
                    throw new ApiException(HttpStatus.BAD_REQUEST, "COMPARE_GROUP_INVALID",
                            "同一张图片不能出现在多个对比组中");
                }
            }
            targetGroup.put(group.beforePhotoId(), groupNo);
            targetRole.put(group.beforePhotoId(), CompareRole.BEFORE);
            targetGroup.put(group.afterPhotoId(), groupNo);
            targetRole.put(group.afterPhotoId(), CompareRole.AFTER);
            groupNo++;
        }

        List<CollectionPhoto> changed = new ArrayList<>();
        for (CollectionPhoto photo : photos) {
            Integer nextGroup = targetGroup.get(photo.getId());
            CompareRole nextRole = targetRole.get(photo.getId());
            if (!java.util.Objects.equals(photo.getCompareGroup(), nextGroup)
                    || photo.getCompareRole() != nextRole) {
                changed.add(photo);
            }
        }
        if (changed.isEmpty()) {
            return toResponse(collection);
        }

        boolean published = PublishStatus.PUBLISHED == collection.getPublishStatus();
        if (!published) {
            prepareContentChange(collection, operatorId);
        }
        for (CollectionPhoto photo : changed) {
            photo.setCompareGroup(targetGroup.get(photo.getId()));
            photo.setCompareRole(targetRole.get(photo.getId()));
            photo.setUpdatedBy(operatorId);
            if (!published) {
                resetPhotoReview(photo, operatorId);
            }
        }
        photoRepository.saveAll(changed);
        if (!published) {
            markContentChanged(collection, operatorId);
        }
        bumpCollection(collection, operatorId);
        auditLogService.record(operatorId, actor.getAccountType(), "COLLECTION_PHOTO", "SET_COMPARE_GROUPS",
                "WORK_COLLECTION", collectionId, "Collection compare groups updated: " + request.groups().size() + " groups", ipAddress);
        return toResponse(collection);
    }

    /**
     * 删除照片。
     *
     * @param operatorId operatorID
     * @param collectionId 作品集ID
     * @param photoId 照片ID
     * @param version 版本号
     * @param ipAddress IP地址
     * @return 照片Batch响应
     */
    @Transactional
    public PhotoDtos.PhotoBatchResponse deletePhoto(
            Long operatorId,
            Long collectionId,
            Long photoId,
            Long version,
            String ipAddress
    ) {
        SystemUser actor = getActor(operatorId);
        WorkCollection collection = getCollection(collectionId);
        requireAccess(actor, collection);
        requireEditable(collection);
        requireVersion(collection, version);
        CollectionPhoto photo = photoRepository.findByIdAndCollectionIdAndDeletedFalse(photoId, collectionId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "PHOTO_NOT_FOUND",
                        "Collection photo was not found"));
        prepareContentChange(collection, operatorId);
        boolean approvedPhotoRemoved = ReviewStatus.APPROVED == photo.getReviewStatus();

        // 删除对比图时，解除其配对图片的对比标记，避免留下单张孤组
        if (photo.getCompareGroup() != null) {
            photoRepository.findAllByCollectionIdAndDeletedFalseOrderBySortOrderAscIdAsc(collectionId).stream()
                    .filter(other -> !other.getId().equals(photoId)
                            && photo.getCompareGroup().equals(other.getCompareGroup()))
                    .forEach(other -> {
                        other.setCompareGroup(null);
                        other.setCompareRole(null);
                        other.setUpdatedBy(operatorId);
                        photoRepository.save(other);
                    });
        }

        photo.setDeleted(true);
        photo.setDeletedAt(Instant.now());
        photo.setUpdatedBy(operatorId);
        photoRepository.save(photo);
        reviewRevisionService.markPhotoRemoved(collectionId, photoId, operatorId);
        if (photoId.equals(collection.getCoverPhotoId())) {
            collection.setCoverPhotoId(null);
        }
        if (photoId.equals(collection.getHeroPhotoId())) {
            collection.setHeroPhotoId(null);
        }
        markContentChanged(collection, operatorId);
        if (approvedPhotoRemoved) {
            List<CollectionPhoto> remainingPhotos = photoRepository
                    .findAllByCollectionIdAndDeletedFalseOrderBySortOrderAscIdAsc(collectionId);
            remainingPhotos.forEach(activePhoto -> resetPhotoReview(activePhoto, operatorId));
            photoRepository.saveAll(remainingPhotos);
        } else {
            recalculateAfterPhotoChange(collection);
        }
        bumpCollection(collection, operatorId);
        auditLogService.record(operatorId, actor.getAccountType(), "COLLECTION_PHOTO", "DELETE_PHOTO",
                "COLLECTION_PHOTO", photoId, "Collection photo logically deleted", ipAddress);
        return toResponse(collection);
    }

    private PhotoDtos.PhotoBatchResponse toResponse(WorkCollection collection) {
        List<CollectionPhoto> photos = photoRepository
                .findAllByCollectionIdAndDeletedFalseOrderBySortOrderAscIdAsc(collection.getId());
        Map<Long, MediaAsset> assets = new HashMap<>();
        assetRepository.findAllById(photos.stream().map(CollectionPhoto::getAssetId).toList())
                .forEach(asset -> assets.put(asset.getId(), asset));
        List<PhotoDtos.PhotoResponse> responses = photos.stream()
                .map(photo -> toResponse(photo, assets.get(photo.getAssetId())))
                .filter(response -> response != null)
                .toList();
        return new PhotoDtos.PhotoBatchResponse(
                collection.getId(),
                collection.getVersion(),
                collection.getCoverPhotoId(),
                collection.getCoverFocusX(),
                collection.getCoverFocusY(),
                collection.getHeroPhotoId(),
                responses
        );
    }

    private PhotoDtos.PhotoResponse toResponse(CollectionPhoto photo, MediaAsset asset) {
        if (asset == null) {
            return null;
        }
        return new PhotoDtos.PhotoResponse(
                photo.getId(),
                asset.getOriginalName(),
                asset.getMimeType(),
                asset.getFileSize(),
                asset.getWidth(),
                asset.getHeight(),
                publicUrl(asset.getPreviewPath()),
                publicUrl(asset.getThumbnailPath()),
                asset.getChecksum(),
                photo.getSortOrder(),
                photo.getReviewStatus(),
                photo.getRejectionReason(),
                photo.getSubmittedAt(),
                photo.getReviewedAt(),
                photo.getReviewedBy(),
                photo.getCreatedBy(),
                photo.getCreatedAt(),
                photo.getCompareGroup(),
                photo.getCompareRole()
        );
    }

    private SystemUser getActor(Long userId) {
        SystemUser actor = userRepository.findById(userId)
                .filter(user -> !Boolean.TRUE.equals(user.getDeleted()))
                .filter(user -> "ACTIVE".equals(user.getAccountStatus()))
                .orElseThrow(() -> new ApiException(HttpStatus.UNAUTHORIZED, "ACCOUNT_NOT_FOUND",
                        "Account is not available"));
        if (!"ADMIN".equals(actor.getAccountType()) && !"CREATOR".equals(actor.getAccountType())) {
            throw new ApiException(HttpStatus.FORBIDDEN, "COLLECTION_ACCESS_DENIED",
                    "This account cannot manage collection photos");
        }
        return actor;
    }

    private WorkCollection getCollection(Long collectionId) {
        return collectionRepository.findByIdAndDeletedFalse(collectionId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "COLLECTION_NOT_FOUND",
                        "Work collection was not found"));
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

    private void bumpCollection(WorkCollection collection, Long operatorId) {
        collection.setUpdatedBy(operatorId);
        collection.setUpdatedAt(Instant.now());
        collectionRepository.saveAndFlush(collection);
    }

    private void markContentChanged(WorkCollection collection, Long operatorId) {
        List<CollectionPhoto> photos = photoRepository
                .findAllByCollectionIdAndDeletedFalseOrderBySortOrderAscIdAsc(collection.getId());
        photos.stream()
                .filter(photo -> ReviewStatus.PENDING == photo.getReviewStatus())
                .forEach(photo -> {
                    photo.setReviewStatus(ReviewStatus.DRAFT);
                    photo.setSubmittedAt(null);
                    photo.setUpdatedBy(operatorId);
                });
        photoRepository.saveAll(photos);
        collection.setReviewStatus(ReviewStatus.DRAFT);
        collection.setRejectionReason(null);
        collection.setSubmittedAt(null);
        collection.setReviewedAt(null);
        collection.setReviewedBy(null);
        if (PublishStatus.READY == collection.getPublishStatus()) {
            collection.setPublishStatus(PublishStatus.UNPUBLISHED);
        }
    }

    private void recalculateAfterPhotoChange(WorkCollection collection) {
        List<CollectionPhoto> photos = photoRepository
                .findAllByCollectionIdAndDeletedFalseOrderBySortOrderAscIdAsc(collection.getId());
        if (reviewRevisionService.matchesApprovedCollection(collection, photos)) {
            collection.setReviewStatus(ReviewStatus.APPROVED);
            collection.setPublishStatus(PublishStatus.READY);
            collection.setRejectionReason(null);
            return;
        }
        boolean hasRejected = photos.stream().anyMatch(photo -> ReviewStatus.REJECTED == photo.getReviewStatus());
        boolean hasPending = photos.stream().anyMatch(photo -> ReviewStatus.PENDING == photo.getReviewStatus());
        collection.setReviewStatus(hasRejected
                ? ReviewStatus.PARTIALLY_REJECTED
                : hasPending ? ReviewStatus.PENDING : ReviewStatus.DRAFT);
        if (PublishStatus.READY == collection.getPublishStatus()) {
            collection.setPublishStatus(PublishStatus.UNPUBLISHED);
        }
    }

    private void resetPhotoReview(CollectionPhoto photo, Long operatorId) {
        photo.setReviewStatus(ReviewStatus.DRAFT);
        photo.setRejectionReason(null);
        photo.setSubmittedAt(null);
        photo.setReviewedAt(null);
        photo.setReviewedBy(null);
        photo.setUpdatedBy(operatorId);
    }

    private void prepareContentChange(WorkCollection collection, Long operatorId) {
        List<CollectionPhoto> photos = photoRepository
                .findAllByCollectionIdAndDeletedFalseOrderBySortOrderAscIdAsc(collection.getId());
        reviewRevisionService.ensureCollectionBaseline(collection, photos);
        reviewRevisionService.cancelPendingSubmission(
                ReviewTargetType.COLLECTION,
                collection.getId(),
                operatorId
        );
    }

    private String publicUrl(String relativePath) {
        return "/media/" + relativePath.replace('\\', '/');
    }
}
