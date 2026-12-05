package com.wedding.platform.operations.notification.web;

import com.wedding.platform.operations.notification.persistence.entity.UserNotificationRelatedType;
import com.wedding.platform.operations.notification.persistence.entity.UserNotificationType;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;

import java.time.Instant;
import java.util.List;

/** 用户通知数据传输对象定义，包含用户通知接口的请求与响应结构。 */
public final class UserNotificationDtos {

    private UserNotificationDtos() {
    }

    /**
     * 标记读取请求记录。
     *
     * @param version 版本号
     */
    public record MarkReadRequest(
            @NotNull(message = "Version is required")
            @PositiveOrZero(message = "Version must not be negative")
            Long version
    ) {
    }

    /**
     * 通知响应记录。
     *
     * @param id ID
     * @param type 类型
     * @param title 标题
     * @param content 字符串
     * @param relatedType 关联类型
     * @param relatedId 关联ID
     * @param readAt 读取时间
     * @param createdAt 创建时间
     * @param version 版本号
     */
    public record NotificationResponse(
            Long id,
            UserNotificationType type,
            String title,
            String content,
            UserNotificationRelatedType relatedType,
            Long relatedId,
            Instant readAt,
            Instant createdAt,
            Long version
    ) {
    }

    /**
     * 通知分页记录。
     *
     * @param content 内容
     * @param page 页码（从 0 开始）
     * @param size 每页条数
     * @param totalElements 总记录数
     * @param totalPages 总页数
     * @param unreadCount unread数量
     */
    public record NotificationPage(
            List<NotificationResponse> content,
            int page,
            int size,
            long totalElements,
            int totalPages,
            long unreadCount
    ) {
    }

    /**
     * Unread数量响应记录。
     *
     * @param unreadCount unread数量
     */
    public record UnreadCountResponse(long unreadCount) {
    }

    /**
     * 标记全部读取响应记录。
     *
     * @param updatedCount 已更新数量
     * @param readAt 读取时间
     */
    public record MarkAllReadResponse(long updatedCount, Instant readAt) {
    }
}
