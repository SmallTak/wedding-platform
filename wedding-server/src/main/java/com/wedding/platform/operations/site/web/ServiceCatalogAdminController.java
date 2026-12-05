package com.wedding.platform.operations.site.web;

import com.wedding.platform.operations.site.application.ServiceCatalogService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

/** 服务目录管理端接口控制器，提供服务目录管理端相关的 HTTP 接口。 */
@RestController
@RequestMapping("/api/admin/site/home/services")
@PreAuthorize("hasRole('ADMIN') and hasAuthority('/site/home')")
public class ServiceCatalogAdminController {
    private final ServiceCatalogService service;

    /**
     * 构造服务目录管理端控制器。
     *
     * @param service 服务目录服务
     */
    public ServiceCatalogAdminController(ServiceCatalogService service) { this.service = service; }

    /**
     * 获取服务目录管理端设置。
     *
     * @param jwt 登录用户 JWT
     * @return 设置
     */
    @GetMapping
    public ServiceCatalogDtos.Settings settings(@AuthenticationPrincipal Jwt jwt) {
        return service.settings(Long.valueOf(jwt.getClaimAsString("uid")));
    }

    /**
     * 更新服务目录管理端。
     *
     * @param jwt 登录用户 JWT
     * @param request 更新请求参数
     * @param servletRequest servlet请求
     * @return 设置
     */
    @PutMapping
    public ServiceCatalogDtos.Settings update(@AuthenticationPrincipal Jwt jwt,
            @Valid @RequestBody ServiceCatalogDtos.UpdateRequest request, HttpServletRequest servletRequest) {
        String forwarded = servletRequest.getHeader("X-Forwarded-For");
        String ip = forwarded == null || forwarded.isBlank() ? servletRequest.getRemoteAddr() : forwarded.split(",")[0].trim();
        return service.update(Long.valueOf(jwt.getClaimAsString("uid")), request, ip);
    }
}
