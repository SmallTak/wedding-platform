package com.wedding.platform.content.review.persistence.repository;

import com.wedding.platform.content.review.persistence.entity.ReviewActionLog;
import org.springframework.data.jpa.repository.JpaRepository;

/** 审核操作日志数据访问接口，负责审核操作日志的持久化与查询。 */
public interface ReviewActionLogRepository extends JpaRepository<ReviewActionLog, Long> {
}
