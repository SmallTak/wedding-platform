package com.wedding.platform.shop.persistence;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

/** 商城分类数据访问接口，负责商城分类的持久化与查询。 */
public interface ShopCategoryRepository extends JpaRepository<ShopCategory, Long> {

    /**
     * 加锁商城分类。
     *
     * @param id ID
     * @return 商城分类（可能为空）
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select c from ShopCategory c where c.id = :id")
    Optional<ShopCategory> lock(@Param("id") Long id);

    /**
     * 按已删除False订单按排序订单AscIDAsc查询查询全部。
     *
     * @return 商城分类列表
     */
    List<ShopCategory> findAllByDeletedFalseOrderBySortOrderAscIdAsc();

    /**
     * 按状态和已删除False订单按排序订单AscIDAsc查询查询全部。
     *
     * @param status 状态
     * @return 商城分类列表
     */
    List<ShopCategory> findAllByStatusAndDeletedFalseOrderBySortOrderAscIdAsc(String status);

    /**
     * 按已删除False订单按排序订单AscIDAsc查询查询First。
     *
     * @return 商城分类（可能为空）
     */
    Optional<ShopCategory> findFirstByDeletedFalseOrderBySortOrderAscIdAsc();
}
