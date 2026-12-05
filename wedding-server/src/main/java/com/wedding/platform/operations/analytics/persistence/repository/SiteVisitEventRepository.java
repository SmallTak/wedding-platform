package com.wedding.platform.operations.analytics.persistence.repository;

import com.wedding.platform.operations.analytics.persistence.entity.SiteVisitEvent;
import com.wedding.platform.operations.analytics.persistence.entity.SiteVisitType;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.List;

/** 站点访问事件数据访问接口，负责站点访问事件的持久化与查询。 */
public interface SiteVisitEventRepository extends JpaRepository<SiteVisitEvent, Long> {

    /**
     * 按事件类型和目标ID和Visitor哈希和会话存储桶判断是否存在站点访问事件。
     *
     * @param eventType 事件类型
     * @param targetId 目标ID
     * @param visitorHash visitor哈希
     * @param sessionBucket 会话存储桶
     * @return 是否成功
     */
    boolean existsByEventTypeAndTargetIdAndVisitorHashAndSessionBucket(
            SiteVisitType eventType,
            Long targetId,
            String visitorHash,
            Long sessionBucket
    );

    /**
     * 按事件类型统计数量站点访问事件。
     *
     * @param eventType 事件类型
     * @return 数量
     */
    long countByEventType(SiteVisitType eventType);

    /**
     * 按事件类型和事件日期在区间内统计数量站点访问事件。
     *
     * @param eventType 事件类型
     * @param startDate 开始日期
     * @param endDate 结束日期
     * @return 数量
     */
    long countByEventTypeAndEventDateBetween(
            SiteVisitType eventType,
            LocalDate startDate,
            LocalDate endDate
    );

    /**
     * 统计UniqueVisitors。
     *
     * @param eventType 事件类型
     * @param startDate 开始日期
     * @param endDate 结束日期
     * @return 数量
     */
    @Query("""
            SELECT COUNT(DISTINCT event.visitorHash)
            FROM SiteVisitEvent event
            WHERE event.eventType = :eventType
              AND event.eventDate BETWEEN :startDate AND :endDate
            """)
    long countUniqueVisitors(
            @Param("eventType") SiteVisitType eventType,
            @Param("startDate") LocalDate startDate,
            @Param("endDate") LocalDate endDate
    );

    /**
     * 站点访问事件相关操作。
     *
     * @param eventType 事件类型
     * @param startDate 开始日期
     * @param endDate 结束日期
     * @return Daily事件数量列表
     */
    @Query("""
            SELECT event.eventDate AS eventDate, COUNT(event.id) AS eventCount
            FROM SiteVisitEvent event
            WHERE event.eventType = :eventType
              AND event.eventDate BETWEEN :startDate AND :endDate
            GROUP BY event.eventDate
            ORDER BY event.eventDate
            """)
    List<DailyEventCount> dailyCounts(
            @Param("eventType") SiteVisitType eventType,
            @Param("startDate") LocalDate startDate,
            @Param("endDate") LocalDate endDate
    );

    /**
     * 站点访问事件相关操作。
     *
     * @param eventType 事件类型
     * @param startDate 开始日期
     * @param endDate 结束日期
     * @return Daily事件数量列表
     */
    @Query("""
            SELECT event.eventDate AS eventDate, COUNT(DISTINCT event.visitorHash) AS eventCount
            FROM SiteVisitEvent event
            WHERE event.eventType = :eventType
              AND event.eventDate BETWEEN :startDate AND :endDate
            GROUP BY event.eventDate
            ORDER BY event.eventDate
            """)
    List<DailyEventCount> dailyUniqueVisitors(
            @Param("eventType") SiteVisitType eventType,
            @Param("startDate") LocalDate startDate,
            @Param("endDate") LocalDate endDate
    );

    /**
     * 站点访问事件相关操作。
     *
     * @param eventType 事件类型
     * @param startDate 开始日期
     * @param endDate 结束日期
     * @param pageable 分页参数
     * @return 目标Traffic列表
     */
    @Query("""
            SELECT event.targetId AS targetId,
                   COUNT(event.id) AS views,
                   COUNT(DISTINCT event.visitorHash) AS uniqueVisitors
            FROM SiteVisitEvent event
            WHERE event.eventType = :eventType
              AND event.eventDate BETWEEN :startDate AND :endDate
            GROUP BY event.targetId
            ORDER BY COUNT(event.id) DESC, event.targetId
            """)
    List<TargetTraffic> topTargets(
            @Param("eventType") SiteVisitType eventType,
            @Param("startDate") LocalDate startDate,
            @Param("endDate") LocalDate endDate,
            Pageable pageable
    );

    /** Daily事件数量接口。 */
    interface DailyEventCount {
        /**
         * 获取事件日期。
         *
         * @return 日期
         */
        LocalDate getEventDate();

        /**
         * 获取事件数量。
         *
         * @return 数量
         */
        Long getEventCount();
    }

    /** 目标Traffic接口。 */
    interface TargetTraffic {
        /**
         * 获取目标ID。
         *
         * @return 数值结果
         */
        Long getTargetId();

        /**
         * 获取浏览。
         *
         * @return 数值结果
         */
        Long getViews();

        /**
         * 获取UniqueVisitors。
         *
         * @return 数值结果
         */
        Long getUniqueVisitors();
    }
}
