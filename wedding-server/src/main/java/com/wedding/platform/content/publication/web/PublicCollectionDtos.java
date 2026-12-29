package com.wedding.platform.content.publication.web;

import com.wedding.platform.content.shared.CompareRole;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

/** 公开作品集数据传输对象定义，包含公开作品集接口的请求与响应结构。 */
public final class PublicCollectionDtos {

    private PublicCollectionDtos() {
    }

    /**
     * 分类汇总记录。
     *
     * @param id ID
     * @param name 名称
     * @param parentId 父ID
     * @param selectable 布尔值
     */
    public record CategorySummary(Long id, String name, Long parentId, boolean selectable) {
        /**
         * 构造分类汇总。
         *
         * @param id ID
         * @param name 名称
         */
        public CategorySummary(Long id, String name) { this(id, name, null, true); }
    }

    /**
     * 标签汇总记录。
     *
     * @param id ID
     * @param name 名称
     */
    public record TagSummary(Long id, String name) {
    }

    /**
     * 创作者汇总记录。
     *
     * @param id ID
     * @param displayName 展示名称
     * @param professionalRoles 专业角色
     */
    public record CreatorSummary(
            Long id,
            String displayName,
            List<String> professionalRoles
    ) {
    }

    /**
     * 作品集汇总记录。
     *
     * @param id ID
     * @param title 标题
     * @param description 描述
     * @param eventDate 活动日期
     * @param regionCode 地区编码
     * @param locationText 地点文本
     * @param category 分类
     * @param tags 标签
     * @param coverOriginalUrl 封面原图链接
     * @param coverPreviewUrl 封面预览链接
     * @param coverThumbnailUrl 封面缩略图链接
     * @param publishedAt 已发布时间
     * @param featured 是否精选
     * @param pinned 布尔值
     * @param creators 创作者
     * @param favoriteCount 收藏数量
     * @param hasCompare 是否has对比
     */
    public record CollectionSummary(
            Long id,
            String title,
            String description,
            LocalDate eventDate,
            String regionCode,
            String locationText,
            CategorySummary category,
            List<TagSummary> tags,
            String coverOriginalUrl,
            String coverPreviewUrl,
            String coverThumbnailUrl,
            Double coverFocusX,
            Double coverFocusY,
            String heroPhotoUrl,
            Instant publishedAt,
            Boolean featured,
            Boolean pinned,
            List<CreatorSummary> creators,
            long favoriteCount,
            boolean hasCompare
    ) {
    }

    /**
     * 公开照片记录。
     *
     * @param id ID
     * @param width 整型数值
     * @param height 整型数值
     * @param originalUrl 原图链接
     * @param previewUrl 预览链接
     * @param thumbnailUrl 缩略图链接
     * @param sortOrder 排序号
     * @param compareGroup 对比分组
     * @param compareRole 对比角色
     */
    public record PublicPhoto(
            Long id,
            Integer width,
            Integer height,
            String originalUrl,
            String previewUrl,
            String thumbnailUrl,
            Integer sortOrder,
            Integer compareGroup,
            CompareRole compareRole
    ) {
    }

    /**
     * 作品集详情记录。
     *
     * @param collection 作品集汇总
     * @param photos 照片
     * @param inquirySourceAvailable 是否咨询来源可用
     * @param afterLine 妆后一句，作品优先，否则分类默认，都没有则为空
     */
    public record CollectionDetail(
            CollectionSummary collection,
            List<PublicPhoto> photos,
            boolean inquirySourceAvailable,
            String afterLine
    ) {
    }

    /**
     * 作品集分页记录。
     *
     * @param content 内容
     * @param page 页码（从 0 开始）
     * @param size 每页条数
     * @param totalElements 总记录数
     * @param totalPages 总页数
     */
    public record CollectionPage(
            List<CollectionSummary> content,
            int page,
            int size,
            long totalElements,
            int totalPages
    ) {
    }
}
