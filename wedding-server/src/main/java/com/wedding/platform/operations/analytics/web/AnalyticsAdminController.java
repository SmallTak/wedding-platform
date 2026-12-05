package com.wedding.platform.operations.analytics.web;

import com.wedding.platform.operations.analytics.application.AnalyticsService;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** 数据统计管理端接口控制器，提供数据统计管理端相关的 HTTP 接口。 */
@RestController
@RequestMapping("/api/admin/analytics")
@PreAuthorize("hasRole('ADMIN') and hasAuthority('/analytics')")
public class AnalyticsAdminController {

    private final AnalyticsService analyticsService;

    /**
     * 构造数据统计管理端控制器。
     *
     * @param analyticsService 数据统计服务
     */
    public AnalyticsAdminController(AnalyticsService analyticsService) {
        this.analyticsService = analyticsService;
    }

    /**
     * 查询数据统计管理端概览。
     *
     * @param jwt 登录用户 JWT
     * @param days 整型数值
     * @return 数据统计Overview
     */
    @GetMapping("/overview")
    public AnalyticsDtos.AnalyticsOverview overview(
            @AuthenticationPrincipal Jwt jwt,
            @RequestParam(defaultValue = "30") int days
    ) {
        return analyticsService.overview(
                Long.valueOf(jwt.getClaimAsString("uid")),
                days
        );
    }
}
