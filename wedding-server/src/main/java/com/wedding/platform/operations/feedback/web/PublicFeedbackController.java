package com.wedding.platform.operations.feedback.web;

import com.wedding.platform.operations.feedback.application.PublicFeedbackService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** 公开反馈接口控制器，提供公开反馈相关的 HTTP 接口。 */
@RestController
@RequestMapping("/api/public/feedback")
public class PublicFeedbackController {

    private final PublicFeedbackService feedbackService;

    /**
     * 构造公开反馈控制器。
     *
     * @param feedbackService 反馈服务
     */
    public PublicFeedbackController(PublicFeedbackService feedbackService) {
        this.feedbackService = feedbackService;
    }

    /**
     * 查询作品集反馈。
     *
     * @param collectionId 作品集ID
     * @return 列表
     */
    @GetMapping("/collection/{collectionId}")
    public java.util.List<PublicFeedbackDtos.Feedback> collectionFeedback(
            @PathVariable Long collectionId
    ) {
        return feedbackService.collectionFeedback(collectionId);
    }

    /**
     * 查询反馈。
     *
     * @param page 页码（从 0 开始）
     * @param size 每页条数
     * @return 反馈分页结果
     */
    @GetMapping
    public PublicFeedbackDtos.FeedbackPage feedback(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        return feedbackService.list(page, size);
    }
}
