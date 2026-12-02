package com.wedding.platform.operations.site.web;

import com.wedding.platform.operations.site.application.ServiceCatalogService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/admin/site/home/services")
@PreAuthorize("hasRole('ADMIN') and hasAuthority('/site/home')")
public class ServiceCatalogAdminController {
    private final ServiceCatalogService service;

    public ServiceCatalogAdminController(ServiceCatalogService service) { this.service = service; }

    @GetMapping
    public ServiceCatalogDtos.Settings settings(@AuthenticationPrincipal Jwt jwt) {
        return service.settings(Long.valueOf(jwt.getClaimAsString("uid")));
    }

    @PutMapping
    public ServiceCatalogDtos.Settings update(@AuthenticationPrincipal Jwt jwt,
            @Valid @RequestBody ServiceCatalogDtos.UpdateRequest request, HttpServletRequest servletRequest) {
        String forwarded = servletRequest.getHeader("X-Forwarded-For");
        String ip = forwarded == null || forwarded.isBlank() ? servletRequest.getRemoteAddr() : forwarded.split(",")[0].trim();
        return service.update(Long.valueOf(jwt.getClaimAsString("uid")), request, ip);
    }
}
