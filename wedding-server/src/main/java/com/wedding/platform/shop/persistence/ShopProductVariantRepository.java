package com.wedding.platform.shop.persistence;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

/** 商城商品规格数据访问接口，负责商城商品规格的持久化与查询。 */
public interface ShopProductVariantRepository extends JpaRepository<ShopProductVariant, Long> {

    /**
     * 加锁商城商品规格。
     *
     * @param id ID
     * @return 商城商品规格（可能为空）
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select v from ShopProductVariant v where v.id = :id")
    Optional<ShopProductVariant> lock(@Param("id") Long id);

    /**
     * 按商品ID和已删除False订单按排序订单AscIDAsc查询查询全部。
     *
     * @param productId 商品ID
     * @return 商城商品规格列表
     */
    List<ShopProductVariant> findAllByProductIdAndDeletedFalseOrderBySortOrderAscIdAsc(Long productId);

    /**
     * 按商品ID在范围内和已删除False订单按排序订单AscIDAsc查询查询全部。
     *
     * @param productIds 商品ID列表
     * @return 商城商品规格列表
     */
    List<ShopProductVariant> findAllByProductIdInAndDeletedFalseOrderBySortOrderAscIdAsc(Collection<Long> productIds);

    /**
     * 按商品ID删除商城商品规格。
     *
     * @param productId 商品ID
     */
    @Modifying
    @Query("delete from ShopProductVariant v where v.productId = :productId")
    void deleteByProductId(@Param("productId") Long productId);
}
