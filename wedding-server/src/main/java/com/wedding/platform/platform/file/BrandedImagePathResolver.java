package com.wedding.platform.platform.file;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.nio.file.Path;

/** 品牌化图片路径解析器，负责解析品牌化图片路径相关内容。 */
@Component
public class BrandedImagePathResolver {

    private final String originalsDirectory;
    private final String brandedDirectory;

    /**
     * 构造品牌化图片路径解析器。
     *
     * @param originalsDirectory originals目录
     * @param brandedDirectory 品牌化目录
     */
    public BrandedImagePathResolver(
            @Value("${app.storage.originals:originals}") String originalsDirectory,
            @Value("${app.storage.branded:branded}") String brandedDirectory
    ) {
        this.originalsDirectory = validateDirectory(originalsDirectory);
        this.brandedDirectory = validateDirectory(brandedDirectory);
    }

    /**
     * 查询relative路径。
     *
     * @param originalPath 原图路径
     * @return 字符串结果
     */
    public String relativePath(String originalPath) {
        Path normalized = Path.of(normalizePath(originalPath)).normalize();
        Path originalsRoot = Path.of(originalsDirectory);
        if (!normalized.startsWith(originalsRoot)
                || normalized.getNameCount() <= originalsRoot.getNameCount()) {
            throw new IllegalStateException("Original image path is outside the configured originals directory");
        }
        String relative = originalsRoot.relativize(normalized).toString().replace('\\', '/');
        int slashIndex = relative.lastIndexOf('/');
        int extensionIndex = relative.lastIndexOf('.');
        if (extensionIndex > slashIndex) {
            relative = relative.substring(0, extensionIndex);
        }
        return brandedDirectory + "/" + relative + ".jpg";
    }

    /**
     * 查询公开链接。
     *
     * @param originalPath 原图路径
     * @return 字符串结果
     */
    public String publicUrl(String originalPath) {
        return "/media/" + relativePath(originalPath);
    }

    private String normalizePath(String value) {
        if (value == null || value.isBlank()) {
            throw new IllegalStateException("Original image path is required");
        }
        String normalized = value.trim().replace('\\', '/');
        Path path = Path.of(normalized).normalize();
        if (path.isAbsolute() || path.startsWith("..") || path.toString().isBlank()) {
            throw new IllegalStateException("Original image path must be relative to the storage root");
        }
        return path.toString().replace('\\', '/');
    }

    private String validateDirectory(String value) {
        Path path = Path.of(value).normalize();
        if (path.isAbsolute() || path.startsWith("..") || path.toString().isBlank()) {
            throw new IllegalStateException("Image storage directory must be relative to the storage root");
        }
        return path.toString().replace('\\', '/');
    }
}
