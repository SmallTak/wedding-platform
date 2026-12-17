package com.wedding.platform.operations.site.persistence.repository;

import com.wedding.platform.operations.site.persistence.entity.HomepageCarouselItem;
import com.wedding.platform.operations.site.persistence.entity.HomepageCarouselItem.Channel;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

/** 首页轮播图项数据访问接口，负责首页轮播图项的持久化与查询。 */
public interface HomepageCarouselItemRepository extends JpaRepository<HomepageCarouselItem, Long> {

    List<HomepageCarouselItem> findAllByChannel(Channel channel);

    List<HomepageCarouselItem> findAllByChannelAndStatusAndDeletedFalseOrderBySortOrderAscIdAsc(
            Channel channel, String status);
}
