package com.wedding.platform.operations.feedback.web;

import java.time.Instant;
import java.util.List;

/** 公开反馈数据传输对象定义，包含公开反馈接口的请求与响应结构。 */
public final class PublicFeedbackDtos {

    private PublicFeedbackDtos() {
    }

    /**
     * 回复记录。
     *
     * @param content 字符串
     * @param publishedAt 已发布时间
     */
    public record Reply(String content, Instant publishedAt) {
    }

    /**
     * 反馈记录。
     *
     * @param id ID
     * @param collectionId 作品集ID
     * @param collectionTitle 作品集标题
     * @param creatorId 创作者ID
     * @param creatorDisplayName 创作者展示名称
     * @param professionalRoles 专业角色
     * @param customerDisplayName 客户展示名称
     * @param rating 评分
     * @param content 字符串
     * @param publishedAt 已发布时间
     * @param reply 回复
     */
    public record Feedback(
            Long id,
            Long collectionId,
            String collectionTitle,
            Long creatorId,
            String creatorDisplayName,
            List<String> professionalRoles,
            String customerDisplayName,
            Integer rating,
            String content,
            Instant publishedAt,
            Reply reply
    ) {
    }

    /**
     * 反馈分页记录。
     *
     * @param content 内容
     * @param page 页码（从 0 开始）
     * @param size 每页条数
     * @param totalElements 总记录数
     * @param totalPages 总页数
     */
    public record FeedbackPage(
            List<Feedback> content,
            int page,
            int size,
            long totalElements,
            int totalPages
    ) {
    }
}
