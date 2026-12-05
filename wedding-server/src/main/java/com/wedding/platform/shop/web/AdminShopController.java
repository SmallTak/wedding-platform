package com.wedding.platform.shop.web;

import com.wedding.platform.platform.file.MediaStorage;
import com.wedding.platform.platform.web.ApiException;
import com.wedding.platform.shop.application.ShopService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** 管理端商城接口控制器，提供管理端商城相关的 HTTP 接口。 */
@RestController
@PreAuthorize("hasRole('ADMIN') and hasAuthority('/shop/products')")
public class AdminShopController {
    private static final long MAX_IMAGE_BYTES = 5L * 1024 * 1024;
    private static final Map<String, String> EXTENSIONS = Map.of("image/jpeg", ".jpg", "image/png", ".png");

    private final ShopService shop;
    private final MediaStorage media;

    /**
     * 构造管理端商城控制器。
     *
     * @param shop 商城
     * @param media 媒体
     */
    public AdminShopController(ShopService shop, MediaStorage media) {
        this.shop = shop;
        this.media = media;
    }

    /**
     * 查询商品。
     *
     * @param keyword 搜索关键词
     * @param categoryId 分类ID
     * @param status 状态
     * @param page 页码（从 0 开始）
     * @param size 每页条数
     * @return 对象
     */
    @GetMapping("/api/admin/shop/products")
    public Object products(
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) Long categoryId,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) Integer page,
            @RequestParam(required = false) Integer size
    ) {
        if (page == null) return shop.listAdmin();
        return shop.listAdminPaged(keyword, categoryId, status, page, size == null ? 20 : size);
    }

    /**
     * 查询分类。
     *
     * @return 分类响应列表
     */
    @GetMapping("/api/admin/shop/categories")
    public List<ShopDtos.CategoryResponse> categories() {
        return shop.listAdminCategories();
    }

    /**
     * 创建分类。
     *
     * @param jwt 登录用户 JWT
     * @param request 分类请求参数
     * @param servletRequest servlet请求
     * @return 分类响应
     */
    @PostMapping("/api/admin/shop/categories")
    @ResponseStatus(HttpStatus.CREATED)
    public ShopDtos.CategoryResponse createCategory(
            @AuthenticationPrincipal Jwt jwt,
            @Valid @RequestBody ShopDtos.CategoryRequest request,
            HttpServletRequest servletRequest
    ) {
        return shop.createCategory(userId(jwt), request, clientIp(servletRequest));
    }

    /**
     * 更新分类。
     *
     * @param jwt 登录用户 JWT
     * @param id ID
     * @param request 分类请求参数
     * @param servletRequest servlet请求
     * @return 分类响应
     */
    @PutMapping("/api/admin/shop/categories/{id}")
    public ShopDtos.CategoryResponse updateCategory(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable long id,
            @Valid @RequestBody ShopDtos.CategoryRequest request,
            HttpServletRequest servletRequest
    ) {
        return shop.updateCategory(userId(jwt), id, request, clientIp(servletRequest));
    }

    /**
     * 删除分类。
     *
     * @param jwt 登录用户 JWT
     * @param id ID
     * @param version 版本号
     * @param servletRequest servlet请求
     */
    @DeleteMapping("/api/admin/shop/categories/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteCategory(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable long id,
            @RequestParam long version,
            HttpServletRequest servletRequest
    ) {
        shop.deleteCategory(userId(jwt), id, version, clientIp(servletRequest));
    }

    /**
     * 更新商品状态。
     *
     * @param jwt 登录用户 JWT
     * @param id ID
     * @param request 商品状态请求参数
     * @param servletRequest servlet请求
     * @return 商品响应
     */
    @PutMapping("/api/admin/shop/products/{id}/status")
    public ShopDtos.ProductResponse updateProductStatus(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable long id,
            @Valid @RequestBody ShopDtos.ProductStatusRequest request,
            HttpServletRequest servletRequest
    ) {
        return shop.updateStatus(userId(jwt), id, request, clientIp(servletRequest));
    }

    /**
     * 创建管理端商城。
     *
     * @param jwt 登录用户 JWT
     * @param request 商品请求参数
     * @param servletRequest servlet请求
     * @return 商品响应
     */
    @PostMapping("/api/admin/shop/products")
    @ResponseStatus(HttpStatus.CREATED)
    public ShopDtos.ProductResponse create(
            @AuthenticationPrincipal Jwt jwt,
            @Valid @RequestBody ShopDtos.ProductRequest request,
            HttpServletRequest servletRequest
    ) {
        return shop.create(userId(jwt), request, clientIp(servletRequest));
    }

    /**
     * 更新管理端商城。
     *
     * @param jwt 登录用户 JWT
     * @param id ID
     * @param request 商品请求参数
     * @param servletRequest servlet请求
     * @return 商品响应
     */
    @PutMapping("/api/admin/shop/products/{id}")
    public ShopDtos.ProductResponse update(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable long id,
            @Valid @RequestBody ShopDtos.ProductRequest request,
            HttpServletRequest servletRequest
    ) {
        return shop.update(userId(jwt), id, request, clientIp(servletRequest));
    }

    /**
     * 删除管理端商城。
     *
     * @param jwt 登录用户 JWT
     * @param id ID
     * @param version 版本号
     * @param servletRequest servlet请求
     */
    @DeleteMapping("/api/admin/shop/products/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable long id,
            @RequestParam long version,
            HttpServletRequest servletRequest
    ) {
        shop.delete(userId(jwt), id, version, clientIp(servletRequest));
    }

    /**
     * 查询图片。
     *
     * @param file 文件
     * @return 图片响应
     */
    @PostMapping(path = "/api/admin/shop/products/image", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ShopDtos.ImageResponse image(@RequestParam("file") MultipartFile file) {
        String extension = EXTENSIONS.get(file.getContentType());
        if (file.isEmpty() || extension == null) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "PRODUCT_IMAGE_INVALID", "商品图片只接受 JPG 或 PNG");
        }
        if (file.getSize() > MAX_IMAGE_BYTES) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "PRODUCT_IMAGE_TOO_LARGE", "商品图片不能超过 5 MB");
        }
        String fileName = UUID.randomUUID() + extension;
        String stored = shop.imagePath(fileName);
        Path temporary = null;
        try {
            temporary = Files.createTempFile("wedding-product-", extension);
            try (var input = file.getInputStream()) {
                Files.copy(input, temporary, StandardCopyOption.REPLACE_EXISTING);
            }
            media.put(stored, temporary, file.getContentType());
            return new ShopDtos.ImageResponse("/api/public/media/" + stored);
        } catch (IOException | RuntimeException exception) {
            try {
                media.delete(stored);
            } catch (IOException | RuntimeException ignored) {
            }
            throw new ApiException(HttpStatus.INTERNAL_SERVER_ERROR, "PRODUCT_IMAGE_STORE_FAILED", "商品图片保存失败");
        } finally {
            if (temporary != null) {
                try {
                    Files.deleteIfExists(temporary);
                } catch (IOException ignored) {
                }
            }
        }
    }

    /**
     * 管理端商城相关操作。
     *
     * @return 余额响应列表
     */
    @GetMapping("/api/admin/shop/balances")
    public List<ShopDtos.BalanceResponse> balances() {
        return shop.balances();
    }

    /**
     * 查询流水。
     *
     * @param keyword 搜索关键词
     * @param page 页码（从 0 开始）
     * @param size 每页条数
     * @return 对象
     */
    @GetMapping("/api/admin/shop/ledger")
    public Object ledger(
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) Integer page,
            @RequestParam(required = false) Integer size
    ) {
        if (page == null) return shop.adminLedger();
        return shop.adminLedgerPaged(keyword, page, size == null ? 20 : size);
    }

    /**
     * 查询积分。
     *
     * @param id ID
     * @return 余额响应
     */
    @GetMapping("/api/admin/customers/{id}/points")
    public ShopDtos.BalanceResponse points(@PathVariable long id) {
        return shop.balance(id);
    }

    /**
     * 调整管理端商城。
     *
     * @param jwt 登录用户 JWT
     * @param id ID
     * @param request 调整请求参数
     * @param servletRequest servlet请求
     * @return 余额响应
     */
    @PostMapping("/api/admin/customers/{id}/points")
    public ShopDtos.BalanceResponse adjust(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable long id,
            @Valid @RequestBody ShopDtos.AdjustRequest request,
            HttpServletRequest servletRequest
    ) {
        return shop.adjust(userId(jwt), id, request.delta(), request.reason(), request.voucherPath(), clientIp(servletRequest));
    }

    /**
     * 管理端商城相关操作。
     *
     * @param keyword 搜索关键词
     * @param page 页码（从 0 开始）
     * @param size 每页条数
     * @return 对象
     */
    @GetMapping("/api/admin/shop/redemptions")
    public Object redemptions(
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) Integer page,
            @RequestParam(required = false) Integer size
    ) {
        if (page == null) return shop.listAll();
        return shop.listRedemptionsPaged(keyword, page, size == null ? 20 : size);
    }

    /**
     * 验证管理端商城。
     *
     * @param jwt 登录用户 JWT
     * @param id ID
     * @param servletRequest servlet请求
     * @return 兑换响应
     */
    @PostMapping("/api/admin/shop/redemptions/{id}/redeem")
    public ShopDtos.RedemptionResponse verify(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable long id,
            HttpServletRequest servletRequest
    ) {
        return shop.verify(userId(jwt), id, clientIp(servletRequest));
    }

    /**
     * 取消管理端商城。
     *
     * @param jwt 登录用户 JWT
     * @param id ID
     * @param servletRequest servlet请求
     * @return 兑换响应
     */
    @PostMapping("/api/admin/shop/redemptions/{id}/cancel")
    public ShopDtos.RedemptionResponse cancel(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable long id,
            HttpServletRequest servletRequest
    ) {
        return shop.cancel(userId(jwt), id, false, clientIp(servletRequest));
    }

    private long userId(Jwt jwt) {
        return Long.parseLong(jwt.getClaimAsString("uid"));
    }

    private String clientIp(HttpServletRequest request) {
        String forwarded = request.getHeader("X-Forwarded-For");
        return forwarded == null || forwarded.isBlank() ? request.getRemoteAddr() : forwarded.split(",")[0].trim();
    }
}
