package com.wedding.platform.shop.persistence;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;

/** 商城商品图片数据访问接口，负责商城商品图片的持久化与查询。 */
public interface ShopProductImageRepository extends JpaRepository<ShopProductImage, Long> {

    /**
     * 按商品ID订单按排序订单AscIDAsc查询查询全部。
     *
     * @param productId 商品ID
     * @return 商城商品图片列表
     */
    List<ShopProductImage> findAllByProductIdOrderBySortOrderAscIdAsc(Long productId);

    /**
     * 按商品IDIn订单按排序订单AscIDAsc查询查询全部。
     *
     * @param productIds 商品ID列表
     * @return 商城商品图片列表
     */
    List<ShopProductImage> findAllByProductIdInOrderBySortOrderAscIdAsc(Collection<Long> productIds);

    /**
     * 按商品ID删除商城商品图片。
     *
     * @param productId 商品ID
     */
    @Modifying
    @Query("delete from ShopProductImage image where image.productId = :productId")
    void deleteByProductId(@Param("productId") Long productId);
}
