package com.wedding.platform.operations.site.web;

import com.wedding.platform.content.publication.web.PublicCollectionDtos;
import com.wedding.platform.operations.feedback.web.PublicFeedbackDtos;
import com.wedding.platform.operations.site.persistence.entity.HomepageFeatureTargetType;
import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/** 首页数据传输对象定义，包含首页接口的请求与响应结构。 */
public final class HomepageDtos {

    private HomepageDtos() {
    }

    /**
     * 特性项请求记录。
     *
     * @param targetType 目标类型
     * @param targetId 目标ID
     * @param sortOrder 排序号
     * @param pinned 布尔值
     */
    public record FeatureItemRequest(
            @NotNull(message = "Target type is required")
            HomepageFeatureTargetType targetType,
            @NotNull(message = "Target id is required")
            Long targetId,
            @NotNull(message = "Sort order is required")
            @PositiveOrZero(message = "Sort order must not be negative")
            Integer sortOrder,
            @NotNull(message = "Pinned state is required")
            Boolean pinned
    ) {
    }

    /**
     * 替换特性请求记录。
     *
     * @param items 项
     */
    public record ReplaceFeaturesRequest(
            @NotNull(message = "Feature items are required")
            @Size(max = 60, message = "Homepage cannot contain more than 60 configured features")
            List<@Valid FeatureItemRequest> items
    ) {
    }

    /**
     * 特性项记录。
     *
     * @param id ID
     * @param targetType 目标类型
     * @param targetId 目标ID
     * @param sortOrder 排序号
     * @param pinned 布尔值
     * @param version 版本号
     * @param valid 是否有效
     * @param invalidReason invalid原因
     * @param title 标题
     */
    public record FeatureItem(
            Long id,
            HomepageFeatureTargetType targetType,
            Long targetId,
            Integer sortOrder,
            Boolean pinned,
            Long version,
            boolean valid,
            String invalidReason,
            String title
    ) {
    }

    /**
     * 特性选项记录。
     *
     * @param feedback 反馈
     * @param features 特性
     */
    public record FeatureOptions(
            List<PublicFeedbackDtos.Feedback> feedback,
            List<FeatureItem> features
    ) {
    }

    /**
     * 轮播图项请求记录。
     *
     * @param photoId 照片ID
     * @param sortOrder 排序号
     * @param focalX 高精度数值
     * @param focalY 高精度数值
     */
    public record CarouselItemRequest(
            @NotNull(message = "Photo id is required")
            Long photoId,
            @NotNull(message = "Sort order is required")
            @PositiveOrZero(message = "Sort order must not be negative")
            Integer sortOrder,
            @NotNull(message = "Horizontal focal point is required")
            @DecimalMin(value = "0.0", message = "Horizontal focal point must be at least 0")
            @DecimalMax(value = "100.0", message = "Horizontal focal point must not exceed 100")
            BigDecimal focalX,
            @NotNull(message = "Vertical focal point is required")
            @DecimalMin(value = "0.0", message = "Vertical focal point must be at least 0")
            @DecimalMax(value = "100.0", message = "Vertical focal point must not exceed 100")
            BigDecimal focalY
    ) {
    }

    /**
     * 替换轮播图请求记录。
     *
     * @param items 项
     */
    public record ReplaceCarouselRequest(
            @NotNull(message = "Carousel items are required")
            @Size(max = 5, message = "Homepage carousel cannot contain more than 5 photos")
            List<@Valid CarouselItemRequest> items
    ) {
    }

    /**
     * 轮播图候选记录。
     *
     * @param photoId 照片ID
     * @param collectionId 作品集ID
     * @param collectionTitle 作品集标题
     * @param description 描述
     * @param eventDate 活动日期
     * @param locationText 地点文本
     * @param originalUrl 原图链接
     * @param previewUrl 预览链接
     * @param thumbnailUrl 缩略图链接
     * @param width 整型数值
     * @param height 整型数值
     */
    public record CarouselCandidate(
            Long photoId,
            Long collectionId,
            String collectionTitle,
            String description,
            LocalDate eventDate,
            String locationText,
            String originalUrl,
            String previewUrl,
            String thumbnailUrl,
            Integer width,
            Integer height
    ) {
    }

    /**
     * 轮播图项记录。
     *
     * @param id ID
     * @param photoId 照片ID
     * @param collectionId 作品集ID
     * @param collectionTitle 作品集标题
     * @param description 描述
     * @param eventDate 活动日期
     * @param locationText 地点文本
     * @param originalUrl 原图链接
     * @param previewUrl 预览链接
     * @param thumbnailUrl 缩略图链接
     * @param width 整型数值
     * @param height 整型数值
     * @param sortOrder 排序号
     * @param focalX 高精度数值
     * @param focalY 高精度数值
     * @param valid 是否有效
     * @param invalidReason invalid原因
     * @param version 版本号
     */
    public record CarouselItem(
            Long id,
            Long photoId,
            Long collectionId,
            String collectionTitle,
            String description,
            LocalDate eventDate,
            String locationText,
            String originalUrl,
            String previewUrl,
            String thumbnailUrl,
            Integer width,
            Integer height,
            Integer sortOrder,
            BigDecimal focalX,
            BigDecimal focalY,
            boolean valid,
            String invalidReason,
            Long version
    ) {
    }

    /**
     * 轮播图选项记录。
     *
     * @param candidates 候选
     * @param items 项
     */
    public record CarouselOptions(
            List<CarouselCandidate> candidates,
            List<CarouselItem> items
    ) {
    }

    /**
     * 轮播图Slide记录。
     *
     * @param photoId 照片ID
     * @param collectionId 作品集ID
     * @param collectionTitle 作品集标题
     * @param description 描述
     * @param eventDate 活动日期
     * @param locationText 地点文本
     * @param originalUrl 原图链接
     * @param previewUrl 预览链接
     * @param thumbnailUrl 缩略图链接
     * @param width 整型数值
     * @param height 整型数值
     * @param focalX 高精度数值
     * @param focalY 高精度数值
     */
    public record CarouselSlide(
            Long photoId,
            Long collectionId,
            String collectionTitle,
            String description,
            LocalDate eventDate,
            String locationText,
            String originalUrl,
            String previewUrl,
            String thumbnailUrl,
            Integer width,
            Integer height,
            BigDecimal focalX,
            BigDecimal focalY
    ) {
    }

    /**
     * 公开首页记录。
     *
     * @param carousel 轮播图
     * @param collections 作品集
     * @param feedback 反馈
     * @param heroPhotos hero照片
     * @param serviceGroups 服务分组
     * @param about 关于
     */
    public record PublicHomepage(
            List<CarouselSlide> carousel,
            List<CarouselSlide> miniappCarousel,
            List<PublicCollectionDtos.CollectionSummary> collections,
            List<PublicFeedbackDtos.Feedback> feedback,
            List<HeroPhoto> heroPhotos,
            List<ServiceCatalogDtos.Group> serviceGroups,
            About about
    ) {
    }

    /**
     * Offering记录。
     *
     * @param id ID
     * @param name 名称
     */
    public record Offering(Long id, String name) {
    }

    /**
     * 关于记录。
     *
     * @param summary 汇总
     * @param offerings 列表
     */
    public record About(
            String summary,
            List<Offering> offerings
    ) {
    }

    /**
     * 关于设置记录。
     *
     * @param summary 汇总
     * @param offerings 列表
     * @param version 版本号
     */
    public record AboutSettings(
            String summary,
            List<Offering> offerings,
            Long version
    ) {
    }

    /**
     * 更新关于请求记录。
     *
     * @param version 版本号
     * @param summary 汇总
     */
    public record UpdateAboutRequest(
            @NotNull(message = "Version is required")
            @PositiveOrZero(message = "Version must not be negative")
            Long version,
            @NotBlank(message = "Summary is required")
            @Size(max = 400, message = "Summary is too long")
            String summary
    ) {
    }

    /**
     * Hero照片记录。
     *
     * @param photoId 照片ID
     * @param collectionId 作品集ID
     * @param originalUrl 原图链接
     * @param previewUrl 预览链接
     * @param thumbnailUrl 缩略图链接
     * @param width 整型数值
     * @param height 整型数值
     */
    public record HeroPhoto(
            Long photoId,
            Long collectionId,
            String originalUrl,
            String previewUrl,
            String thumbnailUrl,
            Integer width,
            Integer height
    ) {
    }
}
