package com.wedding.platform.operations.site.web;

import com.wedding.platform.operations.inquiry.persistence.entity.InquiryActivityType;
import com.wedding.platform.operations.inquiry.web.InquiryDtos;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.util.List;

public final class ServiceCatalogDtos {
    private ServiceCatalogDtos() { }

    public record Item(
            @NotBlank @Pattern(regexp = "[a-zA-Z0-9_-]{1,64}") String id,
            @NotBlank(message = "请填写服务项目名称") @Size(max = 100) String label,
            @NotNull InquiryActivityType value,
            @NotNull Boolean visible,
            @Positive Long categoryId
    ) {
        public Item(String id, String label, InquiryActivityType value, Boolean visible) {
            this(id, label, value, visible, null);
        }
    }

    public record Group(
            @NotBlank @Pattern(regexp = "[a-zA-Z0-9_-]{1,64}") String id,
            @NotBlank(message = "请填写板块名称") @Size(max = 100) String label,
            @NotNull @Size(max = 80) String english,
            @NotBlank(message = "请填写板块介绍") @Size(max = 500) String description,
            @NotNull Boolean visible,
            @NotNull @Size(max = 30) List<@NotNull @Positive Long> categoryIds,
            @NotNull @Size(max = 50) List<@NotNull @Valid Item> options
    ) { }

    public record UpdateRequest(
            @NotNull @PositiveOrZero Long version,
            @NotNull @Size(max = 20) List<@NotNull @Valid Group> groups
    ) { }

    public record Category(Long id, String name, String status, Long parentId, boolean selectable) { }
    public record Settings(Long version, List<Group> groups, List<Category> categories,
                           List<InquiryDtos.ActivityGroup> activityGroups) { }
}
