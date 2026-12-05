package com.wedding.platform.operations.inquiry.application;

import com.wedding.platform.content.collection.persistence.repository.WorkCollectionRepository;
import com.wedding.platform.content.shared.*;
import com.wedding.platform.operations.inquiry.persistence.entity.*;
import com.wedding.platform.operations.inquiry.persistence.repository.*;
import com.wedding.platform.operations.inquiry.web.CustomerInquiryDtos.*;
import com.wedding.platform.operations.notification.application.UserNotificationService;
import com.wedding.platform.operations.notification.persistence.entity.*;
import com.wedding.platform.operations.site.application.ServiceCatalogService;
import com.wedding.platform.platform.audit.AuditLogService;
import com.wedding.platform.platform.web.ApiException;
import com.wedding.platform.system.account.persistence.entity.SystemUser;
import com.wedding.platform.system.account.persistence.repository.SystemUserRepository;
import org.springframework.data.domain.*;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.ObjectMapper;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Instant;
import java.util.*;

/** 客户咨询业务服务，处理客户咨询相关业务逻辑。 */
@Service
public class CustomerInquiryService {
    private final ConsultationLeadRepository leads;
    private final InquiryCustomerEventRepository events;
    private final SystemUserRepository users;
    private final WorkCollectionRepository collections;
    private final ServiceCatalogService catalog;
    private final ObjectMapper mapper;
    private final AuditLogService audit;
    private final UserNotificationService notifications;

    /**
     * 构造客户咨询服务。
     *
     * @param leads 线索
     * @param events 事件
     * @param users 系统用户仓储
     * @param collections 作品集仓储
     * @param catalog 服务目录服务
     * @param mapper 对象映射器
     * @param audit 审计日志服务
     * @param notifications 通知
     */
    public CustomerInquiryService(ConsultationLeadRepository leads, InquiryCustomerEventRepository events,
                                  SystemUserRepository users, WorkCollectionRepository collections,
                                  ServiceCatalogService catalog, ObjectMapper mapper, AuditLogService audit,
                                  UserNotificationService notifications) {
        this.leads=leads; this.events=events; this.users=users; this.collections=collections;
        this.catalog=catalog; this.mapper=mapper; this.audit=audit; this.notifications=notifications;
    }

    /**
     * 创建客户咨询。
     *
     * @param customerId 客户ID
     * @param request 请求参数
     * @param ip IP地址
     * @return 咨询
     */
    @Transactional
    public Inquiry create(Long customerId, Create request, String ip) {
        // Serialize only this customer's submissions; the unique index additionally protects duplicate keys.
        requireCustomer(users.lockById(customerId).orElse(null));
        var normalized = new Create(request.requestId(),request.serviceId(),request.contactName().trim(),
                request.contactPhone(),request.eventDate(),text(request.locationText()),text(request.requirements()),
                List.copyOf(request.referenceIds()));
        String hash=hash(mapper.writeValueAsString(normalized));
        var previous=leads.findByCustomerIdAndClientRequestId(customerId,request.requestId()).orElse(null);
        if(previous!=null) {
            if(!hash.equals(previous.getClientRequestHash())) throw error(HttpStatus.CONFLICT,"REQUEST_CONFLICT","该提交编号已用于其他需求，请重新提交");
            if(Boolean.TRUE.equals(previous.getDeleted())) throw notFound();
            return dto(previous,true);
        }
        if (request.eventDate()!=null && request.eventDate().isBefore(java.time.LocalDate.now(java.time.ZoneId.of("Asia/Shanghai"))))
            throw error(HttpStatus.BAD_REQUEST,"VALIDATION_ERROR","活动日期不能早于今天");
        var service=catalog.publicGroups().stream().flatMap(g->g.options().stream())
                .filter(item->item.id().equals(request.serviceId())).findFirst()
                .orElseThrow(()->error(HttpStatus.BAD_REQUEST,"SERVICE_UNAVAILABLE","所选服务已停用，请重新选择"));
        if(new HashSet<>(request.referenceIds()).size()!=request.referenceIds().size())
            throw error(HttpStatus.BAD_REQUEST,"INVALID_REFERENCES","参考作品不能重复");
        List<Reference> references=new ArrayList<>();
        for(Long id:request.referenceIds()) {
            var work=collections.findByIdAndDeletedFalse(id)
                    .filter(w->w.getVisibility()==ContentVisibility.PUBLIC && w.getPublishStatus()==PublishStatus.PUBLISHED
                            && w.getReviewStatus()==ReviewStatus.APPROVED)
                    .orElseThrow(()->error(HttpStatus.BAD_REQUEST,"REFERENCE_UNAVAILABLE","参考作品已下架或不可公开访问，请重新选择"));
            references.add(new Reference(work.getId(),work.getTitle()));
        }
        var lead=new ConsultationLead();
        lead.setReferenceCode("IQ"+UUID.randomUUID().toString().replace("-","").substring(0,30));
        lead.setCustomerId(customerId); lead.setClientRequestId(request.requestId()); lead.setClientRequestHash(hash);
        lead.setServiceId(service.id()); lead.setServiceLabel(service.label()); lead.setActivityType(service.value());
        lead.setName(normalized.contactName()); lead.setContact(normalized.contactPhone());
        lead.setWeddingDate(request.eventDate()); lead.setVenueAddress(normalized.locationText());
        lead.setCustomerRequirements(normalized.requirements());
        // Existing screens retain their original field; the full customer text is kept separately without truncation.
        lead.setServiceNeeds(service.label()); lead.setReferencesJson(mapper.writeValueAsString(references));
        lead.setSource("MINIAPP"); lead.setFollowStatus(InquiryFollowStatus.NEW);
        lead.setSiteVisitStatus(SiteVisitStatus.NOT_REQUESTED);
        lead.setCustomerMessage("已收到你的需求，待团队接待。你可以在这里查看后续进度。");
        leads.saveAndFlush(lead); addEvent(lead);
        notifications.notifyAdmins(null,UserNotificationType.CONSULTATION_NEW,"新的客户需求",
                "收到新的客户需求，编号为 "+lead.getReferenceCode()+"，请及时接待。",UserNotificationRelatedType.INQUIRY,lead.getId());
        audit.record(customerId,"CUSTOMER","INQUIRY","CREATE_CUSTOMER_INQUIRY","CONSULTATION_LEAD",lead.getId(),"客户提交需求",ip);
        return dto(lead,true);
    }

    /**
     * 分页查询客户咨询列表。
     *
     * @param customerId 客户ID
     * @param page 页码（从 0 开始）
     * @param size 每页条数
     * @return 咨询分页结果
     */
    @Transactional(readOnly=true)
    public InquiryPage list(Long customerId,int page,int size) {
        requireCustomer(users.findById(customerId).orElse(null));
        if(page<0 || size<1 || size>100) throw error(HttpStatus.BAD_REQUEST,"PAGE_INVALID","分页参数无效");
        var result=leads.findAllByCustomerIdAndDeletedFalse(customerId,PageRequest.of(page,size,Sort.by(Sort.Direction.DESC,"createdAt","id")));
        return new InquiryPage(result.getContent().stream().map(l->dto(l,false)).toList(),page,size,result.getTotalElements(),result.getTotalPages());
    }

    /**
     * 查询客户咨询详情。
     *
     * @param customerId 客户ID
     * @param id ID
     * @return 咨询
     */
    @Transactional(readOnly=true)
    public Inquiry detail(Long customerId,Long id) {
        requireCustomer(users.findById(customerId).orElse(null));
        return dto(leads.findByIdAndCustomerIdAndDeletedFalse(id,customerId).orElseThrow(CustomerInquiryService::notFound),true);
    }

    /**
     * 查询参考。
     *
     * @param lead 线索
     * @return 参考列表
     */
    public List<Reference> references(ConsultationLead lead) {
        return lead.getReferencesJson()==null ? List.of() : mapper.readValue(lead.getReferencesJson(),new TypeReference<List<Reference>>(){});
    }

    /** Only explicit customer-facing text is copied to the public event stream. */
    public void recordProgress(ConsultationLead lead, InquiryFollowStatus oldStatus, String oldMessage) {
        if(lead.getCustomerId()!=null && (oldStatus!=lead.getFollowStatus() || !Objects.equals(oldMessage,lead.getCustomerMessage()))) addEvent(lead);
    }

    /**
     * 查询状态消息。
     *
     * @param status 状态
     * @return 字符串结果
     */
    public static String statusMessage(InquiryFollowStatus status) {
        return switch(status) {
            case NEW -> "已收到你的需求，待团队接待。";
            case CONTACTED -> "团队已开始联系沟通你的需求。";
            case FOLLOWING -> "你的需求正在跟进中。";
            case COMPLETED -> "本次需求已结束，如有新的安排，欢迎再次提交需求。";
            case INVALID -> "本次需求已关闭，如需继续沟通，欢迎重新提交需求。";
        };
    }

    private void addEvent(ConsultationLead lead) {
        var event=new InquiryCustomerEvent(); event.setInquiryId(lead.getId()); event.setFollowStatus(lead.getFollowStatus());
        event.setMessage(lead.getCustomerMessage()==null ? statusMessage(lead.getFollowStatus()) : lead.getCustomerMessage());
        event.setCreatedAt(Instant.now()); events.save(event);
    }

    private Inquiry dto(ConsultationLead lead,boolean history) {
        return new Inquiry(lead.getId(),lead.getReferenceCode(),lead.getVersion(),lead.getServiceId(),lead.getServiceLabel(),
                lead.getName(),lead.getContact(),lead.getWeddingDate(),lead.getVenueAddress(),lead.getCustomerRequirements(),
                references(lead),lead.getFollowStatus(),lead.getCustomerMessage(),lead.getCreatedAt(),lead.getUpdatedAt(),
                history ? events.findAllByInquiryIdOrderByCreatedAtAscIdAsc(lead.getId()).stream()
                        .map(e->new History(e.getId(),e.getFollowStatus(),e.getMessage(),e.getCreatedAt())).toList() : List.of());
    }

    private void requireCustomer(SystemUser user) {
        if(user==null || Boolean.TRUE.equals(user.getDeleted()) || !"ACTIVE".equals(user.getAccountStatus()))
            throw error(HttpStatus.UNAUTHORIZED,"ACCOUNT_NOT_FOUND","账号不可用，请重新登录");
        if(!"CUSTOMER".equals(user.getAccountType())) throw error(HttpStatus.FORBIDDEN,"INQUIRY_ACCESS_DENIED","仅客户可访问自己的需求");
    }
    private static ApiException notFound(){return error(HttpStatus.NOT_FOUND,"INQUIRY_NOT_FOUND","需求不存在或不可访问");}
    private static ApiException error(HttpStatus status,String code,String message){return new ApiException(status,code,message);}
    private static String text(String value){return value==null ? "" : value.trim();}
    private static String hash(String value) {
        try{return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.UTF_8)));}
        catch(java.security.NoSuchAlgorithmException e){throw new IllegalStateException(e);}
    }
}
