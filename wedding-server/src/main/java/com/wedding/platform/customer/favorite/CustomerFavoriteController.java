package com.wedding.platform.customer.favorite;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;
import java.util.List;

/** 客户收藏接口控制器，提供客户收藏相关的 HTTP 接口。 */
@RestController @RequestMapping("/api/customer/favorites") @PreAuthorize("hasRole('CUSTOMER')")
public class CustomerFavoriteController {
    private final CustomerFavoriteService service;
    /**
     * 构造客户收藏控制器。
     *
     * @param service 客户收藏服务
     */
    public CustomerFavoriteController(CustomerFavoriteService service) { this.service = service; }
    /**
     * 分页查询客户收藏列表。
     *
     * @param jwt 登录用户 JWT
     * @param page 页码（从 0 开始）
     * @param size 每页条数
     * @param categoryId 分类ID
     * @return 收藏分页结果
     */
    @GetMapping public CustomerFavoriteService.FavoritePage list(@AuthenticationPrincipal Jwt jwt,
            @RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "20") int size,
            @RequestParam(required = false) Long categoryId) {
        return service.list(id(jwt), page, size, categoryId);
    }
    /**
     * 查询ID列表。
     *
     * @param jwt 登录用户 JWT
     * @return 长整型数值列表
     */
    @GetMapping("/ids") public List<Long> ids(@AuthenticationPrincipal Jwt jwt) { return service.ids(id(jwt)); }
    /**
     * 新增客户收藏。
     *
     * @param jwt 登录用户 JWT
     * @param collectionId 作品集ID
     * @return 状态
     */
    @PutMapping("/{collectionId}") public CustomerFavoriteService.State add(@AuthenticationPrincipal Jwt jwt, @PathVariable Long collectionId) {
        return service.set(id(jwt), collectionId, true);
    }
    /**
     * 删除客户收藏。
     *
     * @param jwt 登录用户 JWT
     * @param collectionId 作品集ID
     * @return 状态
     */
    @DeleteMapping("/{collectionId}") public CustomerFavoriteService.State remove(@AuthenticationPrincipal Jwt jwt, @PathVariable Long collectionId) {
        return service.set(id(jwt), collectionId, false);
    }
    private Long id(Jwt jwt) { return Long.valueOf(jwt.getClaimAsString("uid")); }
}
