package com.wedding.platform.operations.site.web;

import com.wedding.platform.operations.site.application.HomepageService;
import com.wedding.platform.operations.site.application.SolarTermLines;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** 公开首页接口控制器，提供公开首页相关的 HTTP 接口。 */
@RestController
@RequestMapping("/api/public/home")
public class PublicHomepageController {

    private final HomepageService homepageService;

    /**
     * 构造公开首页控制器。
     *
     * @param homepageService 首页服务
     */
    public PublicHomepageController(HomepageService homepageService) {
        this.homepageService = homepageService;
    }

    /**
     * 查询首页。
     *
     * @param ifNoneMatch if无Match
     * @return 公开首页响应
     */
    @GetMapping
    public ResponseEntity<HomepageDtos.PublicHomepage> homepage(
            @RequestHeader(value = HttpHeaders.IF_NONE_MATCH, required = false) String ifNoneMatch
    ) {
        var cached = homepageService.cachedPublicHomepage();
        if (cached.matches(ifNoneMatch)) {
            return ResponseEntity.status(HttpStatus.NOT_MODIFIED)
                    .eTag(cached.eTag())
                    .header(HttpHeaders.CACHE_CONTROL, "public, no-cache")
                    .build();
        }
        return ResponseEntity.ok()
                .eTag(cached.eTag())
                .header(HttpHeaders.CACHE_CONTROL, "public, no-cache")
                .body(cached.body());
    }

    /**
     * 当天的节气一行。单独算，不放进首页缓存，避免换日之后还是昨天的句子。
     *
     * @return 节气名和那一句
     */
    @GetMapping("/solar-term")
    public SolarTermLines.Line solarTerm() {
        return SolarTermLines.today();
    }
}
