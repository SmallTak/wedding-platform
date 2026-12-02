package com.wedding.platform.content.media.web;

import jakarta.validation.constraints.*;
import java.time.Instant;
import java.util.Map;

public final class PhotoUploadDtos {
    private PhotoUploadDtos() {}

    public record CreateRequest(
            @NotBlank @Pattern(regexp = "[a-fA-F0-9-]{36}") String requestId,
            @NotBlank @Size(max = 255) String originalName,
            @NotNull @Min(1) @Max(52428800) Long fileSize,
            @NotBlank @Pattern(regexp = "image/(jpeg|png)") String contentType,
            @NotBlank @Pattern(regexp = "[A-Za-z0-9+/]{22}==") String contentMd5
    ) {}

    public record JobResponse(String id, String requestId, String originalName, long fileSize, String status,
                              Long photoId, String failureMessage, Instant createdAt, Instant expiresAt) {}
    public record UploadGrant(JobResponse job, String uploadUrl, Map<String, String> headers, Instant uploadExpiresAt) {}
}
