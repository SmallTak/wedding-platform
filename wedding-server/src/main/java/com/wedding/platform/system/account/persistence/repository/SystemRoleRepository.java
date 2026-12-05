package com.wedding.platform.system.account.persistence.repository;

import com.wedding.platform.system.account.persistence.entity.SystemRole;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

/** 系统角色数据访问接口，负责系统角色的持久化与查询。 */
public interface SystemRoleRepository extends JpaRepository<SystemRole, Long> {

    /**
     * 按编码和状态查询系统角色。
     *
     * @param code 编码
     * @param status 状态
     * @return 系统角色（可能为空）
     */
    Optional<SystemRole> findByCodeAndStatus(String code, String status);
}
