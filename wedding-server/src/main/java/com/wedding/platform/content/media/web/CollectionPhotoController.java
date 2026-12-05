package com.wedding.platform.content.media.web;

import com.wedding.platform.content.media.application.CollectionPhotoService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.http.MediaType;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

/** 作品集照片接口控制器，提供作品集照片相关的 HTTP 接口。 */
@RestController
@RequestMapping("/api/collections/{collectionId}")
@PreAuthorize("hasAuthority('/content/collections')")
public class CollectionPhotoController {

    private final CollectionPhotoService photoService;

    /**
     * 构造作品集照片控制器。
     *
     * @param photoService 照片服务
     */
    public CollectionPhotoController(CollectionPhotoService photoService) {
        this.photoService = photoService;
    }

    /**
     * 查询照片。
     *
     * @param jwt 登录用户 JWT
     * @param collectionId 作品集ID
     * @return 照片Batch响应
     */
    @GetMapping("/photos")
    public PhotoDtos.PhotoBatchResponse photos(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable Long collectionId
    ) {
        return photoService.listPhotos(userId(jwt), collectionId);
    }

    /**
     * 上传作品集照片。
     *
     * @param jwt 登录用户 JWT
     * @param collectionId 作品集ID
     * @param files 文件列表
     * @param servletRequest servlet请求
     * @return 照片Batch响应
     */
    @PostMapping(path = "/photos", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public PhotoDtos.PhotoBatchResponse upload(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable Long collectionId,
            @RequestParam("files") List<MultipartFile> files,
            HttpServletRequest servletRequest
    ) {
        return photoService.upload(userId(jwt), collectionId, files, clientIp(servletRequest));
    }

    /**
     * 重排作品集照片。
     *
     * @param jwt 登录用户 JWT
     * @param collectionId 作品集ID
     * @param request 重排照片请求参数
     * @param servletRequest servlet请求
     * @return 照片Batch响应
     */
    @PutMapping("/photos/order")
    public PhotoDtos.PhotoBatchResponse reorder(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable Long collectionId,
            @Valid @RequestBody PhotoDtos.ReorderPhotosRequest request,
            HttpServletRequest servletRequest
    ) {
        return photoService.reorder(userId(jwt), collectionId, request, clientIp(servletRequest));
    }

    /**
     * 设置封面。
     *
     * @param jwt 登录用户 JWT
     * @param collectionId 作品集ID
     * @param request 已设置封面请求参数
     * @param servletRequest servlet请求
     * @return 照片Batch响应
     */
    @PutMapping("/cover")
    public PhotoDtos.PhotoBatchResponse setCover(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable Long collectionId,
            @Valid @RequestBody PhotoDtos.SetCoverRequest request,
            HttpServletRequest servletRequest
    ) {
        return photoService.setCover(userId(jwt), collectionId, request, clientIp(servletRequest));
    }

    /**
     * 设置对比分组。
     *
     * @param jwt 登录用户 JWT
     * @param collectionId 作品集ID
     * @param request 已设置对比分组请求参数
     * @param servletRequest servlet请求
     * @return 照片Batch响应
     */
    @PutMapping("/photos/compare")
    public PhotoDtos.PhotoBatchResponse setCompareGroups(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable Long collectionId,
            @Valid @RequestBody PhotoDtos.SetCompareGroupsRequest request,
            HttpServletRequest servletRequest
    ) {
        return photoService.setCompareGroups(userId(jwt), collectionId, request, clientIp(servletRequest));
    }

    /**
     * 删除照片。
     *
     * @param jwt 登录用户 JWT
     * @param collectionId 作品集ID
     * @param photoId 照片ID
     * @param version 版本号
     * @param servletRequest servlet请求
     * @return 照片Batch响应
     */
    @DeleteMapping("/photos/{photoId}")
    public PhotoDtos.PhotoBatchResponse deletePhoto(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable Long collectionId,
            @PathVariable Long photoId,
            @RequestParam Long version,
            HttpServletRequest servletRequest
    ) {
        return photoService.deletePhoto(
                userId(jwt), collectionId, photoId, version, clientIp(servletRequest));
    }

    private Long userId(Jwt jwt) {
        return Long.valueOf(jwt.getClaimAsString("uid"));
    }

    private String clientIp(HttpServletRequest request) {
        String forwarded = request.getHeader("X-Forwarded-For");
        return forwarded == null || forwarded.isBlank() ? request.getRemoteAddr() : forwarded.split(",")[0].trim();
    }
}
