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

@RestController
@PreAuthorize("hasRole('ADMIN') and hasAuthority('/shop/products')")
public class AdminShopController {
    private static final long MAX_IMAGE_BYTES = 5L * 1024 * 1024;
    private static final Map<String, String> EXTENSIONS = Map.of("image/jpeg", ".jpg", "image/png", ".png");

    private final ShopService shop;
    private final MediaStorage media;

    public AdminShopController(ShopService shop, MediaStorage media) {
        this.shop = shop;
        this.media = media;
    }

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

    @GetMapping("/api/admin/shop/categories")
    public List<ShopDtos.CategoryResponse> categories() {
        return shop.listAdminCategories();
    }

    @PostMapping("/api/admin/shop/categories")
    @ResponseStatus(HttpStatus.CREATED)
    public ShopDtos.CategoryResponse createCategory(
            @AuthenticationPrincipal Jwt jwt,
            @Valid @RequestBody ShopDtos.CategoryRequest request,
            HttpServletRequest servletRequest
    ) {
        return shop.createCategory(userId(jwt), request, clientIp(servletRequest));
    }

    @PutMapping("/api/admin/shop/categories/{id}")
    public ShopDtos.CategoryResponse updateCategory(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable long id,
            @Valid @RequestBody ShopDtos.CategoryRequest request,
            HttpServletRequest servletRequest
    ) {
        return shop.updateCategory(userId(jwt), id, request, clientIp(servletRequest));
    }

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

    @PutMapping("/api/admin/shop/products/{id}/status")
    public ShopDtos.ProductResponse updateProductStatus(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable long id,
            @Valid @RequestBody ShopDtos.ProductStatusRequest request,
            HttpServletRequest servletRequest
    ) {
        return shop.updateStatus(userId(jwt), id, request, clientIp(servletRequest));
    }

    @PostMapping("/api/admin/shop/products")
    @ResponseStatus(HttpStatus.CREATED)
    public ShopDtos.ProductResponse create(
            @AuthenticationPrincipal Jwt jwt,
            @Valid @RequestBody ShopDtos.ProductRequest request,
            HttpServletRequest servletRequest
    ) {
        return shop.create(userId(jwt), request, clientIp(servletRequest));
    }

    @PutMapping("/api/admin/shop/products/{id}")
    public ShopDtos.ProductResponse update(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable long id,
            @Valid @RequestBody ShopDtos.ProductRequest request,
            HttpServletRequest servletRequest
    ) {
        return shop.update(userId(jwt), id, request, clientIp(servletRequest));
    }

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

    @GetMapping("/api/admin/shop/balances")
    public List<ShopDtos.BalanceResponse> balances() {
        return shop.balances();
    }

    @GetMapping("/api/admin/shop/ledger")
    public Object ledger(
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) Integer page,
            @RequestParam(required = false) Integer size
    ) {
        if (page == null) return shop.adminLedger();
        return shop.adminLedgerPaged(keyword, page, size == null ? 20 : size);
    }

    @GetMapping("/api/admin/customers/{id}/points")
    public ShopDtos.BalanceResponse points(@PathVariable long id) {
        return shop.balance(id);
    }

    @PostMapping("/api/admin/customers/{id}/points")
    public ShopDtos.BalanceResponse adjust(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable long id,
            @Valid @RequestBody ShopDtos.AdjustRequest request,
            HttpServletRequest servletRequest
    ) {
        return shop.adjust(userId(jwt), id, request.delta(), request.reason(), request.voucherPath(), clientIp(servletRequest));
    }

    @GetMapping("/api/admin/shop/redemptions")
    public Object redemptions(
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) Integer page,
            @RequestParam(required = false) Integer size
    ) {
        if (page == null) return shop.listAll();
        return shop.listRedemptionsPaged(keyword, page, size == null ? 20 : size);
    }

    @PostMapping("/api/admin/shop/redemptions/{id}/redeem")
    public ShopDtos.RedemptionResponse verify(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable long id,
            HttpServletRequest servletRequest
    ) {
        return shop.verify(userId(jwt), id, clientIp(servletRequest));
    }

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
