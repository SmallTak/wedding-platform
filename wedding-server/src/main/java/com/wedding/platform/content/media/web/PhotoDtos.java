package com.wedding.platform.content.media.web;

import com.wedding.platform.content.shared.CompareRole;
import com.wedding.platform.content.shared.ReviewStatus;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

import java.time.Instant;
import java.util.List;

public final class PhotoDtos {

    private PhotoDtos() {
    }

    public record ReorderPhotosRequest(
            @NotNull(message = "Version is required")
            @PositiveOrZero(message = "Version must not be negative")
            Long version,
            @NotNull(message = "Photo ids are required")
            @Size(max = 1000, message = "A collection cannot reorder more than 1000 photos at once")
            List<@NotNull(message = "Photo id is required") Long> photoIds
    ) {
    }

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

    public record PhotoBatchResponse(
            Long collectionId,
            Long collectionVersion,
            Long coverPhotoId,
            List<PhotoResponse> photos
    ) {
    }
}
