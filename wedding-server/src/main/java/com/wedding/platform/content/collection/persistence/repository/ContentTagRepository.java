package com.wedding.platform.content.collection.persistence.repository;

import com.wedding.platform.content.collection.persistence.entity.ContentTag;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

/** 内容标签数据访问接口，负责内容标签的持久化与查询。 */
public interface ContentTagRepository extends JpaRepository<ContentTag, Long> {

    /**
     * 按ID和未删除查询内容标签。
     *
     * @param id ID
     * @return 内容标签（可能为空）
     */
    Optional<ContentTag> findByIdAndDeletedFalse(Long id);

    /**
     * 按已删除False订单按排序订单Asc已创建时间Asc查询查询全部。
     *
     * @return 内容标签列表
     */
    List<ContentTag> findAllByDeletedFalseOrderBySortOrderAscCreatedAtAsc();

    /**
     * 按状态和已删除False订单按排序订单Asc已创建时间Asc查询查询全部。
     *
     * @param status 状态
     * @return 内容标签列表
     */
    List<ContentTag> findAllByStatusAndDeletedFalseOrderBySortOrderAscCreatedAtAsc(String status);

    /**
     * 按名称（忽略大小写）和未删除判断是否存在内容标签。
     *
     * @param name 名称
     * @return 是否成功
     */
    boolean existsByNameIgnoreCaseAndDeletedFalse(String name);

    /**
     * 按名称（忽略大小写）和未删除和ID不等于判断是否存在内容标签。
     *
     * @param name 名称
     * @param id ID
     * @return 是否成功
     */
    boolean existsByNameIgnoreCaseAndDeletedFalseAndIdNot(String name, Long id);

    /**
     * 按名称（忽略大小写）判断是否存在内容标签。
     *
     * @param name 名称
     * @return 是否成功
     */
    boolean existsByNameIgnoreCase(String name);

    /**
     * 按名称（忽略大小写）和ID不等于判断是否存在内容标签。
     *
     * @param name 名称
     * @param id ID
     * @return 是否成功
     */
    boolean existsByNameIgnoreCaseAndIdNot(String name, Long id);
}
