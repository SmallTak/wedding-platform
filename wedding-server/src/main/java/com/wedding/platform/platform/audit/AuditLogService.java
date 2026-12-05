package com.wedding.platform.platform.audit;

import org.springframework.stereotype.Service;

/** 审计日志业务服务，处理审计日志相关业务逻辑。 */
@Service
public class AuditLogService {

    private final OperationLogRepository repository;

    /**
     * 构造审计日志服务。
     *
     * @param repository 操作日志仓储
     */
    public AuditLogService(OperationLogRepository repository) {
        this.repository = repository;
    }

    public void record(
            Long operatorId,
            String operatorType,
            String module,
            String action,
            String businessType,
            Long businessId,
            String reason,
            String ipAddress
    ) {
        OperationLog log = new OperationLog();
        log.setOperatorId(operatorId);
        log.setOperatorType(operatorType);
        log.setModule(module);
        log.setAction(action);
        log.setBusinessType(businessType);
        log.setBusinessId(businessId);
        log.setReason(reason);
        log.setIpAddress(ipAddress);
        repository.save(log);
    }
}
