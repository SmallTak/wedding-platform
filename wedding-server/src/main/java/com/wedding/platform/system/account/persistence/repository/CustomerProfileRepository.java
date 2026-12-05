package com.wedding.platform.system.account.persistence.repository;

import com.wedding.platform.system.account.persistence.entity.CustomerProfile;
import org.springframework.data.jpa.repository.JpaRepository;

/** 客户资料数据访问接口，负责客户资料的持久化与查询。 */
public interface CustomerProfileRepository extends JpaRepository<CustomerProfile, Long> {
}
