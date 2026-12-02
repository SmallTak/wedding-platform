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

@RestController
@RequestMapping("/api/admin/inquiries")
@PreAuthorize("hasRole('ADMIN') and hasAuthority('/operations/inquiries')")
public class InquiryAdminController {

    private final ConsultationLeadService leadService;

    public InquiryAdminController(ConsultationLeadService leadService) {
        this.leadService = leadService;
    }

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

    @GetMapping("/assignees")
    public java.util.List<InquiryDtos.Assignee> assignees(@AuthenticationPrincipal Jwt jwt) {
        return leadService.assignees(userId(jwt));
    }

    @PutMapping("/{leadId}/workflow")
    public InquiryDtos.InquiryResponse workflow(@AuthenticationPrincipal Jwt jwt, @PathVariable Long leadId,
            @Valid @RequestBody InquiryDtos.WorkflowRequest request, HttpServletRequest servletRequest) {
        return leadService.workflow(userId(jwt), leadId, request, clientIp(servletRequest));
    }

    @GetMapping("/tasks")
    public InquiryDtos.InquiryTasks tasks(@AuthenticationPrincipal Jwt jwt) {
        return leadService.tasks(userId(jwt));
    }

    @GetMapping("/{leadId}")
    public InquiryDtos.InquiryResponse detail(@AuthenticationPrincipal Jwt jwt, @PathVariable Long leadId) {
        return leadService.detail(userId(jwt), leadId);
    }

    @PutMapping("/{leadId}/site-visit")
    public InquiryDtos.InquiryResponse updateSiteVisit(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable Long leadId,
            @Valid @RequestBody InquiryDtos.UpdateSiteVisitRequest request,
            HttpServletRequest servletRequest
    ) {
        return leadService.updateSiteVisit(userId(jwt), leadId, request, clientIp(servletRequest));
    }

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
