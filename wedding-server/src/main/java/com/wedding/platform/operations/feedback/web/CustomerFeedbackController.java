package com.wedding.platform.operations.feedback.web;

import com.wedding.platform.operations.feedback.application.FeedbackService;
import com.wedding.platform.operations.feedback.persistence.entity.FeedbackPublishStatus;
import com.wedding.platform.operations.feedback.persistence.entity.FeedbackReviewStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** 客户反馈接口控制器，提供客户反馈相关的 HTTP 接口。 */
@RestController
@RequestMapping("/api/customer/feedback")
@PreAuthorize("hasRole('CUSTOMER')")
public class CustomerFeedbackController {

    private final FeedbackService feedbackService;

    /**
     * 构造客户反馈控制器。
     *
     * @param feedbackService 反馈服务
     */
    public CustomerFeedbackController(FeedbackService feedbackService) {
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
     * @return 反馈分页结果
     */
    @GetMapping
    public FeedbackDtos.FeedbackPage feedback(
            @AuthenticationPrincipal Jwt jwt,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(required = false) FeedbackReviewStatus reviewStatus,
            @RequestParam(required = false) FeedbackPublishStatus publishStatus
    ) {
        return feedbackService.customerList(userId(jwt), page, size, reviewStatus, publishStatus);
    }

    private Long userId(Jwt jwt) {
        return Long.valueOf(jwt.getClaimAsString("uid"));
    }
}
