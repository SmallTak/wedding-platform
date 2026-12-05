package com.wedding.platform.operations.analytics.application;

import com.wedding.platform.content.collection.persistence.entity.WorkCollection;
import com.wedding.platform.content.collection.persistence.repository.WorkCollectionRepository;
import com.wedding.platform.content.collection.persistence.entity.ContentCategory;
import com.wedding.platform.content.collection.persistence.repository.ContentCategoryRepository;
import com.wedding.platform.content.media.persistence.entity.CollectionPhoto;
import com.wedding.platform.content.media.persistence.entity.MediaAsset;
import com.wedding.platform.content.media.persistence.repository.CollectionPhotoRepository;
import com.wedding.platform.content.media.persistence.repository.MediaAssetRepository;
import com.wedding.platform.customer.favorite.CustomerFavoriteRepository;
import com.wedding.platform.operations.feedback.persistence.repository.CustomerFeedbackRepository;
import com.wedding.platform.shop.persistence.PointLedgerRepository;
import com.wedding.platform.content.shared.ContentVisibility;
import com.wedding.platform.content.shared.PublishStatus;
import com.wedding.platform.content.shared.ReviewStatus;
import com.wedding.platform.operations.analytics.persistence.entity.SiteVisitEvent;
import com.wedding.platform.operations.analytics.persistence.entity.SiteVisitType;
import com.wedding.platform.operations.analytics.persistence.repository.SiteVisitEventRepository;
import com.wedding.platform.operations.analytics.web.AnalyticsDtos;
import com.wedding.platform.operations.inquiry.persistence.entity.ConsultationLead;
import com.wedding.platform.operations.inquiry.persistence.repository.ConsultationLeadRepository;
import com.wedding.platform.platform.web.ApiException;
import com.wedding.platform.system.account.persistence.entity.SystemUser;
import com.wedding.platform.system.account.persistence.repository.SystemUserRepository;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** 数据统计业务服务，处理数据统计相关业务逻辑。 */
@Service
public class AnalyticsService {

    private static final ZoneId BUSINESS_ZONE = ZoneId.of("Asia/Shanghai");
    private static final long SESSION_BUCKET_SECONDS = 30 * 60;
    private static final int MIN_DAYS = 7;
    private static final int MAX_DAYS = 90;

    private final SiteVisitEventRepository visitRepository;
    private final WorkCollectionRepository collectionRepository;
    private final ConsultationLeadRepository inquiryRepository;
    private final CollectionPhotoRepository photoRepository;
    private final SystemUserRepository userRepository;
    private final MediaAssetRepository assetRepository;
    private final CustomerFavoriteRepository favoriteRepository;
    private final PointLedgerRepository pointLedgerRepository;
    private final CustomerFeedbackRepository feedbackRepository;
    private final ContentCategoryRepository categoryRepository;

    /**
     * 构造数据统计服务。
     *
     * @param visitRepository 访问仓储
     * @param collectionRepository 作品集仓储
     * @param inquiryRepository 咨询仓储
     * @param photoRepository 照片仓储
     * @param userRepository 用户仓储
     * @param assetRepository 资源仓储
     * @param favoriteRepository 收藏仓储
     * @param pointLedgerRepository 积分流水仓储
     * @param feedbackRepository 反馈仓储
     * @param categoryRepository 分类仓储
     */
    public AnalyticsService(
            SiteVisitEventRepository visitRepository,
            WorkCollectionRepository collectionRepository,
            ConsultationLeadRepository inquiryRepository,
            CollectionPhotoRepository photoRepository,
            SystemUserRepository userRepository,
            MediaAssetRepository assetRepository,
            CustomerFavoriteRepository favoriteRepository,
            PointLedgerRepository pointLedgerRepository,
            CustomerFeedbackRepository feedbackRepository,
            ContentCategoryRepository categoryRepository
    ) {
        this.visitRepository = visitRepository;
        this.collectionRepository = collectionRepository;
        this.inquiryRepository = inquiryRepository;
        this.photoRepository = photoRepository;
        this.userRepository = userRepository;
        this.assetRepository = assetRepository;
        this.favoriteRepository = favoriteRepository;
        this.pointLedgerRepository = pointLedgerRepository;
        this.feedbackRepository = feedbackRepository;
        this.categoryRepository = categoryRepository;
    }

    /**
     * 记录访问。
     *
     * @param request 记录访问请求参数
     */
    public void recordVisit(AnalyticsDtos.RecordVisitRequest request) {
        Long targetId = normalizeTarget(request.type(), request.targetId());
        if (!trackable(request.type(), targetId)) {
            return;
        }

        Instant now = Instant.now();
        String visitorHash = hashVisitor(request.visitorId().trim());
        long sessionBucket = now.getEpochSecond() / SESSION_BUCKET_SECONDS;
        if (visitRepository.existsByEventTypeAndTargetIdAndVisitorHashAndSessionBucket(
                request.type(),
                targetId,
                visitorHash,
                sessionBucket
        )) {
            return;
        }

        SiteVisitEvent event = new SiteVisitEvent();
        event.setEventDate(now.atZone(BUSINESS_ZONE).toLocalDate());
        event.setEventType(request.type());
        event.setTargetId(targetId);
        event.setVisitorHash(visitorHash);
        event.setSessionBucket(sessionBucket);
        event.setCreatedAt(now);
        try {
            visitRepository.saveAndFlush(event);
        } catch (DataIntegrityViolationException ignored) {
            // Concurrent duplicate visits in the same session bucket count once.
        }
    }

    /**
     * 查询数据统计概览。
     *
     * @param adminId 管理端ID
     * @param days 整型数值
     * @return 数据统计Overview
     */
    @Transactional(readOnly = true)
    public AnalyticsDtos.AnalyticsOverview overview(Long adminId, int days) {
        requireAdmin(adminId);
        if (days < MIN_DAYS || days > MAX_DAYS) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "ANALYTICS_RANGE_INVALID",
                    "Analytics days must be between " + MIN_DAYS + " and " + MAX_DAYS);
        }

        LocalDate endDate = LocalDate.now(BUSINESS_ZONE);
        LocalDate startDate = endDate.minusDays(days - 1L);
        Instant startInstant = startDate.atStartOfDay(BUSINESS_ZONE).toInstant();
        Instant endInstant = endDate.plusDays(1).atStartOfDay(BUSINESS_ZONE).toInstant();
        Map<LocalDate, DailyAccumulator> trend = initializeTrend(startDate, endDate);

        applyDailyCounts(trend, visitRepository.dailyCounts(
                SiteVisitType.SITE, startDate, endDate), DailyMetric.PAGE_VIEWS);
        applyDailyCounts(trend, visitRepository.dailyUniqueVisitors(
                SiteVisitType.SITE, startDate, endDate), DailyMetric.UNIQUE_VISITORS);
        applyDailyCounts(trend, visitRepository.dailyCounts(
                SiteVisitType.COLLECTION, startDate, endDate), DailyMetric.COLLECTION_VIEWS);

        List<ConsultationLead> inquiries =
                inquiryRepository.findAllByDeletedFalseAndCreatedAtGreaterThanEqualAndCreatedAtLessThan(
                        startInstant,
                        endInstant
                );
        inquiries.forEach(inquiry -> trend.get(inquiry.getCreatedAt().atZone(BUSINESS_ZONE).toLocalDate())
                .inquiryCount++);

        List<CollectionPhoto> creatorUploads =
                photoRepository.findCreatorUploadsBetween(startInstant, endInstant, "CREATOR");
        creatorUploads.forEach(photo -> trend.get(photo.getCreatedAt().atZone(BUSINESS_ZONE).toLocalDate())
                .creatorUploadCount++);

        AnalyticsDtos.TrafficSummary summary = new AnalyticsDtos.TrafficSummary(
                visitRepository.countByEventTypeAndEventDateBetween(
                        SiteVisitType.SITE, startDate, endDate),
                visitRepository.countUniqueVisitors(
                        SiteVisitType.SITE, startDate, endDate),
                visitRepository.countByEventTypeAndEventDateBetween(
                        SiteVisitType.COLLECTION, startDate, endDate),
                inquiries.size(),
                creatorUploads.size(),
                collectionRepository.countByDeletedFalseAndReviewStatus(ReviewStatus.PENDING),
                collectionRepository.countByDeletedFalseAndReviewStatus(ReviewStatus.PARTIALLY_REJECTED),
                collectionRepository.countByDeletedFalseAndPublishStatus(PublishStatus.PUBLISHED),
                collectionRepository.countByDeletedFalseAndPublishStatus(PublishStatus.OFFLINE)
        );

        return new AnalyticsDtos.AnalyticsOverview(
                days,
                startDate,
                endDate,
                summary,
                siteTotals(endDate),
                trend.values().stream().map(DailyAccumulator::toResponse).toList(),
                topCollections(startDate, endDate),
                categoryStats()
        );
    }

    private Map<LocalDate, DailyAccumulator> initializeTrend(LocalDate startDate, LocalDate endDate) {
        Map<LocalDate, DailyAccumulator> trend = new LinkedHashMap<>();
        for (LocalDate date = startDate; !date.isAfter(endDate); date = date.plusDays(1)) {
            trend.put(date, new DailyAccumulator(date));
        }
        return trend;
    }

    private void applyDailyCounts(
            Map<LocalDate, DailyAccumulator> trend,
            List<SiteVisitEventRepository.DailyEventCount> counts,
            DailyMetric metric
    ) {
        counts.forEach(item -> {
            DailyAccumulator accumulator = trend.get(item.getEventDate());
            if (accumulator != null) {
                accumulator.set(metric, item.getEventCount() == null ? 0 : item.getEventCount());
            }
        });
    }

    private AnalyticsDtos.SiteTotals siteTotals(LocalDate today) {
        Long points = pointLedgerRepository.sumIssuedPoints();
        return new AnalyticsDtos.SiteTotals(
                visitRepository.countByEventType(SiteVisitType.SITE),
                visitRepository.countByEventTypeAndEventDateBetween(SiteVisitType.SITE, today, today),
                visitRepository.countUniqueVisitors(SiteVisitType.SITE, today, today),
                collectionRepository.countByDeletedFalse(),
                collectionRepository.countByDeletedFalseAndPublishStatusAndVisibility(
                        PublishStatus.PUBLISHED, ContentVisibility.PUBLIC),
                favoriteRepository.countByDeletedFalse(),
                userRepository.countByAccountTypeAndDeletedFalse("CUSTOMER"),
                feedbackRepository.countByDeletedFalse(),
                points == null ? 0 : points
        );
    }

    private List<AnalyticsDtos.CategoryStat> categoryStats() {
        Map<Long, WorkCollectionRepository.CategoryCollectionCount> counts = new HashMap<>();
        collectionRepository.countByCategory(PublishStatus.PUBLISHED, ContentVisibility.PUBLIC)
                .forEach(item -> counts.put(item.getCategoryId(), item));
        List<AnalyticsDtos.CategoryStat> stats = new ArrayList<>();
        for (ContentCategory category : categoryRepository.findAllByDeletedFalseOrderBySortOrderAscCreatedAtAsc()) {
            WorkCollectionRepository.CategoryCollectionCount count = counts.get(category.getId());
            stats.add(new AnalyticsDtos.CategoryStat(
                    category.getId(),
                    category.getName(),
                    count == null || count.getTotal() == null ? 0 : count.getTotal(),
                    count == null || count.getPublicCount() == null ? 0 : count.getPublicCount()
            ));
        }
        stats.sort(Comparator.comparingLong(AnalyticsDtos.CategoryStat::collectionCount).reversed());
        return stats;
    }

    private List<AnalyticsDtos.PopularContent> topCollections(LocalDate startDate, LocalDate endDate) {
        Map<Long, long[]> traffic = new HashMap<>();
        visitRepository.topTargets(
                        SiteVisitType.COLLECTION,
                        startDate,
                        endDate,
                        PageRequest.of(0, 10)
                ).forEach(item -> traffic.put(item.getTargetId(),
                        new long[]{item.getViews() == null ? 0 : item.getViews(),
                                item.getUniqueVisitors() == null ? 0 : item.getUniqueVisitors()}));

        Map<Long, Long> favorites = new HashMap<>();
        favoriteRepository.topByFavorites(PageRequest.of(0, 10))
                .forEach(item -> favorites.put(item.getCollectionId(),
                        item.getFavoriteCount() == null ? 0 : item.getFavoriteCount()));

        Set<Long> ids = new HashSet<>();
        ids.addAll(traffic.keySet());
        ids.addAll(favorites.keySet());

        return ids.stream()
                .filter(id -> collectionRepository.findByIdAndDeletedFalse(id).isPresent())
                .map(id -> {
                    WorkCollection collection = collectionRepository.findByIdAndDeletedFalse(id).orElse(null);
                    long[] visits = traffic.getOrDefault(id, new long[]{0, 0});
                    return new AnalyticsDtos.PopularContent(
                            id,
                            collection == null ? "作品集 #" + id : collection.getTitle(),
                            coverThumbnailUrl(collection),
                            favorites.getOrDefault(id,
                                    favoriteRepository.countByCollectionIdAndDeletedFalse(id)),
                            visits[0],
                            visits[1]
                    );
                })
                .sorted(Comparator.comparingLong(AnalyticsDtos.PopularContent::favoriteCount).reversed()
                        .thenComparing(Comparator.comparingLong(AnalyticsDtos.PopularContent::views).reversed())
                        .thenComparing(AnalyticsDtos.PopularContent::targetId))
                .limit(10)
                .toList();
    }

    private String coverThumbnailUrl(WorkCollection collection) {
        if (collection == null || collection.getCoverPhotoId() == null) {
            return null;
        }
        CollectionPhoto cover = photoRepository
                .findByIdAndCollectionIdAndDeletedFalse(collection.getCoverPhotoId(), collection.getId())
                .orElse(null);
        if (cover == null) {
            return null;
        }
        MediaAsset asset = assetRepository.findById(cover.getAssetId()).orElse(null);
        if (asset == null || asset.getThumbnailPath() == null) {
            return null;
        }
        return "/media/" + asset.getThumbnailPath().replace('\\', '/');
    }

    private Long normalizeTarget(SiteVisitType type, Long targetId) {
        if (SiteVisitType.SITE == type) {
            if (targetId != null) {
                throw new ApiException(HttpStatus.BAD_REQUEST, "ANALYTICS_TARGET_INVALID",
                        "Site visits must not include a target id");
            }
            return 0L;
        }
        if (targetId == null) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "ANALYTICS_TARGET_REQUIRED",
                    "Content visits require a target id");
        }
        return targetId;
    }

    private boolean trackable(SiteVisitType type, Long targetId) {
        if (SiteVisitType.SITE == type) {
            return true;
        }
        return collectionRepository.findByIdAndDeletedFalseAndPublishStatus(
                        targetId, PublishStatus.PUBLISHED)
                .filter(collection -> ContentVisibility.HIDDEN != collection.getVisibility())
                .isPresent();
    }

    private String hashVisitor(String visitorId) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(digest.digest(visitorId.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException("SHA-256 is not available", exception);
        }
    }

    private SystemUser requireAdmin(Long adminId) {
        SystemUser admin = userRepository.findById(adminId)
                .filter(user -> !Boolean.TRUE.equals(user.getDeleted()))
                .filter(user -> "ACTIVE".equals(user.getAccountStatus()))
                .orElseThrow(() -> new ApiException(HttpStatus.UNAUTHORIZED, "ACCOUNT_NOT_FOUND",
                        "Account is not available"));
        if (!"ADMIN".equals(admin.getAccountType())) {
            throw new ApiException(HttpStatus.FORBIDDEN, "ANALYTICS_ACCESS_DENIED",
                    "Only administrators can view analytics");
        }
        return admin;
    }

    /** Daily指标枚举。 */
    private enum DailyMetric {
        PAGE_VIEWS,
        UNIQUE_VISITORS,
        COLLECTION_VIEWS
    }

    /** DailyAccumulator。 */
    private static final class DailyAccumulator {

        private final LocalDate date;
        private long pageViews;
        private long uniqueVisitors;
        private long collectionViews;
        private long inquiryCount;
        private long creatorUploadCount;

        private DailyAccumulator(LocalDate date) {
            this.date = date;
        }

        private void set(DailyMetric metric, long value) {
            switch (metric) {
                case PAGE_VIEWS -> pageViews = value;
                case UNIQUE_VISITORS -> uniqueVisitors = value;
                case COLLECTION_VIEWS -> collectionViews = value;
            }
        }

        private AnalyticsDtos.DailyTrend toResponse() {
            return new AnalyticsDtos.DailyTrend(
                    date,
                    pageViews,
                    uniqueVisitors,
                    collectionViews,
                    inquiryCount,
                    creatorUploadCount
            );
        }
    }
}
