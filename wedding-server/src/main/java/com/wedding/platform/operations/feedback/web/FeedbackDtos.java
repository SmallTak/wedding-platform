package com.wedding.platform.operations.feedback.web;

import com.wedding.platform.operations.feedback.persistence.entity.FeedbackPublishStatus;
import com.wedding.platform.operations.feedback.persistence.entity.FeedbackReviewStatus;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

/** 反馈数据传输对象定义，包含反馈接口的请求与响应结构。 */
public final class FeedbackDtos {

    private FeedbackDtos() {
    }

    /**
     * Upsert反馈请求记录。
     *
     * @param version 版本号
     * @param collectionId 作品集ID
     * @param creatorUserId 创作者用户ID
     * @param customerDisplayName 客户展示名称
     * @param rating 评分
     * @param content 字符串
     */
    public record UpsertFeedbackRequest(
            @PositiveOrZero(message = "Version must not be negative") Long version,
            @NotNull(message = "Collection id is required") Long collectionId,
            // 可空：为空时后端自动带出作品集的创作者
            Long creatorUserId,
            @NotBlank(message = "Customer display name is required")
            @Size(max = 100, message = "Customer display name is too long")
            String customerDisplayName,
            @NotNull(message = "Rating is required")
            @Min(value = 1, message = "Rating must be between 1 and 5")
            @Max(value = 5, message = "Rating must be between 1 and 5")
            Integer rating,
            @NotBlank(message = "Feedback content is required")
            @Size(max = 2000, message = "Feedback content is too long")
            String content
    ) {
    }

    /**
     * 客户反馈请求记录。
     *
     * @param version 版本号
     * @param collectionId 作品集ID
     * @param creatorUserId 创作者用户ID
     * @param rating 评分
     * @param content 字符串
     */
    public record CustomerFeedbackRequest(
            @PositiveOrZero(message = "Version must not be negative") Long version,
            @NotNull(message = "Collection id is required") Long collectionId,
            @NotNull(message = "Creator user id is required") Long creatorUserId,
            @NotNull(message = "Rating is required")
            @Min(value = 1, message = "Rating must be between 1 and 5")
            @Max(value = 5, message = "Rating must be between 1 and 5")
            Integer rating,
            @NotBlank(message = "Feedback content is required")
            @Size(max = 2000, message = "Feedback content is too long")
            String content
    ) {
    }

    /**
     * Reject请求记录。
     *
     * @param version 版本号
     * @param reason 原因说明
     */
    public record RejectRequest(
            @NotNull(message = "Version is required")
            @PositiveOrZero(message = "Version must not be negative")
            Long version,
            @NotBlank(message = "Rejection reason is required")
            @Size(max = 500, message = "Rejection reason is too long")
            String reason
    ) {
    }

    /**
     * 版本请求记录。
     *
     * @param version 版本号
     */
    public record VersionRequest(
            @NotNull(message = "Version is required")
            @PositiveOrZero(message = "Version must not be negative")
            Long version
    ) {
    }

    /**
     * Offline请求记录。
     *
     * @param version 版本号
     * @param reason 原因说明
     */
    public record OfflineRequest(
            @NotNull(message = "Version is required")
            @PositiveOrZero(message = "Version must not be negative")
            Long version,
            @NotBlank(message = "Offline reason is required")
            @Size(max = 500, message = "Offline reason is too long")
            String reason
    ) {
    }

    /**
     * Upsert回复请求记录。
     *
     * @param version 版本号
     * @param content 字符串
     */
    public record UpsertReplyRequest(
            @PositiveOrZero(message = "Version must not be negative") Long version,
            @NotBlank(message = "Reply content is required")
            @Size(max = 2000, message = "Reply content is too long")
            String content
    ) {
    }

    /**
     * 作品集汇总记录。
     *
     * @param id ID
     * @param title 标题
     * @param eventDate 活动日期
     * @param locationText 地点文本
     * @param creatorUserIds 创作者用户ID列表
     */
    public record CollectionSummary(
            Long id,
            String title,
            LocalDate eventDate,
            String locationText,
            List<Long> creatorUserIds
    ) {
    }

    /**
     * 创作者汇总记录。
     *
     * @param id ID
     * @param displayName 展示名称
     * @param professionalRoles 专业角色
     */
    public record CreatorSummary(Long id, String displayName, List<String> professionalRoles) {
    }

    /**
     * 回复响应记录。
     *
     * @param id ID
     * @param content 字符串
     * @param reviewStatus 审核状态
     * @param rejectionReason rejection原因
     * @param reviewedBy 已审核按
     * @param reviewedAt 已审核时间
     * @param publishedAt 已发布时间
     * @param createdAt 创建时间
     * @param updatedAt 更新时间
     * @param version 版本号
     */
    public record ReplyResponse(
            Long id,
            String content,
            FeedbackReviewStatus reviewStatus,
            String rejectionReason,
            Long reviewedBy,
            Instant reviewedAt,
            Instant publishedAt,
            Instant createdAt,
            Instant updatedAt,
            Long version
    ) {
    }

    /**
     * 反馈响应记录。
     *
     * @param id ID
     * @param collection 作品集汇总
     * @param creator 创作者
     * @param customerDisplayName 客户展示名称
     * @param rating 评分
     * @param content 字符串
     * @param reviewStatus 审核状态
     * @param rejectionReason rejection原因
     * @param reviewedBy 已审核按
     * @param reviewedAt 已审核时间
     * @param publishStatus 发布状态
     * @param publishedAt 已发布时间
     * @param offlineReason offline原因
     * @param submittedBy submitted按
     * @param createdAt 创建时间
     * @param updatedAt 更新时间
     * @param version 版本号
     * @param reply 回复
     */
    public record FeedbackResponse(
            Long id,
            CollectionSummary collection,
            CreatorSummary creator,
            String customerDisplayName,
            Integer rating,
            String content,
            FeedbackReviewStatus reviewStatus,
            String rejectionReason,
            Long reviewedBy,
            Instant reviewedAt,
            FeedbackPublishStatus publishStatus,
            Instant publishedAt,
            String offlineReason,
            Long submittedBy,
            Instant createdAt,
            Instant updatedAt,
            Long version,
            ReplyResponse reply
    ) {
    }

    /**
     * 反馈分页记录。
     *
     * @param content 内容
     * @param page 页码（从 0 开始）
     * @param size 每页条数
     * @param totalElements 总记录数
     * @param totalPages 总页数
     */
    public record FeedbackPage(
            List<FeedbackResponse> content,
            int page,
            int size,
            long totalElements,
            int totalPages
    ) {
    }

    /**
     * 反馈选项记录。
     *
     * @param collections 作品集
     * @param creators 创作者
     */
    public record FeedbackOptions(
            List<CollectionSummary> collections,
            List<CreatorSummary> creators
    ) {
    }

    /**
     * 客户反馈选项记录。
     *
     * @param collections 作品集
     * @param creators 创作者
     */
    public record CustomerFeedbackOptions(
            List<CollectionSummary> collections,
            List<CreatorSummary> creators
    ) {
    }
}
