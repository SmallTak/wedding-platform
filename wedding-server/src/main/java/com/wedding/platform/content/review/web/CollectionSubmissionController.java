package com.wedding.platform.content.review.web;

import com.wedding.platform.content.review.application.CollectionReviewService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** 作品集提交接口控制器，提供作品集提交相关的 HTTP 接口。 */
@RestController
@RequestMapping("/api/collections/{collectionId}")
@PreAuthorize("hasAuthority('/content/collections')")
public class CollectionSubmissionController {

    private final CollectionReviewService reviewService;

    /**
     * 构造作品集提交控制器。
     *
     * @param reviewService 审核服务
     */
    public CollectionSubmissionController(CollectionReviewService reviewService) {
        this.reviewService = reviewService;
    }

    /**
     * 提交作品集提交。
     *
     * @param jwt 登录用户 JWT
     * @param collectionId 作品集ID
     * @param request 版本请求参数
     * @param servletRequest servlet请求
     * @return 审核详情响应
     */
    @PostMapping("/submit")
    public ReviewDtos.ReviewDetailResponse submit(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable Long collectionId,
            @Valid @RequestBody ReviewDtos.VersionRequest request,
            HttpServletRequest servletRequest
    ) {
        return reviewService.submit(userId(jwt), collectionId, request, clientIp(servletRequest));
    }

    /**
     * 审核作品集提交。
     *
     * @param jwt 登录用户 JWT
     * @param collectionId 作品集ID
     * @return 审核详情响应
     */
    @GetMapping("/review")
    public ReviewDtos.ReviewDetailResponse review(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable Long collectionId
    ) {
        return reviewService.detail(userId(jwt), collectionId);
    }

    private Long userId(Jwt jwt) {
        return Long.valueOf(jwt.getClaimAsString("uid"));
    }

    private String clientIp(HttpServletRequest request) {
        String forwarded = request.getHeader("X-Forwarded-For");
        return forwarded == null || forwarded.isBlank() ? request.getRemoteAddr() : forwarded.split(",")[0].trim();
    }
}
