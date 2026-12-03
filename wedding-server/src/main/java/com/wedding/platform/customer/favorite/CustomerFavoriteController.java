package com.wedding.platform.customer.favorite;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;
import java.util.List;

@RestController @RequestMapping("/api/customer/favorites") @PreAuthorize("hasRole('CUSTOMER')")
public class CustomerFavoriteController {
    private final CustomerFavoriteService service;
    public CustomerFavoriteController(CustomerFavoriteService service) { this.service = service; }
    @GetMapping public CustomerFavoriteService.FavoritePage list(@AuthenticationPrincipal Jwt jwt,
            @RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "20") int size,
            @RequestParam(required = false) Long categoryId) {
        return service.list(id(jwt), page, size, categoryId);
    }
    @GetMapping("/ids") public List<Long> ids(@AuthenticationPrincipal Jwt jwt) { return service.ids(id(jwt)); }
    @PutMapping("/{collectionId}") public CustomerFavoriteService.State add(@AuthenticationPrincipal Jwt jwt, @PathVariable Long collectionId) {
        return service.set(id(jwt), collectionId, true);
    }
    @DeleteMapping("/{collectionId}") public CustomerFavoriteService.State remove(@AuthenticationPrincipal Jwt jwt, @PathVariable Long collectionId) {
        return service.set(id(jwt), collectionId, false);
    }
    private Long id(Jwt jwt) { return Long.valueOf(jwt.getClaimAsString("uid")); }
}
