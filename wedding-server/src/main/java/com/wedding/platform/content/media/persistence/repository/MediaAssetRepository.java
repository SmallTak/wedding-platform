package com.wedding.platform.content.media.persistence.repository;

import com.wedding.platform.content.media.persistence.entity.MediaAsset;
import org.springframework.data.jpa.repository.JpaRepository;

/** 媒体资源数据访问接口，负责媒体资源的持久化与查询。 */
public interface MediaAssetRepository extends JpaRepository<MediaAsset, Long> {
}
