package com.wedding.platform.content.collection.web;

import com.wedding.platform.content.collection.application.CollectionService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** 作品集接口控制器，提供作品集相关的 HTTP 接口。 */
@RestController
@RequestMapping("/api/collections")
@PreAuthorize("hasAuthority('/content/collections')")
public class CollectionController {

    private final CollectionService collectionService;

    /**
     * 构造作品集控制器。
     *
     * @param collectionService 作品集服务
     */
    public CollectionController(CollectionService collectionService) {
        this.collectionService = collectionService;
    }

    /**
     * 查询选项。
     *
     * @param jwt 登录用户 JWT
     * @return 作品集选项响应
     */
    @GetMapping("/options")
    public CollectionDtos.CollectionOptionsResponse options(@AuthenticationPrincipal Jwt jwt) {
        return collectionService.options(userId(jwt));
    }

    /**
     * 创建作品集。
     *
     * @param jwt 登录用户 JWT
     * @param request 创建作品集请求参数
     * @param servletRequest servlet请求
     * @return 作品集响应
     */
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public CollectionDtos.CollectionResponse createCollection(
            @AuthenticationPrincipal Jwt jwt,
            @Valid @RequestBody CollectionDtos.CreateCollectionRequest request,
            HttpServletRequest servletRequest
    ) {
        return collectionService.createCollection(userId(jwt), request, clientIp(servletRequest));
    }

    /**
     * 查询作品集。
     *
     * @param jwt 登录用户 JWT
     * @param page 页码（从 0 开始）
     * @param size 每页条数
     * @param keyword 搜索关键词
     * @param categoryId 分类ID
     * @param sort 排序方式
     * @return 作品集分页响应
     */
    @GetMapping
    public CollectionDtos.CollectionPageResponse collections(
            @AuthenticationPrincipal Jwt jwt,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) Long categoryId,
            @RequestParam(required = false) String sort
    ) {
        return collectionService.listCollections(userId(jwt), page, size, keyword, categoryId, sort);
    }

    /**
     * 查询作品集。
     *
     * @param jwt 登录用户 JWT
     * @param collectionId 作品集ID
     * @return 作品集响应
     */
    @GetMapping("/{collectionId}")
    public CollectionDtos.CollectionResponse collection(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable Long collectionId
    ) {
        return collectionService.getCollection(userId(jwt), collectionId);
    }

    /**
     * 更新作品集。
     *
     * @param jwt 登录用户 JWT
     * @param collectionId 作品集ID
     * @param request 更新作品集请求参数
     * @param servletRequest servlet请求
     * @return 作品集响应
     */
    @PutMapping("/{collectionId}")
    public CollectionDtos.CollectionResponse updateCollection(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable Long collectionId,
            @Valid @RequestBody CollectionDtos.UpdateCollectionRequest request,
            HttpServletRequest servletRequest
    ) {
        return collectionService.updateCollection(
                userId(jwt), collectionId, request, clientIp(servletRequest));
    }

    /**
     * 删除作品集。
     *
     * @param jwt 登录用户 JWT
     * @param collectionId 作品集ID
     * @param version 版本号
     * @param servletRequest servlet请求
     */
    @DeleteMapping("/{collectionId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteCollection(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable Long collectionId,
            @RequestParam Long version,
            HttpServletRequest servletRequest
    ) {
        collectionService.deleteCollection(
                userId(jwt), collectionId, version, clientIp(servletRequest));
    }

    private Long userId(Jwt jwt) {
        return Long.valueOf(jwt.getClaimAsString("uid"));
    }

    private String clientIp(HttpServletRequest request) {
        String forwarded = request.getHeader("X-Forwarded-For");
        return forwarded == null || forwarded.isBlank() ? request.getRemoteAddr() : forwarded.split(",")[0].trim();
    }
}
