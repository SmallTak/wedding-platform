package com.wedding.platform.shop.persistence;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

/** 商城商品数据访问接口，负责商城商品的持久化与查询。 */
public interface ShopProductRepository extends JpaRepository<ShopProduct, Long> {

    /**
     * 加锁商城商品。
     *
     * @param id ID
     * @return 商城商品（可能为空）
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select p from ShopProduct p where p.id = :id")
    Optional<ShopProduct> lock(@Param("id") Long id);

    /**
     * 按已删除False订单按排序订单AscIDAsc查询查询全部。
     *
     * @return 商城商品列表
     */
    List<ShopProduct> findAllByDeletedFalseOrderBySortOrderAscIdAsc();

    /**
     * 按状态和已删除False订单按排序订单AscIDAsc查询查询全部。
     *
     * @param status 状态
     * @return 商城商品列表
     */
    List<ShopProduct> findAllByStatusAndDeletedFalseOrderBySortOrderAscIdAsc(String status);

    /**
     * 按状态和分类ID和已删除False订单按排序订单AscIDAsc查询查询全部。
     *
     * @param status 状态
     * @param categoryId 分类ID
     * @return 商城商品列表
     */
    List<ShopProduct> findAllByStatusAndCategoryIdAndDeletedFalseOrderBySortOrderAscIdAsc(String status, Long categoryId);

    /**
     * 按分类ID和未删除查询查询全部。
     *
     * @param categoryId 分类ID
     * @return 商城商品列表
     */
    List<ShopProduct> findAllByCategoryIdAndDeletedFalse(Long categoryId);

    /**
     * 按分类ID和未删除统计数量商城商品。
     *
     * @param categoryId 分类ID
     * @return 数量
     */
    long countByCategoryIdAndDeletedFalse(Long categoryId);
}
