package com.wedding.platform.system.account.persistence.repository;

import com.wedding.platform.system.account.persistence.entity.CreatorProfile;
import org.springframework.data.jpa.repository.JpaRepository;

/** 创作者资料数据访问接口，负责创作者资料的持久化与查询。 */
public interface CreatorProfileRepository extends JpaRepository<CreatorProfile, Long> {
}
