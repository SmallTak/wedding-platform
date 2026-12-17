package com.wedding.platform.operations.site.web;

import com.wedding.platform.operations.site.persistence.entity.HomepageCarouselItem.Channel;
import com.wedding.platform.operations.site.application.BrandProfileService;
import com.wedding.platform.operations.site.application.HomepageService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** 首页管理端接口控制器，提供首页管理端相关的 HTTP 接口。 */
@RestController
@RequestMapping("/api/admin/site/home")
@PreAuthorize("hasRole('ADMIN') and hasAuthority('/site/home')")
public class HomepageAdminController {

    private final HomepageService homepageService;
    private final BrandProfileService brandProfileService;

    /**
     * 构造首页管理端控制器。
     *
     * @param homepageService 首页服务
     * @param brandProfileService 品牌资料服务
     */
    public HomepageAdminController(HomepageService homepageService, BrandProfileService brandProfileService) {
        this.homepageService = homepageService;
        this.brandProfileService = brandProfileService;
    }

    /**
     * 查询选项。
     *
     * @param jwt 登录用户 JWT
     * @return 特性选项
     */
    @GetMapping
    public HomepageDtos.FeatureOptions options(@AuthenticationPrincipal Jwt jwt) {
        return homepageService.options(userId(jwt));
    }

    /**
     * 替换首页管理端。
     *
     * @param jwt 登录用户 JWT
     * @param request 替换特性请求参数
     * @param servletRequest servlet请求
     * @return 特性选项
     */
    @PutMapping
    public HomepageDtos.FeatureOptions replace(
            @AuthenticationPrincipal Jwt jwt,
            @Valid @RequestBody HomepageDtos.ReplaceFeaturesRequest request,
            HttpServletRequest servletRequest
    ) {
        return homepageService.replace(userId(jwt), request, clientIp(servletRequest));
    }

    /**
     * 查询轮播图选项。
     *
     * @param jwt 登录用户 JWT
     * @return 轮播图选项
     */
    @GetMapping("/carousel")
    public HomepageDtos.CarouselOptions carouselOptions(@AuthenticationPrincipal Jwt jwt) {
        return homepageService.carouselOptions(userId(jwt), Channel.WEB);
    }

    /**
     * 替换轮播图。
     *
     * @param jwt 登录用户 JWT
     * @param request 替换轮播图请求参数
     * @param servletRequest servlet请求
     * @return 轮播图选项
     */
    @PutMapping("/carousel")
    public HomepageDtos.CarouselOptions replaceCarousel(
            @AuthenticationPrincipal Jwt jwt,
            @Valid @RequestBody HomepageDtos.ReplaceCarouselRequest request,
            HttpServletRequest servletRequest
    ) {
        return homepageService.replaceCarousel(userId(jwt), Channel.WEB, request, clientIp(servletRequest));
    }

    @GetMapping("/carousel/miniapp")
    public HomepageDtos.CarouselOptions miniappCarousel(@AuthenticationPrincipal Jwt jwt) {
        return homepageService.carouselOptions(userId(jwt), Channel.MINIAPP);
    }

    @PutMapping("/carousel/miniapp")
    public HomepageDtos.CarouselOptions replaceMiniappCarousel(
            @AuthenticationPrincipal Jwt jwt,
            @Valid @RequestBody HomepageDtos.ReplaceCarouselRequest request,
            HttpServletRequest servletRequest
    ) {
        return homepageService.replaceCarousel(userId(jwt), Channel.MINIAPP, request, clientIp(servletRequest));
    }

    /**
     * 查询关于。
     *
     * @param jwt 登录用户 JWT
     * @return 关于设置
     */
    @GetMapping("/about")
    public HomepageDtos.AboutSettings about(@AuthenticationPrincipal Jwt jwt) {
        return brandProfileService.settings(userId(jwt));
    }

    /**
     * 替换关于。
     *
     * @param jwt 登录用户 JWT
     * @param request 更新关于请求参数
     * @param servletRequest servlet请求
     * @return 关于设置
     */
    @PutMapping("/about")
    public HomepageDtos.AboutSettings replaceAbout(
            @AuthenticationPrincipal Jwt jwt,
            @Valid @RequestBody HomepageDtos.UpdateAboutRequest request,
            HttpServletRequest servletRequest
    ) {
        return brandProfileService.update(userId(jwt), request, clientIp(servletRequest));
    }

    private Long userId(Jwt jwt) {
        return Long.valueOf(jwt.getClaimAsString("uid"));
    }

    private String clientIp(HttpServletRequest request) {
        String forwarded = request.getHeader("X-Forwarded-For");
        return forwarded == null || forwarded.isBlank() ? request.getRemoteAddr() : forwarded.split(",")[0].trim();
    }
}
