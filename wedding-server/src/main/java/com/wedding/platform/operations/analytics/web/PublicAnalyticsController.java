package com.wedding.platform.operations.analytics.web;

import com.wedding.platform.operations.analytics.application.AnalyticsService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** 公开数据统计接口控制器，提供公开数据统计相关的 HTTP 接口。 */
@RestController
@RequestMapping("/api/public/analytics")
public class PublicAnalyticsController {

    private final AnalyticsService analyticsService;

    /**
     * 构造公开数据统计控制器。
     *
     * @param analyticsService 数据统计服务
     */
    public PublicAnalyticsController(AnalyticsService analyticsService) {
        this.analyticsService = analyticsService;
    }

    /**
     * 记录访问。
     *
     * @param request 记录访问请求参数
     */
    @PostMapping("/visits")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void recordVisit(@Valid @RequestBody AnalyticsDtos.RecordVisitRequest request) {
        analyticsService.recordVisit(request);
    }
}
