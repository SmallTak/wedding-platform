package com.wedding.platform.operations.site.persistence.repository;

import com.wedding.platform.operations.site.persistence.entity.HomepageServiceCatalog;
import org.springframework.data.jpa.repository.JpaRepository;

/** 首页服务目录数据访问接口，负责首页服务目录的持久化与查询。 */
public interface HomepageServiceCatalogRepository extends JpaRepository<HomepageServiceCatalog, Long> {
}
