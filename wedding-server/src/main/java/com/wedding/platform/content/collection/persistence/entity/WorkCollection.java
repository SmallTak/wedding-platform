package com.wedding.platform.content.collection.persistence.entity;

import com.wedding.platform.content.shared.ContentVisibility;
import com.wedding.platform.content.shared.PublishStatus;
import com.wedding.platform.content.shared.ReviewStatus;
import com.wedding.platform.platform.persistence.BaseBusinessEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;
import java.time.LocalDate;

/** 作品集实体，对应数据表 work_collection。 */
@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "work_collection")
public class WorkCollection extends BaseBusinessEntity {

    @Column(nullable = false, length = 200)
    private String title;

    @Column(length = 5000)
    private String description;

    @Column(name = "event_date")
    private LocalDate eventDate;

    @Column(name = "region_code", length = 64)
    private String regionCode;

    @Column(name = "location_text", length = 300)
    private String locationText;

    @Column(name = "category_id", nullable = false)
    private Long categoryId;

    @Column(name = "cover_photo_id")
    private Long coverPhotoId;

    @Column(name = "cover_focus_x")
    private Double coverFocusX;

    @Column(name = "cover_focus_y")
    private Double coverFocusY;

    @Column(name = "hero_photo_id")
    private Long heroPhotoId;

    public void setCoverPhotoId(Long photoId) {
        if (!java.util.Objects.equals(coverPhotoId, photoId)) {
            coverFocusX = null;
            coverFocusY = null;
        }
        coverPhotoId = photoId;
    }

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 32)
    private ContentVisibility visibility;

    @Column(name = "access_password_hash")
    private String accessPasswordHash;

    @Enumerated(EnumType.STRING)
    @Column(name = "review_status", nullable = false, length = 32)
    private ReviewStatus reviewStatus;

    @Enumerated(EnumType.STRING)
    @Column(name = "publish_status", nullable = false, length = 32)
    private PublishStatus publishStatus;

    @Column(name = "published_at")
    private Instant publishedAt;

    @Column(name = "published_by")
    private Long publishedBy;

    @Column(name = "rejection_reason", length = 500)
    private String rejectionReason;

    @Column(name = "submitted_at")
    private Instant submittedAt;

    @Column(name = "reviewed_at")
    private Instant reviewedAt;

    @Column(name = "reviewed_by")
    private Long reviewedBy;

    @Column(name = "offline_reason", length = 500)
    private String offlineReason;

    @Column(name = "sort_order", nullable = false)
    private Integer sortOrder;

    @Column(name = "is_featured", nullable = false)
    private Boolean featured;

    @Column(name = "is_pinned", nullable = false)
    private Boolean pinned;

    /** 拖到妆后时浮出的一句。空则用分类上的默认句。 */
    @Column(name = "after_line", length = 40)
    private String afterLine;
}
