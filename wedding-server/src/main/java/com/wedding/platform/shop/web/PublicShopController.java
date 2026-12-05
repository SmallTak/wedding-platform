package com.wedding.platform.shop.web;

import com.wedding.platform.shop.application.ShopService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** 公开商城接口控制器，提供公开商城相关的 HTTP 接口。 */
@RestController
@RequestMapping("/api/public/shop")
public class PublicShopController {
    private final ShopService shop;

    /**
     * 构造公开商城控制器。
     *
     * @param shop 商城
     */
    public PublicShopController(ShopService shop) {
        this.shop = shop;
    }

    /**
     * 查询分类。
     *
     * @return 分类响应列表
     */
    @GetMapping("/categories")
    public List<ShopDtos.CategoryResponse> categories() {
        return shop.listPublicCategories();
    }

    /**
     * 查询商品。
     *
     * @param categoryId 分类ID
     * @return 商品响应列表
     */
    @GetMapping("/products")
    public List<ShopDtos.ProductResponse> products(@RequestParam(required = false) Long categoryId) {
        return shop.listPublic(categoryId);
    }

    /**
     * 查询商品。
     *
     * @param id ID
     * @return 商品响应
     */
    @GetMapping("/products/{id}")
    public ShopDtos.ProductResponse product(@PathVariable long id) {
        return shop.publicProduct(id);
    }
}
