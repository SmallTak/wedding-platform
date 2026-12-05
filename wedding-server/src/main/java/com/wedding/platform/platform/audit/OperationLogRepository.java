package com.wedding.platform.platform.audit;

import org.springframework.data.jpa.repository.JpaRepository;

/** 操作日志数据访问接口，负责操作日志的持久化与查询。 */
public interface OperationLogRepository extends JpaRepository<OperationLog, Long> {
}
