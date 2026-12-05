package com.wedding.platform.content.media.web;

import jakarta.validation.constraints.*;
import java.time.Instant;
import java.util.Map;

/** 照片上传数据传输对象定义，包含照片上传接口的请求与响应结构。 */
public final class PhotoUploadDtos {
    private PhotoUploadDtos() {}

    /**
     * 创建请求记录。
     *
     * @param requestId 请求ID
     * @param originalName 原图名称
     * @param fileSize 文件大小
     * @param contentType 内容类型
     * @param contentMd5 内容Md5
     */
    public record CreateRequest(
            @NotBlank @Pattern(regexp = "[a-fA-F0-9-]{36}") String requestId,
            @NotBlank @Size(max = 255) String originalName,
            @NotNull @Min(1) @Max(52428800) Long fileSize,
            @NotBlank @Pattern(regexp = "image/(jpeg|png)") String contentType,
            @NotBlank @Pattern(regexp = "[A-Za-z0-9+/]{22}==") String contentMd5
    ) {}

    /**
     * 岗位响应记录。
     *
     * @param id ID
     * @param requestId 请求ID
     * @param originalName 原图名称
     * @param fileSize 文件大小
     * @param status 状态
     * @param photoId 照片ID
     * @param failureMessage 失败消息
     * @param createdAt 创建时间
     * @param expiresAt 过期时间
     */
    public record JobResponse(String id, String requestId, String originalName, long fileSize, String status,
                              Long photoId, String failureMessage, Instant createdAt, Instant expiresAt) {}
    /**
     * 上传发放记录。
     *
     * @param job 岗位
     * @param uploadUrl 上传地址
     * @param headers 请求头
     * @param uploadExpiresAt 上传Expires时间
     */
    public record UploadGrant(JobResponse job, String uploadUrl, Map<String, String> headers, Instant uploadExpiresAt) {}
}
