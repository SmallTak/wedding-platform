package com.wedding.platform.system.account.persistence.repository;

import com.wedding.platform.system.account.persistence.entity.ProfessionalRole;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

/** 专业角色数据访问接口，负责专业角色的持久化与查询。 */
public interface ProfessionalRoleRepository extends JpaRepository<ProfessionalRole, Long> {

    /**
     * 按状态和已删除False订单按排序订单Asc查询查询全部。
     *
     * @param status 状态
     * @return 专业角色列表
     */
    List<ProfessionalRole> findAllByStatusAndDeletedFalseOrderBySortOrderAsc(String status);
}
