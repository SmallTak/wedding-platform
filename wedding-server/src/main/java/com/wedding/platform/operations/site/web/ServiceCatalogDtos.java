package com.wedding.platform.operations.site.web;

import com.wedding.platform.operations.inquiry.persistence.entity.InquiryActivityType;
import com.wedding.platform.operations.inquiry.web.InquiryDtos;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.util.List;

/** 服务目录数据传输对象定义，包含服务目录接口的请求与响应结构。 */
public final class ServiceCatalogDtos {
    private ServiceCatalogDtos() { }

    /**
     * 项记录。
     *
     * @param id ID
     * @param label 标签
     * @param value 咨询Activity类型
     * @param visible 是否可见
     * @param categoryId 分类ID
     */
    public record Item(
            @NotBlank @Pattern(regexp = "[a-zA-Z0-9_-]{1,64}") String id,
            @NotBlank(message = "请填写服务项目名称") @Size(max = 100) String label,
            @NotNull InquiryActivityType value,
            @NotNull Boolean visible,
            @Positive Long categoryId
    ) {
        /**
         * 构造项。
         *
         * @param id ID
         * @param label 标签
         * @param value 咨询Activity类型
         * @param visible 是否可见
         */
        public Item(String id, String label, InquiryActivityType value, Boolean visible) {
            this(id, label, value, visible, null);
        }
    }

    /**
     * 分组记录。
     *
     * @param id ID
     * @param label 标签
     * @param english 字符串
     * @param description 描述
     * @param visible 是否可见
     * @param categoryIds 分类ID列表
     * @param options 选项
     */
    public record Group(
            @NotBlank @Pattern(regexp = "[a-zA-Z0-9_-]{1,64}") String id,
            @NotBlank(message = "请填写板块名称") @Size(max = 100) String label,
            @NotNull @Size(max = 80) String english,
            @NotBlank(message = "请填写板块介绍") @Size(max = 500) String description,
            @NotNull Boolean visible,
            @NotNull @Size(max = 30) List<@NotNull @Positive Long> categoryIds,
            @NotNull @Size(max = 50) List<@NotNull @Valid Item> options
    ) { }

    /**
     * 更新请求记录。
     *
     * @param version 版本号
     * @param groups 分组
     */
    public record UpdateRequest(
            @NotNull @PositiveOrZero Long version,
            @NotNull @Size(max = 20) List<@NotNull @Valid Group> groups
    ) { }

    /**
     * 分类记录。
     *
     * @param id ID
     * @param name 名称
     * @param status 状态
     * @param parentId 父ID
     * @param selectable 布尔值
     */
    public record Category(Long id, String name, String status, Long parentId, boolean selectable) { }
    /**
     * 设置记录。
     *
     * @param version 版本号
     * @param groups 分组
     * @param categories 分类
     * @param activityGroups activity分组
     */
    public record Settings(Long version, List<Group> groups, List<Category> categories,
                           List<InquiryDtos.ActivityGroup> activityGroups) { }
}
