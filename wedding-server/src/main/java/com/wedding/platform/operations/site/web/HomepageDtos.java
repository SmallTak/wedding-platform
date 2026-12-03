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

public final class HomepageDtos {

    private HomepageDtos() {
    }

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

    public record ReplaceFeaturesRequest(
            @NotNull(message = "Feature items are required")
            @Size(max = 60, message = "Homepage cannot contain more than 60 configured features")
            List<@Valid FeatureItemRequest> items
    ) {
    }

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

    public record FeatureOptions(
            List<PublicFeedbackDtos.Feedback> feedback,
            List<FeatureItem> features
    ) {
    }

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

    public record ReplaceCarouselRequest(
            @NotNull(message = "Carousel items are required")
            @Size(max = 5, message = "Homepage carousel cannot contain more than 5 photos")
            List<@Valid CarouselItemRequest> items
    ) {
    }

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

    public record CarouselOptions(
            List<CarouselCandidate> candidates,
            List<CarouselItem> items
    ) {
    }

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

    public record PublicHomepage(
            List<CarouselSlide> carousel,
            List<PublicCollectionDtos.CollectionSummary> collections,
            List<PublicFeedbackDtos.Feedback> feedback,
            List<HeroPhoto> heroPhotos,
            List<ServiceCatalogDtos.Group> serviceGroups,
            About about
    ) {
    }

    public record Offering(Long id, String name) {
    }

    public record About(
            String summary,
            List<Offering> offerings
    ) {
    }

    public record AboutSettings(
            String summary,
            List<Offering> offerings,
            Long version
    ) {
    }

    public record UpdateAboutRequest(
            @NotNull(message = "Version is required")
            @PositiveOrZero(message = "Version must not be negative")
            Long version,
            @NotBlank(message = "Summary is required")
            @Size(max = 400, message = "Summary is too long")
            String summary
    ) {
    }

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
