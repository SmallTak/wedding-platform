package com.wedding.platform.operations.notification.web;

import com.wedding.platform.operations.notification.application.UserNotificationService;
import jakarta.validation.Valid;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** Workbench通知接口控制器，提供Workbench通知相关的 HTTP 接口。 */
@RestController
@RequestMapping("/api/notifications")
@PreAuthorize("hasAnyRole('ADMIN', 'CREATOR') and hasAuthority('/notifications')")
public class WorkbenchNotificationController {

    private final UserNotificationService notificationService;

    /**
     * 构造Workbench通知控制器。
     *
     * @param notificationService 通知服务
     */
    public WorkbenchNotificationController(UserNotificationService notificationService) {
        this.notificationService = notificationService;
    }

    /**
     * 查询通知。
     *
     * @param jwt 登录用户 JWT
     * @param page 页码（从 0 开始）
     * @param size 每页条数
     * @param unreadOnly 布尔值
     * @return 通知分页结果
     */
    @GetMapping
    public UserNotificationDtos.NotificationPage notifications(
            @AuthenticationPrincipal Jwt jwt,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(defaultValue = "false") boolean unreadOnly
    ) {
        return notificationService.workbenchNotifications(userId(jwt), page, size, unreadOnly);
    }

    /**
     * 查询unread数量。
     *
     * @param jwt 登录用户 JWT
     * @return Unread数量响应
     */
    @GetMapping("/unread-count")
    public UserNotificationDtos.UnreadCountResponse unreadCount(@AuthenticationPrincipal Jwt jwt) {
        return notificationService.workbenchUnreadCount(userId(jwt));
    }

    /**
     * 标记读取。
     *
     * @param jwt 登录用户 JWT
     * @param notificationId 通知ID
     * @param request 标记读取请求参数
     * @return 通知响应
     */
    @PostMapping("/{notificationId}/read")
    public UserNotificationDtos.NotificationResponse markRead(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable Long notificationId,
            @Valid @RequestBody UserNotificationDtos.MarkReadRequest request
    ) {
        return notificationService.markWorkbenchRead(userId(jwt), notificationId, request);
    }

    /**
     * 标记全部读取。
     *
     * @param jwt 登录用户 JWT
     * @return 标记全部读取响应
     */
    @PostMapping("/read-all")
    public UserNotificationDtos.MarkAllReadResponse markAllRead(@AuthenticationPrincipal Jwt jwt) {
        return notificationService.markAllWorkbenchRead(userId(jwt));
    }

    private Long userId(Jwt jwt) {
        return Long.valueOf(jwt.getClaimAsString("uid"));
    }
}
