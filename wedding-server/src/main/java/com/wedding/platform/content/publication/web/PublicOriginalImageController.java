package com.wedding.platform.content.publication.web;

import com.wedding.platform.content.collection.persistence.entity.WorkCollection;
import com.wedding.platform.content.collection.persistence.repository.WorkCollectionRepository;
import com.wedding.platform.content.media.persistence.entity.CollectionPhoto;
import com.wedding.platform.content.media.persistence.entity.MediaAsset;
import com.wedding.platform.content.media.persistence.repository.CollectionPhotoRepository;
import com.wedding.platform.content.media.persistence.repository.MediaAssetRepository;
import com.wedding.platform.content.publication.application.PublicContentAccessService;
import com.wedding.platform.content.shared.ContentVisibility;
import com.wedding.platform.content.shared.PublishStatus;
import com.wedding.platform.content.shared.ReviewStatus;
import com.wedding.platform.platform.file.BrandedImagePathResolver;
import com.wedding.platform.platform.file.MediaStorage;
import com.wedding.platform.platform.web.ApiException;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.core.io.Resource;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.CookieValue;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.util.UriComponentsBuilder;

import java.net.URI;
import java.util.Arrays;
import java.util.Set;
import java.util.concurrent.TimeUnit;

/** 公开原图图片接口控制器，提供公开原图图片相关的 HTTP 接口。 */
@RestController
@RequestMapping("/api/public/images")
public class PublicOriginalImageController {

    private static final Set<String> ALLOWED_REFERER_HOSTS = Set.of(
            "localhost",
            "127.0.0.1",
            "vlinkbox.cn",
            "www.vlinkbox.cn"
    );

    private final MediaStorage mediaStorage;
    private final CollectionPhotoRepository photoRepository;
    private final MediaAssetRepository assetRepository;
    private final WorkCollectionRepository collectionRepository;
    private final PublicContentAccessService contentAccessService;
    private final BrandedImagePathResolver brandedPathResolver;

    /**
     * 构造公开原图图片控制器。
     *
     * @param mediaStorage 媒体存储
     * @param photoRepository 照片仓储
     * @param assetRepository 资源仓储
     * @param collectionRepository 作品集仓储
     * @param contentAccessService 内容访问服务
     * @param brandedPathResolver 品牌化路径解析器
     */
    public PublicOriginalImageController(
            MediaStorage mediaStorage,
            CollectionPhotoRepository photoRepository,
            MediaAssetRepository assetRepository,
            WorkCollectionRepository collectionRepository,
            PublicContentAccessService contentAccessService,
            BrandedImagePathResolver brandedPathResolver
    ) {
        this.mediaStorage = mediaStorage;
        this.photoRepository = photoRepository;
        this.assetRepository = assetRepository;
        this.collectionRepository = collectionRepository;
        this.contentAccessService = contentAccessService;
        this.brandedPathResolver = brandedPathResolver;
    }

    /**
     * 查询原图。
     *
     * @param photoId 照片ID
     * @param accessToken 访问令牌
     * @param request HTTP 请求
     * @return 资源响应
     */
    @GetMapping("/photos/{photoId}/original")
    public ResponseEntity<Resource> original(
            @PathVariable Long photoId,
            @CookieValue(name = PublicAccessCookies.COOKIE_NAME, required = false) String accessToken,
            HttpServletRequest request
    ) {
        requireAllowedReferer(request);
        CollectionPhoto photo = photoRepository.findById(photoId)
                .filter(item -> !Boolean.TRUE.equals(item.getDeleted()))
                .filter(item -> ReviewStatus.APPROVED == item.getReviewStatus())
                .orElseThrow(() -> notFound());
        WorkCollection collection = collectionRepository
                .findByIdAndDeletedFalseAndPublishStatus(photo.getCollectionId(), PublishStatus.PUBLISHED)
                .orElseThrow(() -> notFound());
        requireAccess(collection, accessToken);
        MediaAsset asset = assetRepository.findById(photo.getAssetId())
                .filter(item -> !Boolean.TRUE.equals(item.getDeleted()))
                .filter(item -> "SUCCESS".equals(item.getProcessStatus()))
                .orElseThrow(() -> notFound());
        String path = brandedPathResolver.relativePath(asset.getOriginalPath());
        var signedUrl = mediaStorage.signedUrl(path);
        if (signedUrl.isPresent()) {
            return ResponseEntity.status(HttpStatus.FOUND)
                    .cacheControl(CacheControl.noStore())
                    .header(HttpHeaders.VARY, "Referer, Cookie")
                    .header("X-Content-Type-Options", "nosniff")
                    .location(signedUrl.get()).build();
        }
        Resource resource = mediaStorage.localResource(path);
        String eTag = imageETag(photo, asset, resource);
        if (eTagMatches(request.getHeader(HttpHeaders.IF_NONE_MATCH), eTag)) {
            return ResponseEntity.status(HttpStatus.NOT_MODIFIED)
                    .cacheControl(CacheControl.maxAge(1, TimeUnit.HOURS).cachePrivate())
                    .eTag(eTag)
                    .header(HttpHeaders.VARY, "Referer")
                    .header("X-Content-Type-Options", "nosniff")
                    .build();
        }
        return ResponseEntity.ok()
                .cacheControl(CacheControl.maxAge(1, TimeUnit.HOURS).cachePrivate())
                .eTag(eTag)
                .header(HttpHeaders.CONTENT_DISPOSITION, "inline")
                .header(HttpHeaders.VARY, "Referer")
                .header("X-Content-Type-Options", "nosniff")
                .contentType(contentType(asset.getMimeType()))
                .body(resource);
    }

    private void requireAllowedReferer(HttpServletRequest request) {
        String referer = request.getHeader(HttpHeaders.REFERER);
        if (referer == null || referer.isBlank()) {
            throw new ApiException(HttpStatus.FORBIDDEN, "IMAGE_REFERER_REQUIRED",
                    "Original image access requires a website referer");
        }
        try {
            URI uri = UriComponentsBuilder.fromUriString(referer.trim()).build().toUri();
            String host = uri.getHost();
            if (host == null || !ALLOWED_REFERER_HOSTS.contains(host.toLowerCase())) {
                throw new ApiException(HttpStatus.FORBIDDEN, "IMAGE_REFERER_INVALID",
                        "Original image access is restricted to the official website");
            }
        } catch (IllegalArgumentException exception) {
            throw new ApiException(HttpStatus.FORBIDDEN, "IMAGE_REFERER_INVALID",
                    "Original image access is restricted to the official website");
        }
    }

    private void requireAccess(WorkCollection collection, String accessToken) {
        if (ContentVisibility.PUBLIC == collection.getVisibility()) {
            return;
        }
        if (ContentVisibility.PASSWORD == collection.getVisibility()
                && contentAccessService.isValid(
                        accessToken,
                        PublicContentAccessService.ContentType.COLLECTION,
                        collection.getId(),
                        collection.getVersion())) {
            return;
        }
        throw notFound();
    }

    private String imageETag(CollectionPhoto photo, MediaAsset asset, Resource resource) {
        try {
            return "\"photo-" + photo.getId()
                    + "-" + asset.getId()
                    + "-" + asset.getChecksum()
                    + "-" + resource.contentLength()
                    + "-" + resource.lastModified()
                    + "\"";
        } catch (Exception exception) {
            return "\"photo-" + photo.getId() + "-" + asset.getId() + "-" + asset.getChecksum() + "\"";
        }
    }

    private boolean eTagMatches(String ifNoneMatch, String eTag) {
        if (ifNoneMatch == null || ifNoneMatch.isBlank()) {
            return false;
        }
        return Arrays.stream(ifNoneMatch.split(","))
                .map(String::trim)
                .anyMatch(candidate -> "*".equals(candidate) || eTag.equals(candidate));
    }

    private MediaType contentType(String mimeType) {
        if (MediaType.IMAGE_PNG_VALUE.equals(mimeType)) {
            return MediaType.IMAGE_PNG;
        }
        return MediaType.IMAGE_JPEG;
    }

    private ApiException notFound() {
        return new ApiException(HttpStatus.NOT_FOUND, "PUBLIC_IMAGE_NOT_FOUND", "Original image was not found");
    }
}
