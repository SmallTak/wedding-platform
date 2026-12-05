package com.wedding.platform.operations.feedback.web;

import com.wedding.platform.operations.feedback.application.FeedbackService;
import com.wedding.platform.operations.feedback.persistence.entity.FeedbackPublishStatus;
import com.wedding.platform.operations.feedback.persistence.entity.FeedbackReviewStatus;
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
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.RestController;

import java.time.Instant;

/** 反馈接口控制器，提供反馈相关的 HTTP 接口。 */
@RestController
@RequestMapping("/api/feedback")
@PreAuthorize("hasAuthority('/operations/feedback')")
public class FeedbackController {

    private final FeedbackService feedbackService;

    /**
     * 构造反馈控制器。
     *
     * @param feedbackService 反馈服务
     */
    public FeedbackController(FeedbackService feedbackService) {
        this.feedbackService = feedbackService;
    }

    /**
     * 查询反馈。
     *
     * @param jwt 登录用户 JWT
     * @param page 页码（从 0 开始）
     * @param size 每页条数
     * @param reviewStatus 审核状态
     * @param publishStatus 发布状态
     * @param collectionId 作品集ID
     * @param keyword 搜索关键词
     * @param createdFrom 已创建来源
     * @param createdTo 已创建目标
     * @return 反馈分页结果
     */
    @GetMapping
    public FeedbackDtos.FeedbackPage feedback(
            @AuthenticationPrincipal Jwt jwt,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(required = false) FeedbackReviewStatus reviewStatus,
            @RequestParam(required = false) FeedbackPublishStatus publishStatus,
            @RequestParam(required = false) Long collectionId,
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant createdFrom,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant createdTo
    ) {
        return feedbackService.list(userId(jwt), page, size, reviewStatus, publishStatus, collectionId, keyword, createdFrom, createdTo);
    }

    /**
     * 查询选项。
     *
     * @param jwt 登录用户 JWT
     * @return 反馈选项
     */
    @GetMapping("/options")
    public FeedbackDtos.FeedbackOptions options(@AuthenticationPrincipal Jwt jwt) {
        return feedbackService.options(userId(jwt));
    }

    /**
     * 创建反馈。
     *
     * @param jwt 登录用户 JWT
     * @param request Upsert反馈请求参数
     * @param servletRequest servlet请求
     * @return 反馈响应
     */
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public FeedbackDtos.FeedbackResponse create(
            @AuthenticationPrincipal Jwt jwt,
            @Valid @RequestBody FeedbackDtos.UpsertFeedbackRequest request,
            HttpServletRequest servletRequest
    ) {
        return feedbackService.create(userId(jwt), request, clientIp(servletRequest));
    }

    /**
     * 更新反馈。
     *
     * @param jwt 登录用户 JWT
     * @param feedbackId 反馈ID
     * @param request Upsert反馈请求参数
     * @param servletRequest servlet请求
     * @return 反馈响应
     */
    @PutMapping("/{feedbackId}")
    public FeedbackDtos.FeedbackResponse update(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable Long feedbackId,
            @Valid @RequestBody FeedbackDtos.UpsertFeedbackRequest request,
            HttpServletRequest servletRequest
    ) {
        return feedbackService.update(userId(jwt), feedbackId, request, clientIp(servletRequest));
    }

    /**
     * 回复反馈。
     *
     * @param jwt 登录用户 JWT
     * @param feedbackId 反馈ID
     * @param request Upsert回复请求参数
     * @param servletRequest servlet请求
     * @return 反馈响应
     */
    @PutMapping("/{feedbackId}/reply")
    public FeedbackDtos.FeedbackResponse reply(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable Long feedbackId,
            @Valid @RequestBody FeedbackDtos.UpsertReplyRequest request,
            HttpServletRequest servletRequest
    ) {
        return feedbackService.upsertReply(userId(jwt), feedbackId, request, clientIp(servletRequest));
    }

    /**
     * 撤回反馈。
     *
     * @param jwt 登录用户 JWT
     * @param feedbackId 反馈ID
     * @param version 版本号
     * @param servletRequest servlet请求
     */
    @DeleteMapping("/{feedbackId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void withdraw(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable Long feedbackId,
            @RequestParam Long version,
            HttpServletRequest servletRequest
    ) {
        feedbackService.withdraw(userId(jwt), feedbackId, version, clientIp(servletRequest));
    }

    private Long userId(Jwt jwt) {
        return Long.valueOf(jwt.getClaimAsString("uid"));
    }

    private String clientIp(HttpServletRequest request) {
        String forwarded = request.getHeader("X-Forwarded-For");
        return forwarded == null || forwarded.isBlank() ? request.getRemoteAddr() : forwarded.split(",")[0].trim();
    }
}
