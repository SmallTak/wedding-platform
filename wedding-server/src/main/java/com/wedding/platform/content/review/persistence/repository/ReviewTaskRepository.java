package com.wedding.platform.content.review.persistence.repository;

import com.wedding.platform.content.review.persistence.entity.ReviewTargetType;
import com.wedding.platform.content.review.persistence.entity.ReviewTask;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

/** 审核任务数据访问接口，负责审核任务的持久化与查询。 */
public interface ReviewTaskRepository extends JpaRepository<ReviewTask, Long> {

    /**
     * 按目标类型和目标ID订单按修订编号Desc查询查询全部。
     *
     * @param targetType 目标类型
     * @param targetId 目标ID
     * @return 审核任务列表
     */
    List<ReviewTask> findAllByTargetTypeAndTargetIdOrderByRevisionNoDesc(
            ReviewTargetType targetType,
            Long targetId
    );

    /**
     * 按目标类型和目标ID订单按修订编号Desc查询查询Top。
     *
     * @param targetType 目标类型
     * @param targetId 目标ID
     * @return 审核任务（可能为空）
     */
    Optional<ReviewTask> findTopByTargetTypeAndTargetIdOrderByRevisionNoDesc(
            ReviewTargetType targetType,
            Long targetId
    );

    /**
     * 查询最大修订编号。
     *
     * @param targetType 目标类型
     * @param targetId 目标ID
     * @return 数值结果
     */
    @Query("""
            SELECT COALESCE(MAX(task.revisionNo), 0)
            FROM ReviewTask task
            WHERE task.targetType = :targetType
              AND task.targetId = :targetId
            """)
    int findMaxRevisionNo(
            @Param("targetType") ReviewTargetType targetType,
            @Param("targetId") Long targetId
    );
}
