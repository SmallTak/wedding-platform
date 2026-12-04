package com.wedding.platform.shop.web;

import com.wedding.platform.shop.application.ShopService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/public/shop")
public class PublicShopController {
    private final ShopService shop;

    public PublicShopController(ShopService shop) {
        this.shop = shop;
    }

    @GetMapping("/categories")
    public List<ShopDtos.CategoryResponse> categories() {
        return shop.listPublicCategories();
    }

    @GetMapping("/products")
    public List<ShopDtos.ProductResponse> products(@RequestParam(required = false) Long categoryId) {
        return shop.listPublic(categoryId);
    }

    @GetMapping("/products/{id}")
    public ShopDtos.ProductResponse product(@PathVariable long id) {
        return shop.publicProduct(id);
    }
}
