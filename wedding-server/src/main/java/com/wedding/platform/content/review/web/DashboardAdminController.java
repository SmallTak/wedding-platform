package com.wedding.platform.content.review.web;

import com.wedding.platform.content.review.application.CollectionReviewService;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** 仪表盘管理端接口控制器，提供仪表盘管理端相关的 HTTP 接口。 */
@RestController
@RequestMapping("/api/admin/dashboard")
@PreAuthorize("hasRole('ADMIN') and hasAuthority('/dashboard')")
public class DashboardAdminController {

    private final CollectionReviewService reviewService;

    /**
     * 构造仪表盘管理端控制器。
     *
     * @param reviewService 审核服务
     */
    public DashboardAdminController(CollectionReviewService reviewService) {
        this.reviewService = reviewService;
    }

    /**
     * 查询仪表盘管理端概览。
     *
     * @param jwt 登录用户 JWT
     * @return 仪表盘Overview响应
     */
    @GetMapping("/overview")
    public ReviewDtos.DashboardOverviewResponse overview(@AuthenticationPrincipal Jwt jwt) {
        return reviewService.dashboard(Long.valueOf(jwt.getClaimAsString("uid")));
    }
}
