package com.wedding.platform.content.collection.persistence.repository;

import com.wedding.platform.content.collection.persistence.entity.CollectionTag;
import com.wedding.platform.content.collection.persistence.entity.CollectionTagId;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

/** 作品集标签数据访问接口，负责作品集标签的持久化与查询。 */
public interface CollectionTagRepository extends JpaRepository<CollectionTag, CollectionTagId> {

    /**
     * 按作品集ID查询查询全部。
     *
     * @param collectionId 作品集ID
     * @return 作品集标签列表
     */
    @Query("""
            SELECT relation
            FROM CollectionTag relation
            WHERE relation.id.collectionId = :collectionId
            ORDER BY relation.createdAt ASC
            """)
    List<CollectionTag> findAllByCollectionId(@Param("collectionId") Long collectionId);

    /**
     * 统计有效作品集参考。
     *
     * @param tagId 标签ID
     * @return 数量
     */
    @Query("""
            SELECT COUNT(relation)
            FROM CollectionTag relation, WorkCollection work
            WHERE relation.id.tagId = :tagId
              AND work.id = relation.id.collectionId
              AND work.deleted = false
            """)
    long countActiveCollectionReferences(@Param("tagId") Long tagId);
}
