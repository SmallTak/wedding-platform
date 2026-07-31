package com.wedding.platform.operations.site.web;

import com.wedding.platform.operations.site.application.HomepageService;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/public/home")
public class PublicHomepageController {

    private final HomepageService homepageService;

    public PublicHomepageController(HomepageService homepageService) {
        this.homepageService = homepageService;
    }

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
}
