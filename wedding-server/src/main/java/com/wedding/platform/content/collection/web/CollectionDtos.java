package com.wedding.platform.content.collection.web;

import com.wedding.platform.content.shared.ContentVisibility;
import com.wedding.platform.content.shared.PublishStatus;
import com.wedding.platform.content.shared.ReviewStatus;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

/** 作品集数据传输对象定义，包含作品集接口的请求与响应结构。 */
public final class CollectionDtos {

    private CollectionDtos() {
    }

    /**
     * 创建作品集请求记录。
     *
     * @param title 标题
     * @param description 描述
     * @param eventDate 活动日期
     * @param regionCode 地区编码
     * @param locationText 地点文本
     * @param categoryId 分类ID
     * @param tagIds 标签ID列表
     * @param afterLine 妆后一句，可空
     */
    public record CreateCollectionRequest(
            @NotBlank(message = "Title is required")
            @Size(max = 200, message = "Title is too long")
            String title,
            @Size(max = 5000, message = "Description is too long")
            String description,
            LocalDate eventDate,
            @Size(max = 64, message = "Region code is too long")
            String regionCode,
            @Size(max = 300, message = "Location text is too long")
            String locationText,
            @NotNull(message = "Category id is required")
            Long categoryId,
            @NotNull(message = "Tag ids are required")
            @Size(max = 20, message = "A collection cannot have more than 20 tags")
            List<@NotNull(message = "Tag id is required") Long> tagIds,
            @Size(max = 40, message = "After line is too long")
            String afterLine
    ) {
    }

    /**
     * 更新作品集请求记录。
     *
     * @param version 版本号
     * @param title 标题
     * @param description 描述
     * @param eventDate 活动日期
     * @param regionCode 地区编码
     * @param locationText 地点文本
     * @param categoryId 分类ID
     * @param tagIds 标签ID列表
     * @param afterLine 妆后一句，可空
     */
    public record UpdateCollectionRequest(
            @NotNull(message = "Version is required")
            @PositiveOrZero(message = "Version must not be negative")
            Long version,
            @NotBlank(message = "Title is required")
            @Size(max = 200, message = "Title is too long")
            String title,
            @Size(max = 5000, message = "Description is too long")
            String description,
            LocalDate eventDate,
            @Size(max = 64, message = "Region code is too long")
            String regionCode,
            @Size(max = 300, message = "Location text is too long")
            String locationText,
            @NotNull(message = "Category id is required")
            Long categoryId,
            @NotNull(message = "Tag ids are required")
            @Size(max = 20, message = "A collection cannot have more than 20 tags")
            List<@NotNull(message = "Tag id is required") Long> tagIds,
            @Size(max = 40, message = "After line is too long")
            String afterLine
    ) {
    }

    /**
     * 分配作品集创作者请求记录。
     *
     * @param version 版本号
     * @param creatorUserIds 创作者用户ID列表
     */
    public record AssignCollectionCreatorsRequest(
            @NotNull(message = "Version is required")
            @PositiveOrZero(message = "Version must not be negative")
            Long version,
            @NotNull(message = "Creator user ids are required")
            @Size(max = 100, message = "A collection cannot have more than 100 creators")
            List<@NotNull(message = "Creator user id is required") Long> creatorUserIds
    ) {
    }

    /**
     * 分类汇总记录。
     *
     * @param id ID
     * @param name 名称
     * @param parentId 父ID
     * @param selectable 布尔值
     */
    public record CategorySummary(Long id, String name, Long parentId, boolean selectable) {
        /**
         * 构造分类汇总。
         *
         * @param id ID
         * @param name 名称
         */
        public CategorySummary(Long id, String name) { this(id, name, null, true); }
    }

    /**
     * 标签汇总记录。
     *
     * @param id ID
     * @param name 名称
     */
    public record TagSummary(Long id, String name) {
    }

    /**
     * 创作者响应记录。
     *
     * @param userId 用户ID
     * @param displayName 展示名称
     * @param avatarPath 头像路径
     * @param accountStatus 账号状态
     * @param professionalRoles 专业角色
     * @param joinedAt 已拼接时间
     */
    public record CreatorResponse(
            Long userId,
            String displayName,
            String avatarPath,
            String accountStatus,
            List<String> professionalRoles,
            Instant joinedAt
    ) {
    }

    /**
     * 作品集选项响应记录。
     *
     * @param categories 分类
     * @param tags 标签
     */
    public record CollectionOptionsResponse(
            List<CategorySummary> categories,
            List<TagSummary> tags
    ) {
    }

    /**
     * 作品集响应记录。
     *
     * @param id ID
     * @param title 标题
     * @param description 描述
     * @param eventDate 活动日期
     * @param regionCode 地区编码
     * @param locationText 地点文本
     * @param category 分类
     * @param tags 标签
     * @param coverPhotoId 封面照片ID
     * @param coverThumbnailUrl 封面缩略图链接
     * @param visibility 可见性
     * @param reviewStatus 审核状态
     * @param publishStatus 发布状态
     * @param rejectionReason rejection原因
     * @param submittedAt submitted时间
     * @param reviewedAt 已审核时间
     * @param reviewedBy 已审核按
     * @param publishedAt 已发布时间
     * @param publishedBy 已发布按
     * @param offlineReason offline原因
     * @param sortOrder 排序号
     * @param featured 是否精选
     * @param pinned 布尔值
     * @param createdBy 已创建按
     * @param updatedBy 已更新按
     * @param createdAt 创建时间
     * @param updatedAt 更新时间
     * @param version 版本号
     * @param creators 创作者
     * @param favoriteCount 收藏数量
     * @param afterLine 妆后一句
     */
    public record CollectionResponse(
            Long id,
            String title,
            String description,
            LocalDate eventDate,
            String regionCode,
            String locationText,
            CategorySummary category,
            List<TagSummary> tags,
            Long coverPhotoId,
            String coverThumbnailUrl,
            ContentVisibility visibility,
            ReviewStatus reviewStatus,
            PublishStatus publishStatus,
            String rejectionReason,
            Instant submittedAt,
            Instant reviewedAt,
            Long reviewedBy,
            Instant publishedAt,
            Long publishedBy,
            String offlineReason,
            Integer sortOrder,
            Boolean featured,
            Boolean pinned,
            Long createdBy,
            Long updatedBy,
            Instant createdAt,
            Instant updatedAt,
            Long version,
            List<CreatorResponse> creators,
            long favoriteCount,
            String afterLine
    ) {
    }

    /**
     * 作品集分页响应记录。
     *
     * @param content 内容
     * @param page 页码（从 0 开始）
     * @param size 每页条数
     * @param totalElements 总记录数
     * @param totalPages 总页数
     */
    public record CollectionPageResponse(
            List<CollectionResponse> content,
            int page,
            int size,
            long totalElements,
            int totalPages
    ) {
    }
}
