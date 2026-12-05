package com.wedding.platform.operations.site.persistence.repository;

import com.wedding.platform.operations.site.persistence.entity.HomepageFeature;
import com.wedding.platform.operations.site.persistence.entity.HomepageFeatureTargetType;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

/** 首页特性数据访问接口，负责首页特性的持久化与查询。 */
public interface HomepageFeatureRepository extends JpaRepository<HomepageFeature, Long> {

    /**
     * 按已删除False订单按目标类型AscPinnedDesc排序订单AscIDAsc查询查询全部。
     *
     * @return 首页特性列表
     */
    List<HomepageFeature> findAllByDeletedFalseOrderByTargetTypeAscPinnedDescSortOrderAscIdAsc();

    /**
     * 按目标类型和状态和已删除False订单按PinnedDesc排序订单AscIDAsc查询查询全部。
     *
     * @param targetType 目标类型
     * @param status 状态
     * @return 首页特性列表
     */
    List<HomepageFeature> findAllByTargetTypeAndStatusAndDeletedFalseOrderByPinnedDescSortOrderAscIdAsc(
            HomepageFeatureTargetType targetType,
            String status
    );
}
