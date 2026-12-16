package com.wedding.platform.content.collection.persistence.repository;

import com.wedding.platform.content.collection.persistence.entity.ContentCategory;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import jakarta.persistence.LockModeType;

import java.util.List;
import java.util.Optional;

/** 内容分类数据访问接口，负责内容分类的持久化与查询。 */
public interface ContentCategoryRepository extends JpaRepository<ContentCategory, Long> {

    /**
     * 按ID和未删除查询内容分类。
     *
     * @param id ID
     * @return 内容分类（可能为空）
     */
    Optional<ContentCategory> findByIdAndDeletedFalse(Long id);

    /**
     * 按ID加锁查询内容分类。
     *
     * @param id ID
     * @return 内容分类（可能为空）
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select c from ContentCategory c where c.id = :id and c.deleted = false")
    Optional<ContentCategory> lockById(@Param("id") Long id);

    /**
     * 按父ID和未删除判断是否存在内容分类。
     *
     * @param parentId 父ID
     * @return 是否成功
     */
    boolean existsByParentIdAndDeletedFalse(Long parentId);

    /**
     * 按已删除False订单按排序订单Asc已创建时间Asc查询查询全部。
     *
     * @return 内容分类列表
     */
    List<ContentCategory> findAllByDeletedFalseOrderBySortOrderAscCreatedAtAsc();

    /**
     * 按状态和已删除False订单按排序订单Asc已创建时间Asc查询查询全部。
     *
     * @param status 状态
     * @return 内容分类列表
     */
    List<ContentCategory> findAllByStatusAndDeletedFalseOrderBySortOrderAscCreatedAtAsc(String status);

    /**
     * 查询有效Hierarchy。
     *
     * @return 内容分类列表
     */
    default List<ContentCategory> findActiveHierarchy() {
        var active = findAllByStatusAndDeletedFalseOrderBySortOrderAscCreatedAtAsc("ACTIVE");
        var ids = active.stream().map(ContentCategory::getId).collect(java.util.stream.Collectors.toSet());
        return active.stream().filter(c -> c.getParentId() == null || ids.contains(c.getParentId())).toList();
    }

    /**
     * 查询首页展示的分类层级：ACTIVE 且 show_on_home。
     *
     * @return 内容分类列表
     */
    default List<ContentCategory> findHomeHierarchy() {
        return findActiveHierarchy().stream()
                .filter(c -> !Boolean.FALSE.equals(c.getShowOnHome()))
                .toList();
    }

    /**
     * 按名称（忽略大小写）和未删除判断是否存在内容分类。
     *
     * @param name 名称
     * @return 是否成功
     */
    boolean existsByNameIgnoreCaseAndDeletedFalse(String name);

    /**
     * 按名称（忽略大小写）和未删除和ID不等于判断是否存在内容分类。
     *
     * @param name 名称
     * @param id ID
     * @return 是否成功
     */
    boolean existsByNameIgnoreCaseAndDeletedFalseAndIdNot(String name, Long id);

    /**
     * 按名称（忽略大小写）判断是否存在内容分类。
     *
     * @param name 名称
     * @return 是否成功
     */
    boolean existsByNameIgnoreCase(String name);

    /**
     * 按名称（忽略大小写）和ID不等于判断是否存在内容分类。
     *
     * @param name 名称
     * @param id ID
     * @return 是否成功
     */
    boolean existsByNameIgnoreCaseAndIdNot(String name, Long id);
}
