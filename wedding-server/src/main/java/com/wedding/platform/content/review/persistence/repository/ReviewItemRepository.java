package com.wedding.platform.content.review.persistence.repository;

import com.wedding.platform.content.review.persistence.entity.ReviewItem;
import com.wedding.platform.content.review.persistence.entity.ReviewItemType;
import com.wedding.platform.content.review.persistence.entity.ReviewTargetType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

/** 审核项数据访问接口，负责审核项的持久化与查询。 */
public interface ReviewItemRepository extends JpaRepository<ReviewItem, Long> {

    /**
     * 按任务ID订单按IDAsc查询查询全部。
     *
     * @param taskId 任务ID
     * @return 审核项列表
     */
    List<ReviewItem> findAllByTaskIdOrderByIdAsc(Long taskId);

    /**
     * 按任务IDIn订单按任务IDDescIDAsc查询查询全部。
     *
     * @param taskIds 任务ID列表
     * @return 审核项列表
     */
    List<ReviewItem> findAllByTaskIdInOrderByTaskIdDescIdAsc(List<Long> taskIds);

    /**
     * 查询电流项。
     *
     * @param targetType 目标类型
     * @param targetId 目标ID
     * @return 审核项列表
     */
    @Query("""
            SELECT item
            FROM ReviewItem item
            JOIN ReviewTask task ON task.id = item.taskId
            WHERE task.targetType = :targetType
              AND task.targetId = :targetId
              AND item.current = true
            ORDER BY item.itemType, item.fieldKey, item.businessId
            """)
    List<ReviewItem> findCurrentItems(
            @Param("targetType") ReviewTargetType targetType,
            @Param("targetId") Long targetId
    );

    /**
     * 按类型查询查询电流项。
     *
     * @param targetType 目标类型
     * @param targetId 目标ID
     * @param itemType 项类型
     * @return 审核项列表
     */
    @Query("""
            SELECT item
            FROM ReviewItem item
            JOIN ReviewTask task ON task.id = item.taskId
            WHERE task.targetType = :targetType
              AND task.targetId = :targetId
              AND item.itemType = :itemType
              AND item.current = true
            ORDER BY item.fieldKey, item.businessId
            """)
    List<ReviewItem> findCurrentItemsByType(
            @Param("targetType") ReviewTargetType targetType,
            @Param("targetId") Long targetId,
            @Param("itemType") ReviewItemType itemType
    );

    /**
     * 查询电流字段。
     *
     * @param targetType 目标类型
     * @param targetId 目标ID
     * @param itemType 项类型
     * @param fieldKey 字段键
     * @return 审核项（可能为空）
     */
    @Query("""
            SELECT item
            FROM ReviewItem item
            JOIN ReviewTask task ON task.id = item.taskId
            WHERE task.targetType = :targetType
              AND task.targetId = :targetId
              AND item.itemType = :itemType
              AND item.fieldKey = :fieldKey
              AND item.current = true
            """)
    Optional<ReviewItem> findCurrentField(
            @Param("targetType") ReviewTargetType targetType,
            @Param("targetId") Long targetId,
            @Param("itemType") ReviewItemType itemType,
            @Param("fieldKey") String fieldKey
    );

    /**
     * 查询电流业务项。
     *
     * @param targetType 目标类型
     * @param targetId 目标ID
     * @param itemType 项类型
     * @param businessId 业务ID
     * @return 审核项（可能为空）
     */
    @Query("""
            SELECT item
            FROM ReviewItem item
            JOIN ReviewTask task ON task.id = item.taskId
            WHERE task.targetType = :targetType
              AND task.targetId = :targetId
              AND item.itemType = :itemType
              AND item.businessId = :businessId
              AND item.current = true
            """)
    Optional<ReviewItem> findCurrentBusinessItem(
            @Param("targetType") ReviewTargetType targetType,
            @Param("targetId") Long targetId,
            @Param("itemType") ReviewItemType itemType,
            @Param("businessId") Long businessId
    );

    /**
     * 查询Previous项。
     *
     * @param targetType 目标类型
     * @param targetId 目标ID
     * @param itemType 项类型
     * @param fieldKey 字段键
     * @param businessId 业务ID
     * @param excludedId excludedID
     * @return 审核项列表
     */
    @Query("""
            SELECT item
            FROM ReviewItem item
            JOIN ReviewTask task ON task.id = item.taskId
            WHERE task.targetType = :targetType
              AND task.targetId = :targetId
              AND item.itemType = :itemType
              AND (
                (:fieldKey IS NOT NULL AND item.fieldKey = :fieldKey)
                OR (:businessId IS NOT NULL AND item.businessId = :businessId)
              )
              AND item.id <> :excludedId
            ORDER BY item.revisionNo DESC, item.id DESC
            """)
    List<ReviewItem> findPreviousItems(
            @Param("targetType") ReviewTargetType targetType,
            @Param("targetId") Long targetId,
            @Param("itemType") ReviewItemType itemType,
            @Param("fieldKey") String fieldKey,
            @Param("businessId") Long businessId,
            @Param("excludedId") Long excludedId
    );
}
