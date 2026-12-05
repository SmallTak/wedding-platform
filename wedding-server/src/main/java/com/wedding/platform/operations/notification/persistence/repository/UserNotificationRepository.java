package com.wedding.platform.operations.notification.persistence.repository;

import com.wedding.platform.operations.notification.persistence.entity.UserNotification;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.Optional;

/** 用户通知数据访问接口，负责用户通知的持久化与查询。 */
public interface UserNotificationRepository extends JpaRepository<UserNotification, Long> {

    /**
     * 查询用户通知。
     *
     * @param recipientUserId recipient用户ID
     * @param unreadOnly 布尔值
     * @param pageable 分页参数
     * @return 用户通知分页结果
     */
    @Query("""
            SELECT notification
            FROM UserNotification notification
            WHERE notification.recipientUserId = :recipientUserId
              AND notification.deleted = false
              AND (:unreadOnly = false OR notification.readAt IS NULL)
            ORDER BY notification.createdAt DESC, notification.id DESC
            """)
    Page<UserNotification> findUserNotifications(
            @Param("recipientUserId") Long recipientUserId,
            @Param("unreadOnly") boolean unreadOnly,
            Pageable pageable
    );

    /**
     * 按ID和Recipient用户ID和未删除查询用户通知。
     *
     * @param id ID
     * @param recipientUserId recipient用户ID
     * @return 用户通知（可能为空）
     */
    Optional<UserNotification> findByIdAndRecipientUserIdAndDeletedFalse(
            Long id,
            Long recipientUserId
    );

    /**
     * 按Recipient用户ID和读取时间为空和未删除统计数量用户通知。
     *
     * @param recipientUserId recipient用户ID
     * @return 数量
     */
    long countByRecipientUserIdAndReadAtIsNullAndDeletedFalse(Long recipientUserId);

    /**
     * 标记全部读取。
     *
     * @param recipientUserId recipient用户ID
     * @param readAt 读取时间
     * @return 数值结果
     */
    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("""
            UPDATE UserNotification notification
            SET notification.readAt = :readAt,
                notification.updatedAt = :readAt,
                notification.updatedBy = :recipientUserId,
                notification.version = notification.version + 1
            WHERE notification.recipientUserId = :recipientUserId
              AND notification.deleted = false
              AND notification.readAt IS NULL
            """)
    int markAllRead(
            @Param("recipientUserId") Long recipientUserId,
            @Param("readAt") Instant readAt
    );
}
