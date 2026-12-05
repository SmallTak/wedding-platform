package com.wedding.platform.operations.site.persistence.repository;

import com.wedding.platform.operations.site.persistence.entity.HomepageCarouselItem;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

/** 首页轮播图项数据访问接口，负责首页轮播图项的持久化与查询。 */
public interface HomepageCarouselItemRepository extends JpaRepository<HomepageCarouselItem, Long> {

    /**
     * 按状态和已删除False订单按排序订单AscIDAsc查询查询全部。
     *
     * @param status 状态
     * @return 首页轮播图项列表
     */
    List<HomepageCarouselItem> findAllByStatusAndDeletedFalseOrderBySortOrderAscIdAsc(String status);
}
