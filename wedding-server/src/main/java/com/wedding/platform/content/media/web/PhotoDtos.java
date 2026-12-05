package com.wedding.platform.content.media.web;

import com.wedding.platform.content.shared.CompareRole;
import com.wedding.platform.content.shared.ReviewStatus;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

import java.time.Instant;
import java.util.List;

/** 照片数据传输对象定义，包含照片接口的请求与响应结构。 */
public final class PhotoDtos {

    private PhotoDtos() {
    }

    /**
     * 重排照片请求记录。
     *
     * @param version 版本号
     * @param photoIds 照片ID列表
     */
    public record ReorderPhotosRequest(
            @NotNull(message = "Version is required")
            @PositiveOrZero(message = "Version must not be negative")
            Long version,
            @NotNull(message = "Photo ids are required")
            @Size(max = 1000, message = "A collection cannot reorder more than 1000 photos at once")
            List<@NotNull(message = "Photo id is required") Long> photoIds
    ) {
    }

    /**
     * 已设置封面请求记录。
     *
     * @param version 版本号
     * @param photoId 照片ID
     */
    public record SetCoverRequest(
            @NotNull(message = "Version is required")
            @PositiveOrZero(message = "Version must not be negative")
            Long version,
            @NotNull(message = "Photo id is required")
            Long photoId
    ) {
    }

    /** 一组妆前妆后对比：妆前一张、妆后一张。 */
    public record CompareGroupInput(
            @NotNull(message = "Before photo id is required")
            Long beforePhotoId,
            @NotNull(message = "After photo id is required")
            Long afterPhotoId
    ) {
    }

    /** 整体替换作品集的对比分组（传空列表表示清除全部对比）。 */
    public record SetCompareGroupsRequest(
            @NotNull(message = "Version is required")
            @PositiveOrZero(message = "Version must not be negative")
            Long version,
            @NotNull(message = "Compare groups are required")
            @Size(max = 50, message = "A collection cannot have more than 50 compare groups")
            List<@NotNull(message = "Compare group is required") CompareGroupInput> groups
    ) {
    }

    /**
     * 照片响应记录。
     *
     * @param id ID
     * @param originalName 原图名称
     * @param mimeType mime类型
     * @param fileSize 文件大小
     * @param width 整型数值
     * @param height 整型数值
     * @param previewUrl 预览链接
     * @param thumbnailUrl 缩略图链接
     * @param checksum 校验和
     * @param sortOrder 排序号
     * @param reviewStatus 审核状态
     * @param rejectionReason rejection原因
     * @param submittedAt submitted时间
     * @param reviewedAt 已审核时间
     * @param reviewedBy 已审核按
     * @param createdBy 已创建按
     * @param createdAt 创建时间
     * @param compareGroup 对比分组
     * @param compareRole 对比角色
     */
    public record PhotoResponse(
            Long id,
            String originalName,
            String mimeType,
            Long fileSize,
            Integer width,
            Integer height,
            String previewUrl,
            String thumbnailUrl,
            String checksum,
            Integer sortOrder,
            ReviewStatus reviewStatus,
            String rejectionReason,
            Instant submittedAt,
            Instant reviewedAt,
            Long reviewedBy,
            Long createdBy,
            Instant createdAt,
            Integer compareGroup,
            CompareRole compareRole
    ) {
    }

    /**
     * 照片Batch响应记录。
     *
     * @param collectionId 作品集ID
     * @param collectionVersion 作品集版本
     * @param coverPhotoId 封面照片ID
     * @param photos 照片
     */
    public record PhotoBatchResponse(
            Long collectionId,
            Long collectionVersion,
            Long coverPhotoId,
            List<PhotoResponse> photos
    ) {
    }
}
