package com.wedding.platform.operations.inquiry.web;

import com.wedding.platform.operations.inquiry.application.ConsultationLeadService;
import com.wedding.platform.operations.inquiry.persistence.entity.InquiryFollowStatus;
import com.wedding.platform.operations.inquiry.persistence.entity.InquiryActivityType;
import com.wedding.platform.operations.inquiry.persistence.entity.SiteVisitStatus;
import org.springframework.format.annotation.DateTimeFormat;
import java.time.LocalDate;
import com.wedding.platform.operations.inquiry.persistence.entity.InquiryTaskType;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** 咨询管理端接口控制器，提供咨询管理端相关的 HTTP 接口。 */
@RestController
@RequestMapping("/api/admin/inquiries")
@PreAuthorize("hasRole('ADMIN') and hasAuthority('/operations/inquiries')")
public class InquiryAdminController {

    private final ConsultationLeadService leadService;

    /**
     * 构造咨询管理端控制器。
     *
     * @param leadService 线索服务
     */
    public InquiryAdminController(ConsultationLeadService leadService) {
        this.leadService = leadService;
    }

    /**
     * 查询线索。
     *
     * @param jwt 登录用户 JWT
     * @param page 页码（从 0 开始）
     * @param size 每页条数
     * @param keyword 搜索关键词
     * @param followStatus 关注状态
     * @param activityType activity类型
     * @param siteVisitStatus 站点访问状态
     * @param eventDateFrom 事件日期来源
     * @param eventDateTo 事件日期目标
     * @param task 任务
     * @param mine 是否我的
     * @param overdue 布尔值
     * @return 咨询分页结果
     */
    @GetMapping
    public InquiryDtos.InquiryPage leads(
            @AuthenticationPrincipal Jwt jwt,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) InquiryFollowStatus followStatus,
            @RequestParam(required = false) InquiryActivityType activityType,
            @RequestParam(required = false) SiteVisitStatus siteVisitStatus,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate eventDateFrom,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate eventDateTo,
            @RequestParam(required = false) InquiryTaskType task,
            @RequestParam(defaultValue = "false") boolean mine,
            @RequestParam(defaultValue = "false") boolean overdue
    ) {
        return leadService.list(userId(jwt), page, size, keyword, followStatus,
                activityType, siteVisitStatus, eventDateFrom, eventDateTo, task, mine, overdue);
    }

    /**
     * 咨询管理端相关操作。
     *
     * @param jwt 登录用户 JWT
     * @return 列表
     */
    @GetMapping("/assignees")
    public java.util.List<InquiryDtos.Assignee> assignees(@AuthenticationPrincipal Jwt jwt) {
        return leadService.assignees(userId(jwt));
    }

    /**
     * 查询工作流。
     *
     * @param jwt 登录用户 JWT
     * @param leadId 线索ID
     * @param request 工作流请求参数
     * @param servletRequest servlet请求
     * @return 咨询响应
     */
    @PutMapping("/{leadId}/workflow")
    public InquiryDtos.InquiryResponse workflow(@AuthenticationPrincipal Jwt jwt, @PathVariable Long leadId,
            @Valid @RequestBody InquiryDtos.WorkflowRequest request, HttpServletRequest servletRequest) {
        return leadService.workflow(userId(jwt), leadId, request, clientIp(servletRequest));
    }

    /**
     * 查询任务。
     *
     * @param jwt 登录用户 JWT
     * @return 咨询任务
     */
    @GetMapping("/tasks")
    public InquiryDtos.InquiryTasks tasks(@AuthenticationPrincipal Jwt jwt) {
        return leadService.tasks(userId(jwt));
    }

    /**
     * 查询咨询管理端详情。
     *
     * @param jwt 登录用户 JWT
     * @param leadId 线索ID
     * @return 咨询响应
     */
    @GetMapping("/{leadId}")
    public InquiryDtos.InquiryResponse detail(@AuthenticationPrincipal Jwt jwt, @PathVariable Long leadId) {
        return leadService.detail(userId(jwt), leadId);
    }

    /**
     * 更新站点访问。
     *
     * @param jwt 登录用户 JWT
     * @param leadId 线索ID
     * @param request 更新站点访问请求参数
     * @param servletRequest servlet请求
     * @return 咨询响应
     */
    @PutMapping("/{leadId}/site-visit")
    public InquiryDtos.InquiryResponse updateSiteVisit(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable Long leadId,
            @Valid @RequestBody InquiryDtos.UpdateSiteVisitRequest request,
            HttpServletRequest servletRequest
    ) {
        return leadService.updateSiteVisit(userId(jwt), leadId, request, clientIp(servletRequest));
    }

    /**
     * 更新咨询管理端。
     *
     * @param jwt 登录用户 JWT
     * @param leadId 线索ID
     * @param request 更新咨询请求参数
     * @param servletRequest servlet请求
     * @return 咨询响应
     */
    @PutMapping("/{leadId}")
    public InquiryDtos.InquiryResponse update(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable Long leadId,
            @Valid @RequestBody InquiryDtos.UpdateInquiryRequest request,
            HttpServletRequest servletRequest
    ) {
        return leadService.update(userId(jwt), leadId, request, clientIp(servletRequest));
    }

    private Long userId(Jwt jwt) {
        return Long.valueOf(jwt.getClaimAsString("uid"));
    }

    private String clientIp(HttpServletRequest request) {
        String forwarded = request.getHeader("X-Forwarded-For");
        return forwarded == null || forwarded.isBlank() ? request.getRemoteAddr() : forwarded.split(",")[0].trim();
    }
}
