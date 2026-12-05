package com.wedding.platform.content.publication.web;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.time.Instant;

/** 公开访问数据传输对象定义，包含公开访问接口的请求与响应结构。 */
public final class PublicAccessDtos {

    private PublicAccessDtos() {
    }

    /**
     * 访问请求记录。
     *
     * @param password 密码
     */
    public record AccessRequest(
            @NotBlank(message = "Access password is required")
            @Size(min = 6, max = 64, message = "Access password must contain 6 to 64 characters")
            String password
    ) {
    }

    /**
     * 访问会话响应记录。
     *
     * @param expiresAt 过期时间
     */
    public record AccessSessionResponse(Instant expiresAt) {
    }
}
