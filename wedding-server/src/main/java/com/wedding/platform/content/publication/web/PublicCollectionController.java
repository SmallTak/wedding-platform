package com.wedding.platform.content.publication.web;

import com.wedding.platform.content.publication.application.PublicCollectionService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.CookieValue;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** 公开作品集接口控制器，提供公开作品集相关的 HTTP 接口。 */
@RestController
@RequestMapping("/api/public")
public class PublicCollectionController {

    private final PublicCollectionService publicCollectionService;

    /**
     * 构造公开作品集控制器。
     *
     * @param publicCollectionService 公开作品集服务
     */
    public PublicCollectionController(PublicCollectionService publicCollectionService) {
        this.publicCollectionService = publicCollectionService;
    }

    /**
     * 查询分类。
     *
     * @return 分类汇总列表
     */
    @GetMapping("/content/categories")
    public List<PublicCollectionDtos.CategorySummary> categories() {
        return publicCollectionService.categories();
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
    @GetMapping("/collections")
    public PublicCollectionDtos.CollectionPage collections(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "12") int size,
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) Long categoryId
    ) {
        return publicCollectionService.collections(page, size, keyword, categoryId);
    }

    /**
     * 查询作品集。
     *
     * @param collectionId 作品集ID
     * @param accessToken 访问令牌
     * @return 作品集详情
     */
    @GetMapping("/collections/{collectionId}")
    public PublicCollectionDtos.CollectionDetail collection(
            @PathVariable Long collectionId,
            @CookieValue(name = PublicAccessCookies.COOKIE_NAME, required = false) String accessToken
    ) {
        return publicCollectionService.collection(collectionId, accessToken);
    }

    @org.springframework.web.bind.annotation.PostMapping("/collections/{collectionId}/access")
    /**
     * 查询访问。
     *
     * @param collectionId 作品集ID
     * @param accessRequest 访问请求
     * @param request HTTP 请求
     * @param response 响应
     * @return 访问会话响应响应
     */
    public ResponseEntity<PublicAccessDtos.AccessSessionResponse> access(
            @PathVariable Long collectionId,
            @Valid @org.springframework.web.bind.annotation.RequestBody PublicAccessDtos.AccessRequest accessRequest,
            HttpServletRequest request,
            HttpServletResponse response
    ) {
        var session = publicCollectionService.unlock(
                collectionId,
                accessRequest,
                PublicAccessCookies.clientAddress(request)
        );
        PublicAccessCookies.write(
                request,
                response,
                "/api/public/collections/" + collectionId,
                session
        );
        return ResponseEntity.ok(new PublicAccessDtos.AccessSessionResponse(session.expiresAt()));
    }
}
