package com.wedding.platform.system.account.web;

import com.wedding.platform.platform.file.AvatarStorageService;
import com.wedding.platform.platform.file.MediaStorage;
import com.wedding.platform.system.account.application.AccountService;
import org.springframework.core.io.Resource;
import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.util.concurrent.TimeUnit;

/** 头像接口控制器，提供头像相关的 HTTP 接口。 */
@RestController
@RequestMapping("/api")
public class AvatarController {

    private final AvatarStorageService storageService;
    private final AccountService accountService;
    private final MediaStorage mediaStorage;

    /**
     * 构造头像控制器。
     *
     * @param storageService 存储服务
     * @param accountService 账号服务
     * @param mediaStorage 媒体存储
     */
    public AvatarController(AvatarStorageService storageService, AccountService accountService, MediaStorage mediaStorage) {
        this.mediaStorage = mediaStorage;
        this.storageService = storageService;
        this.accountService = accountService;
    }

    /**
     * 上传头像。
     *
     * @param jwt 登录用户 JWT
     * @param file 文件
     * @return 头像响应
     */
    @PostMapping(path = "/account/avatar", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public AvatarResponse upload(
            @AuthenticationPrincipal Jwt jwt,
            @RequestParam("file") MultipartFile file
    ) {
        Long userId = AuthController.userId(jwt);
        accountService.getUser(userId);
        return new AvatarResponse(storageService.store(userId, file));
    }

    /**
     * 查询头像。
     *
     * @param userId 用户ID
     * @param fileName 文件名称
     * @return 资源响应
     */
    @GetMapping("/public/avatars/{userId}/{fileName:.+}")
    public ResponseEntity<Resource> avatar(
            @PathVariable Long userId,
            @PathVariable String fileName
    ) {
        String path = storageService.path(userId, fileName);
        var signedUrl = mediaStorage.signedUrl(path);
        if (signedUrl.isPresent()) {
            return ResponseEntity.status(302).cacheControl(CacheControl.noStore())
                    .location(signedUrl.get()).build();
        }
        Resource resource = mediaStorage.localResource(path);
        return ResponseEntity.ok()
                .cacheControl(CacheControl.maxAge(30, TimeUnit.DAYS).cachePublic())
                .contentType(contentType(fileName))
                .body(resource);
    }

    private MediaType contentType(String fileName) {
        if (fileName.endsWith(".png")) {
            return MediaType.IMAGE_PNG;
        }
        if (fileName.endsWith(".webp")) {
            return MediaType.parseMediaType("image/webp");
        }
        return MediaType.IMAGE_JPEG;
    }

    /**
     * 头像响应记录。
     *
     * @param path 路径
     */
    public record AvatarResponse(String path) {
    }
}
