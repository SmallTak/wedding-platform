package com.wedding.platform.operations.inquiry.web;

import com.wedding.platform.operations.inquiry.persistence.entity.InquiryFollowStatus;
import com.wedding.platform.operations.inquiry.persistence.entity.InquiryActivityType;
import com.wedding.platform.operations.inquiry.persistence.entity.InquiryBudgetRange;
import com.wedding.platform.operations.inquiry.persistence.entity.SiteVisitStatus;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/** 咨询数据传输对象定义，包含咨询接口的请求与响应结构。 */
public final class InquiryDtos {

    private InquiryDtos() {
    }

    /**
     * 创建咨询请求记录。
     *
     * @param name 名称
     * @param contact 联系人
     * @param weddingDate 婚庆日期
     * @param region 地区
     * @param serviceNeeds 服务Needs
     * @param remark 重标记
     * @param website 字符串
     * @param eventDate 活动日期
     * @param activityType activity类型
     * @param guestCount guest数量
     * @param budgetRange 咨询BudgetRange
     * @param venueAddress venue地址
     * @param siteVisitRequired 是否站点访问Required
     * @param preferredVisitDate preferred访问日期
     * @param serviceLabel 服务标签
     * @param sourceCollectionId 来源作品集ID
     */
    public record CreateInquiryRequest(
            @NotBlank(message = "Name is required")
            @Size(max = 100, message = "Name is too long")
            String name,
            @NotBlank(message = "Contact is required")
            @Size(min = 5, max = 120, message = "Contact must contain 5 to 120 characters")
            String contact,
            LocalDate weddingDate,
            @Size(max = 200, message = "Region is too long") String region,
            @NotBlank(message = "Service needs are required")
            @Size(max = 1000, message = "Service needs are too long")
            String serviceNeeds,
            @Size(max = 2000, message = "Remark is too long") String remark,
            @Size(max = 200, message = "Website field is too long") String website,
            LocalDate eventDate,
            InquiryActivityType activityType,
            @Min(value = 1, message = "Guest count must be at least 1")
            @Max(value = 100000, message = "Guest count must not exceed 100000") Integer guestCount,
            InquiryBudgetRange budgetRange,
            @Size(max = 300, message = "Venue address is too long") String venueAddress,
            Boolean siteVisitRequired,
            LocalDate preferredVisitDate,
            @Size(max = 100) String serviceLabel,
            @Positive(message = "Source collection ID must be positive") Long sourceCollectionId
    ) {
    }

    /**
     * 来源作品集响应记录。
     *
     * @param id ID
     * @param title 标题
     * @param categoryName 分类名称
     */
    public record SourceCollectionResponse(Long id, String title, String categoryName) { }

    /**
     * 咨询Receipt记录。
     *
     * @param referenceCode 参考编码
     * @param submittedAt submitted时间
     */
    public record InquiryReceipt(String referenceCode, Instant submittedAt) {
    }

    /**
     * 选项记录。
     *
     * @param value 字符串
     * @param label 标签
     */
    public record Option(String value, String label) { }
    /**
     * Activity分组记录。
     *
     * @param label 标签
     * @param options 选项
     */
    public record ActivityGroup(String label, List<Option> options) { }
    /**
     * 咨询选项记录。
     *
     * @param activityGroups activity分组
     * @param budgetRanges 列表
     * @param siteVisitStatuses 站点访问Statuses
     */
    public record InquiryOptions(
            List<ActivityGroup> activityGroups,
            List<Option> budgetRanges,
            List<Option> siteVisitStatuses
    ) { }

    /**
     * 更新站点访问请求记录。
     *
     * @param version 版本号
     * @param status 状态
     * @param scheduledAt 已排期时间
     * @param address 地址
     * @param assignee 字符串
     * @param note 备注
     */
    public record UpdateSiteVisitRequest(
            @NotNull @PositiveOrZero Long version,
            @NotNull SiteVisitStatus status,
            LocalDateTime scheduledAt,
            @Size(max = 300) String address,
            @Size(max = 100) String assignee,
            @Size(max = 2000) String note
    ) { }

    /**
     * 更新咨询请求记录。
     *
     * @param version 版本号
     * @param followStatus 关注状态
     * @param followNote 关注备注
     */
    public record UpdateInquiryRequest(
            @NotNull(message = "Version is required")
            @PositiveOrZero(message = "Version must not be negative")
            Long version,
            @NotNull(message = "Follow status is required")
            InquiryFollowStatus followStatus,
            @Size(max = 2000, message = "Follow note is too long") String followNote
    ) {
    }

    /**
     * 咨询响应记录。
     *
     * @param id ID
     * @param referenceCode 参考编码
     * @param name 名称
     * @param contact 联系人
     * @param weddingDate 婚庆日期
     * @param region 地区
     * @param serviceNeeds 服务Needs
     * @param remark 重标记
     * @param followStatus 关注状态
     * @param followNote 关注备注
     * @param assignedAdminId 已分配管理端ID
     * @param source 来源
     * @param createdAt 创建时间
     * @param updatedAt 更新时间
     * @param version 版本号
     * @param eventDate 活动日期
     * @param activityType activity类型
     * @param guestCount guest数量
     * @param budgetRange 咨询BudgetRange
     * @param venueAddress venue地址
     * @param siteVisitRequired 是否站点访问Required
     * @param preferredVisitDate preferred访问日期
     * @param siteVisitStatus 站点访问状态
     * @param siteVisitAt 站点访问时间
     * @param siteVisitAddress 站点访问地址
     * @param siteVisitAssignee 站点访问Assignee
     * @param siteVisitNote 站点访问备注
     * @param serviceLabel 服务标签
     * @param sourceCollectionId 来源作品集ID
     * @param sourceCollectionTitle 来源作品集标题
     * @param sourceCategoryName 来源分类名称
     * @param customerId 客户ID
     * @param serviceId 服务ID
     * @param references 参考
     * @param nextFollowUpAt next关注Up时间
     * @param nextAction next操作
     * @param customerMessage 客户消息
     * @param assignedAdminName 已分配管理端名称
     */
    public record InquiryResponse(
            Long id,
            String referenceCode,
            String name,
            String contact,
            LocalDate weddingDate,
            String region,
            String serviceNeeds,
            String remark,
            InquiryFollowStatus followStatus,
            String followNote,
            Long assignedAdminId,
            String source,
            Instant createdAt,
            Instant updatedAt,
            Long version,
            LocalDate eventDate,
            InquiryActivityType activityType,
            Integer guestCount,
            InquiryBudgetRange budgetRange,
            String venueAddress,
            Boolean siteVisitRequired,
            LocalDate preferredVisitDate,
            SiteVisitStatus siteVisitStatus,
            LocalDateTime siteVisitAt,
            String siteVisitAddress,
            String siteVisitAssignee,
            String siteVisitNote,
            String serviceLabel,
            Long sourceCollectionId,
            String sourceCollectionTitle,
            String sourceCategoryName,
            Long customerId,
            String serviceId,
            List<CustomerInquiryDtos.Reference> references,
            Instant nextFollowUpAt,
            String nextAction,
            String customerMessage,
            String assignedAdminName
    ) {
    }

    /**
     * Assignee记录。
     *
     * @param id ID
     * @param displayName 展示名称
     */
    public record Assignee(Long id, String displayName) { }
    /**
     * 工作流请求记录。
     *
     * @param version 版本号
     * @param assignedAdminId 已分配管理端ID
     * @param followStatus 关注状态
     * @param followNote 关注备注
     * @param nextFollowUpAt next关注Up时间
     * @param nextAction next操作
     * @param customerMessage 客户消息
     */
    public record WorkflowRequest(
            @NotNull @PositiveOrZero Long version,
            @Positive Long assignedAdminId,
            @NotNull InquiryFollowStatus followStatus,
            @Size(max = 2000) String followNote,
            Instant nextFollowUpAt,
            @Size(max = 1000) String nextAction,
            @Size(max = 2000) String customerMessage
    ) { }

    /**
     * 任务队列记录。
     *
     * @param total 合计
     * @param items 项
     */
    public record TaskQueue(long total, List<InquiryResponse> items) { }

    /**
     * 咨询任务记录。
     *
     * @param generatedAt 已生成时间
     * @param timeZone 时间时区
     * @param visitWindowEnd 访问Window结束
     * @param newInquiries new咨询
     * @param followUps 关注Ups
     * @param siteVisits 站点访问
     */
    public record InquiryTasks(Instant generatedAt, String timeZone, LocalDateTime visitWindowEnd,
                               TaskQueue newInquiries, TaskQueue followUps, TaskQueue siteVisits) { }

    /**
     * 咨询分页记录。
     *
     * @param content 内容
     * @param page 页码（从 0 开始）
     * @param size 每页条数
     * @param totalElements 总记录数
     * @param totalPages 总页数
     */
    public record InquiryPage(
            List<InquiryResponse> content,
            int page,
            int size,
            long totalElements,
            int totalPages
    ) {
    }
}
