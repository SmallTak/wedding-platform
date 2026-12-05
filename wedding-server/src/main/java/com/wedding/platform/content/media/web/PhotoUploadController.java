package com.wedding.platform.content.media.web;

import com.wedding.platform.content.media.application.PhotoUploadService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;
import java.util.List;

/** 照片上传接口控制器，提供照片上传相关的 HTTP 接口。 */
@RestController
@RequestMapping("/api/collections/{collectionId}/photo-uploads")
@PreAuthorize("hasAuthority('/content/collections')")
public class PhotoUploadController {
    private final PhotoUploadService uploads;
    /**
     * 构造照片上传控制器。
     *
     * @param uploads 上传
     */
    public PhotoUploadController(PhotoUploadService uploads) { this.uploads = uploads; }
    private Long uid(Jwt jwt) { return Long.valueOf(jwt.getClaimAsString("uid")); }

    /**
     * 创建照片上传。
     *
     * @param jwt 登录用户 JWT
     * @param collectionId 作品集ID
     * @param request 创建请求参数
     * @param http HTTP
     * @return 上传发放响应
     */
    @PostMapping
    public ResponseEntity<PhotoUploadDtos.UploadGrant> create(@AuthenticationPrincipal Jwt jwt, @PathVariable Long collectionId,
            @Valid @RequestBody PhotoUploadDtos.CreateRequest request, HttpServletRequest http) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(uploads.create(uid(jwt), collectionId, request, http.getRemoteAddr()));
    }
    /**
     * 分页查询照片上传列表。
     *
     * @param jwt 登录用户 JWT
     * @param collectionId 作品集ID
     * @return 岗位响应列表
     */
    @GetMapping
    public List<PhotoUploadDtos.JobResponse> list(@AuthenticationPrincipal Jwt jwt, @PathVariable Long collectionId) {
        return uploads.list(uid(jwt), collectionId);
    }
    /**
     * 获取照片上传。
     *
     * @param jwt 登录用户 JWT
     * @param collectionId 作品集ID
     * @param id ID
     * @return 岗位响应
     */
    @GetMapping("/{id}")
    public PhotoUploadDtos.JobResponse get(@AuthenticationPrincipal Jwt jwt, @PathVariable Long collectionId, @PathVariable String id) {
        return uploads.get(uid(jwt), collectionId, id);
    }
    /**
     * 续期照片上传。
     *
     * @param jwt 登录用户 JWT
     * @param collectionId 作品集ID
     * @param id ID
     * @return 上传发放响应
     */
    @PostMapping("/{id}/authorize")
    public ResponseEntity<PhotoUploadDtos.UploadGrant> renew(@AuthenticationPrincipal Jwt jwt, @PathVariable Long collectionId, @PathVariable String id) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(uploads.renew(uid(jwt), collectionId, id));
    }
    /**
     * 完成照片上传。
     *
     * @param jwt 登录用户 JWT
     * @param collectionId 作品集ID
     * @param id ID
     * @return 岗位响应
     */
    @PostMapping("/{id}/complete")
    public PhotoUploadDtos.JobResponse complete(@AuthenticationPrincipal Jwt jwt, @PathVariable Long collectionId, @PathVariable String id) {
        return uploads.complete(uid(jwt), collectionId, id);
    }
    /**
     * 重试照片上传。
     *
     * @param jwt 登录用户 JWT
     * @param collectionId 作品集ID
     * @param id ID
     * @return 岗位响应
     */
    @PostMapping("/{id}/retry")
    public PhotoUploadDtos.JobResponse retry(@AuthenticationPrincipal Jwt jwt, @PathVariable Long collectionId, @PathVariable String id) {
        return uploads.retry(uid(jwt), collectionId, id);
    }
    /**
     * 取消照片上传。
     *
     * @param jwt 登录用户 JWT
     * @param collectionId 作品集ID
     * @param id ID
     */
    @DeleteMapping("/{id}")
    public void cancel(@AuthenticationPrincipal Jwt jwt, @PathVariable Long collectionId, @PathVariable String id) {
        uploads.cancel(uid(jwt), collectionId, id);
    }
}
