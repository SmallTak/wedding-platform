package com.wedding.platform.content.review.web;

import com.wedding.platform.content.collection.web.CollectionDtos;
import com.wedding.platform.content.media.web.PhotoDtos;
import com.wedding.platform.content.review.persistence.entity.ReviewItemStatus;
import com.wedding.platform.content.review.persistence.entity.ReviewItemType;
import com.wedding.platform.content.review.persistence.entity.ReviewTargetType;
import com.wedding.platform.content.review.persistence.entity.ReviewTaskStatus;
import com.wedding.platform.content.shared.ContentVisibility;
import com.wedding.platform.content.shared.PublishStatus;
import com.wedding.platform.content.shared.ReviewStatus;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

import java.time.Instant;
import java.util.List;

/** 审核数据传输对象定义，包含审核接口的请求与响应结构。 */
public final class ReviewDtos {

    private ReviewDtos() {
    }

    /** 照片Decision枚举。 */
    public enum PhotoDecision {
        APPROVE,
        REJECT
    }

    /** 审核Decision枚举。 */
    public enum ReviewDecision {
        APPROVE,
        REJECT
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
     * 审核照片请求记录。
     *
     * @param version 版本号
     * @param photoIds 照片ID列表
     * @param decision 照片Decision
     * @param reason 原因说明
     */
    public record ReviewPhotosRequest(
            @NotNull(message = "Version is required")
            @PositiveOrZero(message = "Version must not be negative")
            Long version,
            @NotEmpty(message = "Photo ids are required")
            @Size(max = 1000, message = "A review batch cannot contain more than 1000 photos")
            List<@NotNull(message = "Photo id is required") Long> photoIds,
            @NotNull(message = "Decision is required")
            PhotoDecision decision,
            @Size(max = 500, message = "Rejection reason is too long")
            String reason
    ) {
    }

    /**
     * 审核字段请求记录。
     *
     * @param version 版本号
     * @param reviewItemIds 审核项ID列表
     * @param decision 审核Decision
     * @param reason 原因说明
     */
    public record ReviewFieldsRequest(
            @NotNull(message = "Version is required")
            @PositiveOrZero(message = "Version must not be negative")
            Long version,
            @NotEmpty(message = "Review item ids are required")
            @Size(max = 100, message = "A field review batch cannot contain more than 100 items")
            List<@NotNull(message = "Review item id is required") Long> reviewItemIds,
            @NotNull(message = "Decision is required")
            ReviewDecision decision,
            @Size(max = 500, message = "Rejection reason is too long")
            String reason
    ) {
    }

    /**
     * Reject作品集请求记录。
     *
     * @param version 版本号
     * @param reason 原因说明
     */
    public record RejectCollectionRequest(
            @NotNull(message = "Version is required")
            @PositiveOrZero(message = "Version must not be negative")
            Long version,
            @NotBlank(message = "Rejection reason is required")
            @Size(max = 500, message = "Rejection reason is too long")
            String reason
    ) {
    }

    /**
     * 发布作品集请求记录。
     *
     * @param version 版本号
     * @param visibility 可见性
     * @param accessPassword 访问密码
     * @param featured 是否精选
     * @param pinned 布尔值
     * @param sortOrder 排序号
     */
    public record PublishCollectionRequest(
            @NotNull(message = "Version is required")
            @PositiveOrZero(message = "Version must not be negative")
            Long version,
            @NotNull(message = "Visibility is required")
            ContentVisibility visibility,
            @Size(max = 64, message = "Access password is too long")
            String accessPassword,
            @NotNull(message = "Featured flag is required")
            Boolean featured,
            @NotNull(message = "Pinned flag is required")
            Boolean pinned,
            @NotNull(message = "Sort order is required")
            Integer sortOrder
    ) {
    }

    /**
     * Offline作品集请求记录。
     *
     * @param version 版本号
     * @param reason 原因说明
     */
    public record OfflineCollectionRequest(
            @NotNull(message = "Version is required")
            @PositiveOrZero(message = "Version must not be negative")
            Long version,
            @NotBlank(message = "Offline reason is required")
            @Size(max = 500, message = "Offline reason is too long")
            String reason
    ) {
    }

    /**
     * 审核队列项记录。
     *
     * @param id ID
     * @param title 标题
     * @param categoryName 分类名称
     * @param coverThumbnailUrl 封面缩略图链接
     * @param reviewStatus 审核状态
     * @param publishStatus 发布状态
     * @param rejectionReason rejection原因
     * @param submittedAt submitted时间
     * @param updatedAt 更新时间
     * @param version 版本号
     * @param pendingFields 待处理字段
     * @param rejectedFields 已驳回字段
     * @param approvedFields 已通过字段
     * @param totalPhotos 合计照片
     * @param pendingPhotos 待处理照片
     * @param rejectedPhotos 已驳回照片
     * @param approvedPhotos 已通过照片
     */
    public record ReviewQueueItem(
            Long id,
            String title,
            String categoryName,
            Long coverPhotoId,
            String coverThumbnailUrl,
            ReviewStatus reviewStatus,
            PublishStatus publishStatus,
            String rejectionReason,
            Instant submittedAt,
            Instant updatedAt,
            Long version,
            long pendingFields,
            long rejectedFields,
            long approvedFields,
            long totalPhotos,
            long pendingPhotos,
            long rejectedPhotos,
            long approvedPhotos
    ) {
    }

    /**
     * 审核队列响应记录。
     *
     * @param content 内容
     * @param page 页码（从 0 开始）
     * @param size 每页条数
     * @param totalElements 总记录数
     * @param totalPages 总页数
     */
    public record ReviewQueueResponse(
            List<ReviewQueueItem> content,
            int page,
            int size,
            long totalElements,
            int totalPages
    ) {
    }

    /**
     * 审核详情响应记录。
     *
     * @param collection 作品集响应
     * @param photoBatch 照片Batch
     * @param reviewHistory 审核History
     */
    public record ReviewDetailResponse(
            CollectionDtos.CollectionResponse collection,
            PhotoDtos.PhotoBatchResponse photoBatch,
            ReviewHistoryResponse reviewHistory
    ) {
    }

    /**
     * 审核项响应记录。
     *
     * @param id ID
     * @param itemType 项类型
     * @param businessId 业务ID
     * @param fieldKey 字段键
     * @param fieldLabel 字段标签
     * @param snapshotJson snapshotJSON
     * @param displayValue 展示值
     * @param revisionNo 修订编号
     * @param status 状态
     * @param rejectionReason rejection原因
     * @param reviewedBy 已审核按
     * @param reviewedAt 已审核时间
     * @param current 是否电流
     */
    public record ReviewItemResponse(
            Long id,
            ReviewItemType itemType,
            Long businessId,
            String fieldKey,
            String fieldLabel,
            String snapshotJson,
            String displayValue,
            Integer revisionNo,
            ReviewItemStatus status,
            String rejectionReason,
            Long reviewedBy,
            Instant reviewedAt,
            Boolean current
    ) {
    }

    /**
     * 审核修订响应记录。
     *
     * @param id ID
     * @param targetType 目标类型
     * @param targetId 目标ID
     * @param revisionNo 修订编号
     * @param submittedBy submitted按
     * @param submittedAt submitted时间
     * @param status 状态
     * @param items 项
     */
    public record ReviewRevisionResponse(
            Long id,
            ReviewTargetType targetType,
            Long targetId,
            Integer revisionNo,
            Long submittedBy,
            Instant submittedAt,
            ReviewTaskStatus status,
            List<ReviewItemResponse> items
    ) {
    }

    /**
     * 审核History响应记录。
     *
     * @param currentItems 电流项
     * @param revisions 修订
     */
    public record ReviewHistoryResponse(
            List<ReviewItemResponse> currentItems,
            List<ReviewRevisionResponse> revisions
    ) {
    }

    /**
     * 仪表盘Overview响应记录。
     *
     * @param pendingReviews 待处理审核
     * @param rejectedCollections 已驳回作品集
     * @param readyToPublish 就绪目标发布
     * @param publishedCollections 已发布作品集
     * @param recentReviews 最近审核
     */
    public record DashboardOverviewResponse(
            long pendingReviews,
            long rejectedCollections,
            long readyToPublish,
            long publishedCollections,
            List<ReviewQueueItem> recentReviews
    ) {
    }
}
