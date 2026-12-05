package com.wedding.platform.content.media.web;

import com.wedding.platform.platform.file.MediaStorage;
import com.wedding.platform.platform.web.ApiException;
import org.springframework.core.io.Resource;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

import java.util.concurrent.TimeUnit;

/** The same derivative paths that Nginx previously exposed; originals are never routed here. */
@RestController
public class PublicMediaController {
    private final MediaStorage storage;

    /**
     * 构造公开媒体控制器。
     *
     * @param storage 存储
     */
    public PublicMediaController(MediaStorage storage) { this.storage = storage; }

    /**
     * 查询图片。
     *
     * @param kind 种类
     * @param year 年份
     * @param month 月份
     * @param fileName 文件名称
     * @return 资源响应
     */
    @GetMapping("/api/public/media/{kind}/{year}/{month}/{fileName}")
    public ResponseEntity<Resource> image(@PathVariable String kind, @PathVariable String year,
                                          @PathVariable String month, @PathVariable String fileName) {
        String extensionPattern = "assets".equals(kind) ? "(jpg|png|webp)" : "jpg";
        if (!kind.matches("branded|previews|thumbnails|assets") || !year.matches("\\d{4}")
                || !month.matches("0[1-9]|1[0-2]")
                || !fileName.matches("[a-fA-F0-9-]{36}\\." + extensionPattern)) {
            throw new ApiException(HttpStatus.NOT_FOUND, "MEDIA_NOT_FOUND", "Image was not found");
        }
        String path = kind + "/" + year + "/" + month + "/" + fileName;
        var signedUrl = storage.signedUrl(path);
        if (signedUrl.isPresent()) {
            return ResponseEntity.status(HttpStatus.FOUND).cacheControl(CacheControl.noStore())
                    .location(signedUrl.get()).build();
        }
        return ResponseEntity.ok().cacheControl(CacheControl.maxAge(30, TimeUnit.DAYS).cachePublic())
                .contentType(fileName.endsWith(".png") ? MediaType.IMAGE_PNG
                        : fileName.endsWith(".webp") ? MediaType.parseMediaType("image/webp") : MediaType.IMAGE_JPEG)
                .body(storage.localResource(path));
    }
}
