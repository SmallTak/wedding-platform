package com.wedding.platform.operations.inquiry.application;

import com.wedding.platform.operations.inquiry.persistence.entity.ConsultationLead;
import com.wedding.platform.content.collection.persistence.repository.WorkCollectionRepository;
import com.wedding.platform.content.collection.persistence.repository.ContentCategoryRepository;
import com.wedding.platform.content.shared.ContentVisibility;
import com.wedding.platform.content.shared.PublishStatus;
import com.wedding.platform.content.shared.ReviewStatus;
import com.wedding.platform.operations.inquiry.persistence.entity.InquiryFollowStatus;
import com.wedding.platform.operations.inquiry.persistence.entity.InquiryActivityType;
import com.wedding.platform.operations.inquiry.persistence.entity.InquiryBudgetRange;
import com.wedding.platform.operations.inquiry.persistence.entity.SiteVisitStatus;
import com.wedding.platform.operations.inquiry.persistence.repository.ConsultationLeadRepository;
import com.wedding.platform.operations.notification.application.UserNotificationService;
import com.wedding.platform.operations.notification.persistence.entity.UserNotificationRelatedType;
import com.wedding.platform.operations.notification.persistence.entity.UserNotificationType;
import com.wedding.platform.operations.inquiry.web.InquiryDtos;
import com.wedding.platform.platform.audit.AuditLogService;
import com.wedding.platform.platform.web.ApiException;
import com.wedding.platform.system.account.persistence.entity.SystemUser;
import com.wedding.platform.system.account.persistence.repository.SystemUserRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.security.SecureRandom;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import com.wedding.platform.operations.inquiry.persistence.entity.InquiryTaskType;
import java.time.format.DateTimeFormatter;
import java.util.ArrayDeque;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.stream.Collectors;
import java.util.Deque;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;

/** Consultation线索业务服务，处理Consultation线索相关业务逻辑。 */
@Service
public class ConsultationLeadService {

    private static final int MAX_PAGE_SIZE = 100;
    private static final int MAX_SUBMISSIONS = 5;
    private static final long SUBMISSION_WINDOW_SECONDS = 3600;
    private static final DateTimeFormatter CODE_DATE = DateTimeFormatter.BASIC_ISO_DATE;

    private final WorkCollectionRepository collectionRepository;
    private final ContentCategoryRepository categoryRepository;
    private final CustomerInquiryService customerInquiries;
    private final com.wedding.platform.system.account.persistence.repository.PermissionRepository permissions;
    private final ConsultationLeadRepository leadRepository;
    private final SystemUserRepository userRepository;
    private final UserNotificationService notificationService;
    private final AuditLogService auditLogService;
    private final SecureRandom random = new SecureRandom();
    private final Map<String, Deque<Instant>> submissionBuckets = new ConcurrentHashMap<>();
    private final AtomicLong submissionCount = new AtomicLong();

    /**
     * 构造Consultation线索服务。
     *
     * @param leadRepository 线索仓储
     * @param userRepository 用户仓储
     * @param auditLogService 审计日志服务
     * @param notificationService 通知服务
     * @param collectionRepository 作品集仓储
     * @param categoryRepository 分类仓储
     * @param customerInquiries 客户咨询
     * @param permissions 权限
     */
    public ConsultationLeadService(
            ConsultationLeadRepository leadRepository,
            SystemUserRepository userRepository,
            AuditLogService auditLogService,
            UserNotificationService notificationService,
            WorkCollectionRepository collectionRepository,
            ContentCategoryRepository categoryRepository,
            CustomerInquiryService customerInquiries,
            com.wedding.platform.system.account.persistence.repository.PermissionRepository permissions
    ) {
        this.customerInquiries = customerInquiries;
        this.permissions = permissions;
        this.collectionRepository = collectionRepository;
        this.categoryRepository = categoryRepository;
        this.leadRepository = leadRepository;
        this.userRepository = userRepository;
        this.auditLogService = auditLogService;
        this.notificationService = notificationService;
    }

    /**
     * 查询选项。
     *
     * @return 咨询选项
     */
    public InquiryDtos.InquiryOptions options() {
        var groups = Arrays.stream(InquiryActivityType.values()).collect(Collectors.groupingBy(
                InquiryActivityType::group, LinkedHashMap::new, Collectors.toList()));
        return new InquiryDtos.InquiryOptions(
                groups.entrySet().stream().map(group -> new InquiryDtos.ActivityGroup(
                        group.getKey(), group.getValue().stream()
                        .map(type -> new InquiryDtos.Option(type.name(), type.label())).toList())).toList(),
                Arrays.stream(InquiryBudgetRange.values())
                        .map(range -> new InquiryDtos.Option(range.name(), range.label())).toList(),
                Arrays.stream(SiteVisitStatus.values())
                        .map(status -> new InquiryDtos.Option(status.name(), status.label())).toList()
        );
    }

    /**
     * 查询来源作品集。
     *
     * @param id ID
     * @return 来源作品集响应
     */
    @Transactional(readOnly = true)
    public InquiryDtos.SourceCollectionResponse sourceCollection(Long id) {
        return requireSourceCollection(id, HttpStatus.NOT_FOUND);
    }

    private InquiryDtos.SourceCollectionResponse requireSourceCollection(Long id, HttpStatus status) {
        var collection = collectionRepository.findByIdAndDeletedFalse(id)
                .filter(work -> work.getVisibility() == ContentVisibility.PUBLIC
                        && work.getPublishStatus() == PublishStatus.PUBLISHED
                        && work.getReviewStatus() == ReviewStatus.APPROVED)
                .orElseThrow(() -> new ApiException(status, "INQUIRY_SOURCE_UNAVAILABLE",
                        "The source collection is unavailable"));
        String categoryName = collection.getCategoryId() == null ? null
                : categoryRepository.findByIdAndDeletedFalse(collection.getCategoryId())
                .map(category -> category.getName()).orElse(null);
        return new InquiryDtos.SourceCollectionResponse(collection.getId(), collection.getTitle(), categoryName);
    }

    /**
     * 创建Consultation线索。
     *
     * @param request 创建咨询请求参数
     * @param clientIp 客户端IP
     * @return 咨询Receipt
     */
    @Transactional
    public InquiryDtos.InquiryReceipt create(
            InquiryDtos.CreateInquiryRequest request,
            String clientIp
    ) {
        if (StringUtils.hasText(request.website())) {
            return new InquiryDtos.InquiryReceipt("RECEIVED", Instant.now());
        }
        if (request.eventDate() != null && request.weddingDate() != null
                && !request.eventDate().equals(request.weddingDate())) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "INQUIRY_DATE_CONFLICT",
                    "Event date and wedding date must agree when both are provided");
        }
        if (request.preferredVisitDate() != null && !Boolean.TRUE.equals(request.siteVisitRequired())) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "SITE_VISIT_NOT_REQUESTED",
                    "A preferred visit date requires a site visit request");
        }
        var source = request.sourceCollectionId() == null ? null
                : requireSourceCollection(request.sourceCollectionId(), HttpStatus.BAD_REQUEST);
        enforceRateLimit(clientIp);
        ConsultationLead lead = new ConsultationLead();
        if (source != null) {
            lead.setSourceCollectionId(source.id());
            lead.setSourceCollectionTitle(source.title());
            lead.setSourceCategoryName(source.categoryName());
        }
        lead.setReferenceCode(generateReferenceCode());
        lead.setName(request.name().trim());
        lead.setContact(request.contact().trim());
        lead.setWeddingDate(request.eventDate() == null ? request.weddingDate() : request.eventDate());
        lead.setActivityType(request.activityType());
        lead.setServiceLabel(trimToNull(request.serviceLabel()));
        lead.setGuestCount(request.guestCount());
        lead.setBudgetRange(request.budgetRange());
        lead.setVenueAddress(trimToNull(request.venueAddress()));
        lead.setSiteVisitRequired(request.siteVisitRequired());
        lead.setPreferredVisitDate(request.preferredVisitDate());
        lead.setSiteVisitStatus(Boolean.TRUE.equals(request.siteVisitRequired())
                ? SiteVisitStatus.REQUESTED : SiteVisitStatus.NOT_REQUESTED);
        lead.setRegion(trimToNull(request.region()));
        lead.setServiceNeeds(request.serviceNeeds().trim());
        lead.setRemark(trimToNull(request.remark()));
        lead.setFollowStatus(InquiryFollowStatus.NEW);
        lead.setSource("WEBSITE");
        lead = leadRepository.save(lead);
        notificationService.notifyAdmins(
                null,
                UserNotificationType.CONSULTATION_NEW,
                "新的咨询线索",
                "收到新的官网咨询线索，编号为 " + lead.getReferenceCode() + "，请及时跟进。",
                UserNotificationRelatedType.INQUIRY,
                lead.getId()
        );
        auditLogService.record(
                null,
                null,
                "INQUIRY",
                "CREATE_INQUIRY",
                "CONSULTATION_LEAD",
                lead.getId(),
                "Website consultation submitted",
                clientIp
        );
        return new InquiryDtos.InquiryReceipt(lead.getReferenceCode(), lead.getCreatedAt());
    }

    /**
     * 分页查询Consultation线索列表。
     *
     * @param adminId 管理端ID
     * @param page 页码（从 0 开始）
     * @param size 每页条数
     * @param keyword 搜索关键词
     * @param followStatus 关注状态
     * @param activityType activity类型
     * @param siteVisitStatus 站点访问状态
     * @param eventDateFrom 事件日期来源
     * @param eventDateTo 事件日期目标
     * @param task 任务
     * @param mine 是否我的
     * @param overdue 布尔值
     * @return 咨询分页结果
     */
    @Transactional(readOnly = true)
    public InquiryDtos.InquiryPage list(
            Long adminId,
            int page,
            int size,
            String keyword,
            InquiryFollowStatus followStatus,
            InquiryActivityType activityType,
            SiteVisitStatus siteVisitStatus,
            LocalDate eventDateFrom,
            LocalDate eventDateTo,
            InquiryTaskType task,
            boolean mine,
            boolean overdue
    ) {
        requireAdmin(adminId);
        if (eventDateFrom != null && eventDateTo != null && eventDateFrom.isAfter(eventDateTo)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "INQUIRY_DATE_RANGE_INVALID",
                    "Event date range is invalid");
        }
        if (page < 0 || size < 1 || size > MAX_PAGE_SIZE) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "PAGE_INVALID",
                    "Page must be at least 0 and size must be between 1 and " + MAX_PAGE_SIZE);
        }
        String normalizedKeyword = trimToNull(keyword);
        Page<ConsultationLead> result = leadRepository.findLeads(
                followStatus,
                normalizedKeyword,
                activityType,
                siteVisitStatus,
                eventDateFrom,
                eventDateTo,
                InquiryFollowStatus.NEW,
                InquiryFollowStatus.FOLLOWING,
                task == null ? null : task.name(),
                visitWindowEnd(Instant.now()),
                mine ? adminId : null, overdue, Instant.now(),
                PageRequest.of(page, size)
        );
        return new InquiryDtos.InquiryPage(
                result.getContent().stream().map(this::toResponse).toList(),
                result.getNumber(),
                result.getSize(),
                result.getTotalElements(),
                result.getTotalPages()
        );
    }

    static LocalDateTime visitWindowEnd(Instant generatedAt) {
        return generatedAt.atZone(ZoneId.of("Asia/Shanghai")).toLocalDate().plusDays(7).atStartOfDay();
    }

    /**
     * 查询任务。
     *
     * @param adminId 管理端ID
     * @return 咨询任务
     */
    @Transactional(readOnly = true)
    public InquiryDtos.InquiryTasks tasks(Long adminId) {
        requireAdmin(adminId);
        Instant generatedAt = Instant.now();
        LocalDateTime end = visitWindowEnd(generatedAt);
        return new InquiryDtos.InquiryTasks(generatedAt, "Asia/Shanghai", end,
                taskQueue(InquiryTaskType.NEW, end), taskQueue(InquiryTaskType.FOLLOW_UP, end),
                taskQueue(InquiryTaskType.VISIT, end));
    }

    private InquiryDtos.TaskQueue taskQueue(InquiryTaskType task, LocalDateTime end) {
        Page<ConsultationLead> result = leadRepository.findLeads(null, null, null, null, null, null,
                InquiryFollowStatus.NEW, InquiryFollowStatus.FOLLOWING, task.name(), end, null, false, Instant.now(), PageRequest.of(0, 5));
        return new InquiryDtos.TaskQueue(result.getTotalElements(),
                result.getContent().stream().map(this::toResponse).toList());
    }

    /**
     * 查询Consultation线索详情。
     *
     * @param adminId 管理端ID
     * @param leadId 线索ID
     * @return 咨询响应
     */
    @Transactional(readOnly = true)
    public InquiryDtos.InquiryResponse detail(Long adminId, Long leadId) {
        requireAdmin(adminId);
        return toResponse(leadRepository.findByIdAndDeletedFalse(leadId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "INQUIRY_NOT_FOUND",
                        "Consultation lead was not found")));
    }

    /**
     * 更新Consultation线索。
     *
     * @param adminId 管理端ID
     * @param leadId 线索ID
     * @param request 更新咨询请求参数
     * @param ipAddress IP地址
     * @return 咨询响应
     */
    @Transactional
    public InquiryDtos.InquiryResponse update(
            Long adminId,
            Long leadId,
            InquiryDtos.UpdateInquiryRequest request,
            String ipAddress
    ) {
        SystemUser admin = requireAdmin(adminId);
        ConsultationLead lead = leadRepository.lockById(leadId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "INQUIRY_NOT_FOUND",
                        "Consultation lead was not found"));
        if (lead.getCustomerId() != null) throw new ApiException(HttpStatus.BAD_REQUEST,
                "INQUIRY_WORKFLOW_REQUIRED", "客户需求请使用接待流程更新负责人、计划和客户进度");
        if (!lead.getVersion().equals(request.version())) {
            throw new ApiException(HttpStatus.CONFLICT, "INQUIRY_VERSION_CONFLICT",
                    "The lead was updated by another user; reload it before saving");
        }
        lead.setFollowStatus(request.followStatus());
        lead.setFollowNote(trimToNull(request.followNote()));
        if (terminal(request.followStatus())) { lead.setNextFollowUpAt(null); lead.setNextAction(null); }
        lead = leadRepository.saveAndFlush(lead);
        auditLogService.record(
                adminId,
                admin.getAccountType(),
                "INQUIRY",
                "UPDATE_INQUIRY",
                "CONSULTATION_LEAD",
                leadId,
                request.followStatus().name(),
                ipAddress
        );
        return toResponse(lead);
    }

    /**
     * 更新站点访问。
     *
     * @param adminId 管理端ID
     * @param leadId 线索ID
     * @param request 更新站点访问请求参数
     * @param ipAddress IP地址
     * @return 咨询响应
     */
    @Transactional
    public InquiryDtos.InquiryResponse updateSiteVisit(
            Long adminId, Long leadId, InquiryDtos.UpdateSiteVisitRequest request, String ipAddress
    ) {
        SystemUser admin = requireAdmin(adminId);
        ConsultationLead lead = leadRepository.lockById(leadId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "INQUIRY_NOT_FOUND",
                        "Consultation lead was not found"));
        if (!lead.getVersion().equals(request.version())) {
            throw new ApiException(HttpStatus.CONFLICT, "INQUIRY_VERSION_CONFLICT",
                    "The lead was updated by another user; reload it before saving");
        }
        boolean arranged = request.status() == SiteVisitStatus.SCHEDULED
                || request.status() == SiteVisitStatus.COMPLETED;
        if (arranged && (request.scheduledAt() == null || !StringUtils.hasText(request.address())
                || !StringUtils.hasText(request.assignee()))) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "SITE_VISIT_DETAILS_REQUIRED",
                    "Scheduled and completed visits require time, address and assignee");
        }
        if ((request.status() == SiteVisitStatus.COMPLETED || request.status() == SiteVisitStatus.CANCELLED)
                && !StringUtils.hasText(request.note())) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "SITE_VISIT_NOTE_REQUIRED",
                    "Record the visit result or cancellation reason");
        }
        // Once a visit has been requested, retain its history through cancellation instead of erasing it.
        if (request.status() == SiteVisitStatus.NOT_REQUESTED
                && lead.getSiteVisitStatus() != SiteVisitStatus.NOT_REQUESTED) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "SITE_VISIT_STATUS_INVALID",
                    "Cancel an existing site visit instead of resetting it to not requested");
        }
        if (request.status() == SiteVisitStatus.NOT_REQUESTED
                && (request.scheduledAt() != null || StringUtils.hasText(request.address())
                || StringUtils.hasText(request.assignee()) || StringUtils.hasText(request.note()))) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "SITE_VISIT_STATUS_INVALID",
                    "A visit must be requested before recording its arrangements");
        }
        lead.setSiteVisitStatus(request.status());
        lead.setSiteVisitAt(request.scheduledAt());
        lead.setSiteVisitAddress(trimToNull(request.address()));
        lead.setSiteVisitAssignee(trimToNull(request.assignee()));
        lead.setSiteVisitNote(trimToNull(request.note()));
        lead = leadRepository.saveAndFlush(lead);
        auditLogService.record(adminId, admin.getAccountType(), "INQUIRY", "UPDATE_SITE_VISIT",
                "CONSULTATION_LEAD", leadId, request.status().name(), ipAddress);
        return toResponse(lead);
    }

    /**
     * Consultation线索相关操作。
     *
     * @param adminId 管理端ID
     * @return 列表
     */
    @Transactional(readOnly = true)
    public java.util.List<InquiryDtos.Assignee> assignees(Long adminId) {
        requireAdmin(adminId);
        return userRepository.findAllByAccountTypeAndDeletedFalseOrderByCreatedAtDesc("ADMIN").stream()
                .filter(this::canReceiveInquiry)
                .map(user -> new InquiryDtos.Assignee(user.getId(), user.getDisplayName())).toList();
    }

    private boolean canReceiveInquiry(SystemUser user) {
        return !Boolean.TRUE.equals(user.getDeleted()) && "ACTIVE".equals(user.getAccountStatus())
                && "ADMIN".equals(user.getAccountType())
                && user.getRoles().stream().anyMatch(role -> "ADMIN".equals(role.getCode()) && "ACTIVE".equals(role.getStatus()))
                && permissions.findResourcesByUserId(user.getId()).contains("/operations/inquiries");
    }

    /**
     * 查询工作流。
     *
     * @param adminId 管理端ID
     * @param leadId 线索ID
     * @param request 工作流请求参数
     * @param ip IP地址
     * @return 咨询响应
     */
    @Transactional
    public InquiryDtos.InquiryResponse workflow(Long adminId, Long leadId, InquiryDtos.WorkflowRequest request, String ip) {
        SystemUser admin = requireAdmin(adminId);
        ConsultationLead lead = leadRepository.lockById(leadId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "INQUIRY_NOT_FOUND", "Consultation lead was not found"));
        if (!lead.getVersion().equals(request.version())) throw new ApiException(HttpStatus.CONFLICT,
                "INQUIRY_VERSION_CONFLICT", "The lead was updated by another user; reload it before saving");
        if (request.assignedAdminId() != null && userRepository.findById(request.assignedAdminId())
                .filter(this::canReceiveInquiry).isEmpty()) throw new ApiException(HttpStatus.BAD_REQUEST,
                "INQUIRY_ASSIGNEE_UNAVAILABLE", "请选择启用且有咨询管理权限的负责人");
        String nextAction = trimToNull(request.nextAction());
        String message = trimToNull(request.customerMessage());
        boolean active = request.followStatus() == InquiryFollowStatus.CONTACTED || request.followStatus() == InquiryFollowStatus.FOLLOWING;
        if (active && (request.assignedAdminId() == null || nextAction == null || request.nextFollowUpAt() == null
                || !request.nextFollowUpAt().isAfter(Instant.now()))) throw new ApiException(HttpStatus.BAD_REQUEST,
                "INQUIRY_WORKFLOW_INVALID", "沟通中的需求请填写负责人、下一步与将来的跟进时间");
        if (!terminal(request.followStatus()) && request.nextFollowUpAt() != null
                && !request.nextFollowUpAt().isAfter(Instant.now())) throw new ApiException(HttpStatus.BAD_REQUEST,
                "INQUIRY_WORKFLOW_INVALID", "下次跟进时间应为将来的时间");
        if (request.followStatus() != InquiryFollowStatus.NEW && message == null) throw new ApiException(HttpStatus.BAD_REQUEST,
                "INQUIRY_CUSTOMER_MESSAGE_REQUIRED", "请填写给客户的进度或结束说明");
        InquiryFollowStatus oldStatus = lead.getFollowStatus();
        String oldMessage = lead.getCustomerMessage();
        lead.setAssignedAdminId(request.assignedAdminId()); lead.setFollowStatus(request.followStatus());
        lead.setFollowNote(trimToNull(request.followNote()));
        lead.setNextAction(terminal(request.followStatus()) ? null : nextAction);
        lead.setNextFollowUpAt(terminal(request.followStatus()) ? null : request.nextFollowUpAt());
        if (message != null) lead.setCustomerMessage(message);
        else if (oldStatus != request.followStatus()) lead.setCustomerMessage(CustomerInquiryService.statusMessage(request.followStatus()));
        leadRepository.saveAndFlush(lead);
        customerInquiries.recordProgress(lead, oldStatus, oldMessage);
        auditLogService.record(adminId, admin.getAccountType(), "INQUIRY", "UPDATE_INQUIRY_WORKFLOW",
                "CONSULTATION_LEAD", leadId, "更新负责人、跟进计划与客户进度：" + request.followStatus(), ip);
        return toResponse(lead);
    }

    private boolean terminal(InquiryFollowStatus status) {
        return status == InquiryFollowStatus.COMPLETED || status == InquiryFollowStatus.INVALID;
    }

    private InquiryDtos.InquiryResponse toResponse(ConsultationLead lead) {
        return new InquiryDtos.InquiryResponse(
                lead.getId(),
                lead.getReferenceCode(),
                lead.getName(),
                lead.getContact(),
                lead.getWeddingDate(),
                lead.getRegion(),
                lead.getCustomerRequirements() == null ? lead.getServiceNeeds() : lead.getCustomerRequirements(),
                lead.getRemark(),
                lead.getFollowStatus(),
                lead.getFollowNote(),
                lead.getAssignedAdminId(),
                lead.getSource(),
                lead.getCreatedAt(),
                lead.getUpdatedAt(),
                lead.getVersion(),
                lead.getWeddingDate(),
                lead.getActivityType(),
                lead.getGuestCount(),
                lead.getBudgetRange(),
                lead.getVenueAddress(),
                lead.getSiteVisitRequired(),
                lead.getPreferredVisitDate(),
                lead.getSiteVisitStatus(),
                lead.getSiteVisitAt(),
                lead.getSiteVisitAddress(),
                lead.getSiteVisitAssignee(),
                lead.getSiteVisitNote(),
                lead.getServiceLabel(),
                lead.getSourceCollectionId(),
                lead.getSourceCollectionTitle(),
                lead.getSourceCategoryName(),
                lead.getCustomerId(),
                lead.getServiceId(),
                customerInquiries.references(lead),
                lead.getNextFollowUpAt(),
                lead.getNextAction(),
                lead.getCustomerMessage(),
                lead.getAssignedAdminId() == null ? null : userRepository.findById(lead.getAssignedAdminId())
                        .map(SystemUser::getDisplayName).orElse(null)
        );
    }

    private void enforceRateLimit(String clientIp) {
        String bucketKey = clientIp == null || clientIp.isBlank() ? "unknown" : clientIp;
        Instant now = Instant.now();
        if ((submissionCount.incrementAndGet() & 255L) == 0) {
            cleanupExpiredBuckets(now);
        }
        submissionBuckets.compute(bucketKey, (ignored, current) -> {
            Deque<Instant> bucket = current == null ? new ArrayDeque<>() : current;
            pruneExpiredSubmissions(bucket, now);
            if (bucket.size() >= MAX_SUBMISSIONS) {
                throw new ApiException(HttpStatus.TOO_MANY_REQUESTS, "INQUIRY_RATE_LIMITED",
                        "Too many consultation requests; please try again later");
            }
            bucket.addLast(now);
            return bucket;
        });
    }

    private void cleanupExpiredBuckets(Instant now) {
        submissionBuckets.forEach((key, ignored) ->
                submissionBuckets.computeIfPresent(key, (bucketKey, bucket) -> {
                    pruneExpiredSubmissions(bucket, now);
                    return bucket.isEmpty() ? null : bucket;
                }));
    }

    private void pruneExpiredSubmissions(Deque<Instant> bucket, Instant now) {
        while (!bucket.isEmpty()
                && bucket.peekFirst().plusSeconds(SUBMISSION_WINDOW_SECONDS).isBefore(now)) {
            bucket.removeFirst();
        }
    }

    private String generateReferenceCode() {
        for (int attempt = 0; attempt < 10; attempt++) {
            String code = "INQ" + CODE_DATE.format(LocalDate.now(java.time.ZoneOffset.UTC))
                    + String.format("%06d", random.nextInt(1_000_000));
            if (!leadRepository.existsByReferenceCode(code)) {
                return code;
            }
        }
        throw new ApiException(HttpStatus.INTERNAL_SERVER_ERROR, "INQUIRY_CODE_UNAVAILABLE",
                "Could not allocate a consultation reference");
    }

    private SystemUser requireAdmin(Long adminId) {
        SystemUser admin = userRepository.findById(adminId)
                .filter(user -> !Boolean.TRUE.equals(user.getDeleted()))
                .filter(user -> "ACTIVE".equals(user.getAccountStatus()))
                .orElseThrow(() -> new ApiException(HttpStatus.UNAUTHORIZED, "ACCOUNT_NOT_FOUND",
                        "Account is not available"));
        if (!"ADMIN".equals(admin.getAccountType())) {
            throw new ApiException(HttpStatus.FORBIDDEN, "INQUIRY_ACCESS_DENIED",
                    "Only administrators can manage consultation leads");
        }
        return admin;
    }

    private String trimToNull(String value) {
        return StringUtils.hasText(value) ? value.trim() : null;
    }
}
