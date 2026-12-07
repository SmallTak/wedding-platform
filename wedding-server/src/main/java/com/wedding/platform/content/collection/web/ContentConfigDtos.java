package com.wedding.platform.content.collection.web;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

import java.time.Instant;

/** 内容配置数据传输对象定义，包含内容配置接口的请求与响应结构。 */
public final class ContentConfigDtos {

    private ContentConfigDtos() {
    }

    /**
     * 创建分类请求记录。
     *
     * @param name 名称
     * @param description 描述
     * @param sortOrder 排序号
     * @param parentId 父ID
     * @param afterLine 妆后默认一句，可空
     */
    public record CreateCategoryRequest(
            @NotBlank(message = "Category name is required")
            @Size(max = 100, message = "Category name is too long")
            String name,
            @Size(max = 500, message = "Category description is too long")
            String description,
            @NotNull(message = "Sort order is required")
            @PositiveOrZero(message = "Sort order must not be negative")
            Integer sortOrder,
            @jakarta.validation.constraints.Positive Long parentId,
            @Size(max = 40, message = "After line is too long")
            String afterLine
    ) {
    }

    /**
     * 更新分类请求记录。
     *
     * @param version 版本号
     * @param name 名称
     * @param description 描述
     * @param sortOrder 排序号
     * @param status 状态
     * @param parentId 父ID
     * @param moveToRoot 是否移动目标根
     * @param afterLine 妆后默认一句，可空
     */
    public record UpdateCategoryRequest(
            @NotNull(message = "Version is required")
            @PositiveOrZero(message = "Version must not be negative")
            Long version,
            @NotBlank(message = "Category name is required")
            @Size(max = 100, message = "Category name is too long")
            String name,
            @Size(max = 500, message = "Category description is too long")
            String description,
            @NotNull(message = "Sort order is required")
            @PositiveOrZero(message = "Sort order must not be negative")
            Integer sortOrder,
            @NotBlank(message = "Status is required")
            @Pattern(regexp = "ACTIVE|DISABLED", message = "Status must be ACTIVE or DISABLED")
            String status,
            @jakarta.validation.constraints.Positive Long parentId,
            Boolean moveToRoot,
            @Size(max = 40, message = "After line is too long")
            String afterLine
    ) {
    }

    /**
     * 创建标签请求记录。
     *
     * @param name 名称
     * @param sortOrder 排序号
     */
    public record CreateTagRequest(
            @NotBlank(message = "Tag name is required")
            @Size(max = 100, message = "Tag name is too long")
            String name,
            @NotNull(message = "Sort order is required")
            @PositiveOrZero(message = "Sort order must not be negative")
            Integer sortOrder
    ) {
    }

    /**
     * 更新标签请求记录。
     *
     * @param version 版本号
     * @param name 名称
     * @param sortOrder 排序号
     * @param status 状态
     */
    public record UpdateTagRequest(
            @NotNull(message = "Version is required")
            @PositiveOrZero(message = "Version must not be negative")
            Long version,
            @NotBlank(message = "Tag name is required")
            @Size(max = 100, message = "Tag name is too long")
            String name,
            @NotNull(message = "Sort order is required")
            @PositiveOrZero(message = "Sort order must not be negative")
            Integer sortOrder,
            @NotBlank(message = "Status is required")
            @Pattern(regexp = "ACTIVE|DISABLED", message = "Status must be ACTIVE or DISABLED")
            String status
    ) {
    }

    /**
     * 分类响应记录。
     *
     * @param id ID
     * @param name 名称
     * @param parentId 父ID
     * @param selectable 布尔值
     * @param description 描述
     * @param sortOrder 排序号
     * @param status 状态
     * @param version 版本号
     * @param createdAt 创建时间
     * @param updatedAt 更新时间
     * @param afterLine 妆后默认一句
     */
    public record CategoryResponse(
            Long id,
            String name,
            Long parentId,
            boolean selectable,
            String description,
            Integer sortOrder,
            String status,
            Long version,
            Instant createdAt,
            Instant updatedAt,
            String afterLine
    ) {
    }

    /**
     * 标签响应记录。
     *
     * @param id ID
     * @param name 名称
     * @param sortOrder 排序号
     * @param status 状态
     * @param version 版本号
     * @param createdAt 创建时间
     * @param updatedAt 更新时间
     */
    public record TagResponse(
            Long id,
            String name,
            Integer sortOrder,
            String status,
            Long version,
            Instant createdAt,
            Instant updatedAt
    ) {
    }
}
