package com.wedding.platform.system.account.persistence.repository;

import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;

import java.util.List;

/** 权限数据访问接口，负责权限的持久化与查询。 */
public interface PermissionRepository extends Repository<com.wedding.platform.system.account.persistence.entity.SystemRole, Long> {

    /**
     * 按用户ID查询查询资源。
     *
     * @param userId 用户ID
     * @return 字符串列表
     */
    @Query(value = """
            SELECT DISTINCT permission.resource
            FROM system_permission permission
            JOIN system_role_permission relation ON relation.permission_id = permission.id
            JOIN system_user_role user_role ON user_role.role_id = relation.role_id
            WHERE user_role.user_id = :userId
              AND permission.status = 'ACTIVE'
            ORDER BY permission.resource
            """, nativeQuery = true)
    List<String> findResourcesByUserId(@Param("userId") Long userId);
}
