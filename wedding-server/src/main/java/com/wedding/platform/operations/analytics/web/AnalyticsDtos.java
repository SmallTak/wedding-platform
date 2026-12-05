package com.wedding.platform.operations.analytics.web;

import com.wedding.platform.operations.analytics.persistence.entity.SiteVisitType;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;
import java.util.List;

/** 数据统计数据传输对象定义，包含数据统计接口的请求与响应结构。 */
public final class AnalyticsDtos {

    private AnalyticsDtos() {
    }

    /**
     * 记录访问请求记录。
     *
     * @param visitorId visitorID
     * @param type 类型
     * @param targetId 目标ID
     */
    public record RecordVisitRequest(
            @NotBlank(message = "Visitor id is required")
            @Size(max = 100, message = "Visitor id is too long")
            @Pattern(
                    regexp = "^[A-Za-z0-9_-]{16,100}$",
                    message = "Visitor id format is invalid"
            )
            String visitorId,
            @NotNull(message = "Visit type is required")
            SiteVisitType type,
            @Positive(message = "Target id must be positive")
            Long targetId
    ) {
    }

    /**
     * Traffic汇总记录。
     *
     * @param pageViews 分页浏览
     * @param uniqueVisitors 长整型数值
     * @param collectionViews 作品集浏览
     * @param inquiryCount 咨询数量
     * @param creatorUploadCount 创作者上传数量
     * @param pendingContent 待处理内容
     * @param rejectedContent 已驳回内容
     * @param publishedContent 已发布内容
     * @param offlineContent offline内容
     */
    public record TrafficSummary(
            long pageViews,
            long uniqueVisitors,
            long collectionViews,
            long inquiryCount,
            long creatorUploadCount,
            long pendingContent,
            long rejectedContent,
            long publishedContent,
            long offlineContent
    ) {
    }

    /**
     * DailyTrend记录。
     *
     * @param date 日期
     * @param pageViews 分页浏览
     * @param uniqueVisitors 长整型数值
     * @param collectionViews 作品集浏览
     * @param inquiryCount 咨询数量
     * @param creatorUploadCount 创作者上传数量
     */
    public record DailyTrend(
            LocalDate date,
            long pageViews,
            long uniqueVisitors,
            long collectionViews,
            long inquiryCount,
            long creatorUploadCount
    ) {
    }

    /**
     * Popular内容记录。
     *
     * @param targetId 目标ID
     * @param title 标题
     * @param coverThumbnailUrl 封面缩略图链接
     * @param favoriteCount 收藏数量
     * @param views 浏览
     * @param uniqueVisitors 长整型数值
     */
    public record PopularContent(
            Long targetId,
            String title,
            String coverThumbnailUrl,
            long favoriteCount,
            long views,
            long uniqueVisitors
    ) {
    }

    /**
     * 站点Totals记录。
     *
     * @param totalPageViews 合计分页浏览
     * @param todayPageViews today分页浏览
     * @param todayUniqueVisitors 长整型数值
     * @param totalCollections 合计作品集
     * @param publicCollections 公开作品集
     * @param totalFavorites 合计收藏
     * @param totalCustomers 合计客户
     * @param totalFeedback 合计反馈
     * @param totalPointsIssued 合计积分Issued
     */
    public record SiteTotals(
            long totalPageViews,
            long todayPageViews,
            long todayUniqueVisitors,
            long totalCollections,
            long publicCollections,
            long totalFavorites,
            long totalCustomers,
            long totalFeedback,
            long totalPointsIssued
    ) {
    }

    /**
     * 分类Stat记录。
     *
     * @param categoryId 分类ID
     * @param categoryName 分类名称
     * @param collectionCount 作品集数量
     * @param publicCount 公开数量
     */
    public record CategoryStat(
            Long categoryId,
            String categoryName,
            long collectionCount,
            long publicCount
    ) {
    }

    /**
     * 数据统计Overview记录。
     *
     * @param days 整型数值
     * @param startDate 开始日期
     * @param endDate 结束日期
     * @param summary 汇总
     * @param totals 站点Totals
     * @param trend 列表
     * @param topCollections top作品集
     * @param categories 分类
     */
    public record AnalyticsOverview(
            int days,
            LocalDate startDate,
            LocalDate endDate,
            TrafficSummary summary,
            SiteTotals totals,
            List<DailyTrend> trend,
            List<PopularContent> topCollections,
            List<CategoryStat> categories
    ) {
    }
}
