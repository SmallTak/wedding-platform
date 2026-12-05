package com.wedding.platform.content.collection.persistence.repository;

import com.wedding.platform.content.collection.persistence.entity.CollectionCreator;
import com.wedding.platform.content.collection.persistence.entity.CollectionCreatorId;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

/** 作品集创作者数据访问接口，负责作品集创作者的持久化与查询。 */
public interface CollectionCreatorRepository extends JpaRepository<CollectionCreator, CollectionCreatorId> {

    /**
     * 按作品集ID查询查询全部。
     *
     * @param collectionId 作品集ID
     * @return 作品集创作者列表
     */
    @Query("""
            SELECT creator
            FROM CollectionCreator creator
            WHERE creator.id.collectionId = :collectionId
            ORDER BY creator.joinedAt ASC
            """)
    List<CollectionCreator> findAllByCollectionId(@Param("collectionId") Long collectionId);

    /**
     * 按作品集ID和创作者用户ID判断是否存在作品集创作者。
     *
     * @param collectionId 作品集ID
     * @param creatorUserId 创作者用户ID
     * @return 是否成功
     */
    @Query("""
            SELECT CASE WHEN COUNT(creator) > 0 THEN true ELSE false END
            FROM CollectionCreator creator
            WHERE creator.id.collectionId = :collectionId
              AND creator.id.creatorUserId = :creatorUserId
            """)
    boolean existsByCollectionIdAndCreatorUserId(
            @Param("collectionId") Long collectionId,
            @Param("creatorUserId") Long creatorUserId
    );
}
