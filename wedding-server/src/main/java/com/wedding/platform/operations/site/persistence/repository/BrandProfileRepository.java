package com.wedding.platform.operations.site.persistence.repository;

import com.wedding.platform.operations.site.persistence.entity.BrandProfile;
import org.springframework.data.jpa.repository.JpaRepository;

/** 品牌资料数据访问接口，负责品牌资料的持久化与查询。 */
public interface BrandProfileRepository extends JpaRepository<BrandProfile, Long> {
}
