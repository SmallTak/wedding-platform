package com.wedding.platform.platform.web;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.Instant;
import java.util.Map;

/** 公开状态接口控制器，提供公开状态相关的 HTTP 接口。 */
@RestController
@RequestMapping("/api/public")
public class PublicStatusController {

    private final String applicationName;

    /**
     * 构造公开状态控制器。
     *
     * @param applicationName 应用名称
     */
    public PublicStatusController(@Value("${spring.application.name}") String applicationName) {
        this.applicationName = applicationName;
    }

    /**
     * 查询状态。
     *
     * @return 键值映射结果
     */
    @GetMapping("/status")
    public Map<String, Object> status() {
        return Map.of(
                "application", applicationName,
                "status", "UP",
                "time", Instant.now()
        );
    }
}

