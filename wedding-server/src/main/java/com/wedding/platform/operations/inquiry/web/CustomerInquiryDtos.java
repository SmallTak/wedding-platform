package com.wedding.platform.operations.inquiry.web;

import com.wedding.platform.operations.inquiry.persistence.entity.InquiryFollowStatus;
import jakarta.validation.constraints.*;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

/** 客户咨询数据传输对象定义，包含客户咨询接口的请求与响应结构。 */
public final class CustomerInquiryDtos {
    private CustomerInquiryDtos() { }
    /**
     * 创建记录。
     *
     * @param requestId 请求ID
     * @param serviceId 服务ID
     * @param contactName 联系人姓名
     * @param contactPhone 联系人电话
     * @param eventDate 活动日期
     * @param locationText 地点文本
     * @param requirements 需求
     * @param referenceIds 参考ID列表
     */
    public record Create(
            @NotBlank @Pattern(regexp="[a-zA-Z0-9_-]{16,64}") String requestId,
            @NotBlank @Pattern(regexp="[a-zA-Z0-9_-]{1,64}") String serviceId,
            @NotBlank @Size(max=100) String contactName,
            @NotBlank @Pattern(regexp="1[0-9]{10}") String contactPhone,
            LocalDate eventDate,
            @Size(max=300) String locationText,
            @Size(max=4000) String requirements,
            @NotNull @Size(max=12) List<@NotNull @Positive Long> referenceIds
    ) { }
    /**
     * 参考记录。
     *
     * @param id ID
     * @param title 标题
     */
    public record Reference(Long id, String title) { }
    /**
     * History记录。
     *
     * @param id ID
     * @param followStatus 关注状态
     * @param message 消息
     * @param createdAt 创建时间
     */
    public record History(Long id, InquiryFollowStatus followStatus, String message, Instant createdAt) { }
    /**
     * 咨询记录。
     *
     * @param id ID
     * @param referenceCode 参考编码
     * @param version 版本号
     * @param serviceId 服务ID
     * @param serviceLabel 服务标签
     * @param contactName 联系人姓名
     * @param contactPhone 联系人电话
     * @param eventDate 活动日期
     * @param locationText 地点文本
     * @param requirements 需求
     * @param references 参考
     * @param followStatus 关注状态
     * @param customerMessage 客户消息
     * @param createdAt 创建时间
     * @param updatedAt 更新时间
     * @param history 列表
     */
    public record Inquiry(Long id, String referenceCode, Long version, String serviceId, String serviceLabel,
                          String contactName, String contactPhone, LocalDate eventDate, String locationText,
                          String requirements, List<Reference> references, InquiryFollowStatus followStatus,
                          String customerMessage, Instant createdAt, Instant updatedAt, List<History> history) { }
    /**
     * 咨询分页记录。
     *
     * @param content 内容
     * @param page 页码（从 0 开始）
     * @param size 每页条数
     * @param totalElements 总记录数
     * @param totalPages 总页数
     */
    public record InquiryPage(List<Inquiry> content, int page, int size, long totalElements, int totalPages) { }
}
