package com.wedding.platform.booking.application;

import com.wedding.platform.booking.payment.*;
import com.wedding.platform.booking.persistence.*;
import com.wedding.platform.booking.web.ReservationDtos.*;
import com.wedding.platform.content.collection.persistence.repository.WorkCollectionRepository;
import com.wedding.platform.content.shared.*;
import com.wedding.platform.operations.site.application.ServiceCatalogService;
import com.wedding.platform.platform.audit.AuditLogService;
import com.wedding.platform.platform.web.ApiException;
import com.wedding.platform.system.account.persistence.repository.SystemUserRepository;
import jakarta.persistence.criteria.Predicate;
import org.springframework.data.domain.*;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.annotation.Isolation;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.ObjectMapper;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.*;
import java.util.*;

/** 预约业务服务，处理预约相关业务逻辑。 */
@Service
public class ReservationService {
    private final ReservationOrderRepository orders;
    private final ReservationSettingsRepository settings;
    private final SystemUserRepository users;
    private final WechatIdentityRepository identities;
    private final WorkCollectionRepository collections;
    private final ServiceCatalogService catalog;
    private final PaymentGateway gateway;
    private final WechatProperties wechat;
    private final AuditLogService audit;
    private final ObjectMapper mapper;
    private final LinkedReservationPolicy linkedPolicy;
    /**
     * 构造预约服务。
     *
     * @param orders 预约订单仓储
     * @param settings 预约设置仓储
     * @param users 系统用户仓储
     * @param identities 微信身份仓储
     * @param collections 作品集仓储
     * @param catalog 服务目录服务
     * @param gateway 支付网关
     * @param wechat 微信配置属性
     * @param audit 审计日志服务
     * @param mapper 对象映射器
     * @param linkedPolicy 关联预约策略
     */
    public ReservationService(ReservationOrderRepository orders, ReservationSettingsRepository settings,
        SystemUserRepository users, WechatIdentityRepository identities, WorkCollectionRepository collections,
        ServiceCatalogService catalog, PaymentGateway gateway, WechatProperties wechat, AuditLogService audit, ObjectMapper mapper,
        LinkedReservationPolicy linkedPolicy) {
        this.orders=orders;this.settings=settings;this.users=users;this.identities=identities;this.collections=collections;
        this.catalog=catalog;this.gateway=gateway;this.wechat=wechat;this.audit=audit;this.mapper=mapper;
        this.linkedPolicy=linkedPolicy;
    }
    /**
     * 获取预约设置。
     *
     * @return 设置
     */
    @Transactional(readOnly=true)
    public Settings settings() {
        var s=config(); return new Settings(s.getVersion(),s.getEnabled(),s.getAmountFen(),s.getPaymentLabel(),s.getTerms(),gateway.ready());
    }
    /**
     * 查询管理端设置。
     *
     * @param admin 管理员用户ID
     * @return 设置
     */
    @Transactional(readOnly=true)
    public Settings adminSettings(Long admin) { requireUser(admin,"ADMIN");return settings(); }
    /**
     * 更新设置。
     *
     * @param admin 管理员用户ID
     * @param request 更新设置参数
     * @return 设置
     */
    @Transactional(isolation=Isolation.READ_COMMITTED)
    public Settings updateSettings(Long admin, UpdateSettings request) {
        requireUser(admin,"ADMIN");var s=config();version(s.getVersion(),request.version());
        if(request.enabled() && (request.amountFen()<=0 || request.terms().isBlank() || !gateway.ready()))
            throw error(HttpStatus.BAD_REQUEST,"RESERVATION_NOT_READY","启用收款前请配置金额、收款条款和微信支付凭据");
        s.setEnabled(request.enabled());s.setAmountFen(request.amountFen());s.setPaymentLabel(request.paymentLabel().trim());s.setTerms(request.terms().trim());
        settings.saveAndFlush(s);log(admin,"ADMIN","UPDATE_SETTINGS",1L,"更新预约收款设置");return settings();
    }
    /**
     * 创建预约。
     *
     * @param customer 客户
     * @param request 请求参数
     * @return 订单
     */
    @Transactional(isolation=Isolation.READ_COMMITTED)
    public Order create(Long customer, Create request) {
        requireUser(customer,"CUSTOMER");
        if(!Boolean.TRUE.equals(request.acceptedTerms())) throw error(HttpStatus.BAD_REQUEST,"TERMS_REQUIRED","请先确认收款条款");
        String hash=hash(mapper.writeValueAsString(request));
        var previous=orders.findByCustomerIdAndRequestId(customer,request.requestId()).orElse(null);
        if(previous!=null) {
            if(!previous.getRequestHash().equals(hash)) throw error(HttpStatus.CONFLICT,"REQUEST_CONFLICT","该提交编号已用于其他需求，请重新提交");
            return dto(previous);
        }
        var s=config(); requirePaymentEnabled();version(s.getVersion(),request.settingsVersion());
        openId(customer);
        var selected=catalog.publicGroups().stream().flatMap(group->group.options().stream())
            .filter(item->item.id().equals(request.serviceId())).findFirst()
            .orElseThrow(()->error(HttpStatus.BAD_REQUEST,"SERVICE_UNAVAILABLE","所选服务已停用，请重新选择"));
        if(new HashSet<>(request.referenceIds()).size()!=request.referenceIds().size())
            throw error(HttpStatus.BAD_REQUEST,"INVALID_REFERENCES","参考作品不能重复");
        List<Reference> references=new ArrayList<>();
        for(Long id:request.referenceIds()) {
            var work=collections.findByIdAndDeletedFalseAndPublishStatus(id,PublishStatus.PUBLISHED)
                .filter(item->item.getVisibility()==ContentVisibility.PUBLIC)
                .orElseThrow(()->error(HttpStatus.BAD_REQUEST,"REFERENCE_UNAVAILABLE","参考作品已下架或不可公开访问，请重新选择"));
            references.add(new Reference(work.getId(),work.getTitle()));
        }
        var o=new ReservationOrder();
        o.setOrderNo("B"+UUID.randomUUID().toString().replace("-","").substring(0,30));
        o.setCustomerId(customer);o.setRequestId(request.requestId());o.setRequestHash(hash);
        o.setServiceId(selected.id());o.setServiceLabel(selected.label());o.setContactName(request.contactName().trim());
        o.setContactPhone(request.contactPhone());o.setEventDate(request.eventDate());o.setLocationText(request.locationText().trim());
        o.setRequirements(request.requirements().trim());o.setReferencesJson(mapper.writeValueAsString(references));
        o.setAmountFen(s.getAmountFen());o.setPaymentLabel(s.getPaymentLabel());o.setTerms(s.getTerms());o.setSettingsVersion(s.getVersion());
        o.setStatus("PENDING_PAYMENT");o.setProgress("NEW");o.setProgressNote("");o.setPaymentStarted(false);
        o.setExpiresAt(Instant.now().plusSeconds(1800).truncatedTo(java.time.temporal.ChronoUnit.SECONDS));o.setCreatedBy(customer);o.setUpdatedBy(customer);
        orders.saveAndFlush(o);log(customer,"CUSTOMER","CREATE",o.getId(),"提交预约需求，已确认收款条款");return dto(o);
    }

    /** Internal command populated exclusively from an accepted, immutable lifecycle quote. */
    public record LinkedCreate(Long inquiryId, Long quoteId, String stage, String requestId,
        String serviceId, String serviceLabel, String contactName, String contactPhone,
        LocalDate eventDate, String locationText, String requirements, String referencesJson,
        int amountFen, String terms) { }

    /**
     * 创建关联预约。
     *
     * @param customer 客户
     * @param request 关联创建参数
     * @return 订单
     */
    @Transactional(isolation=Isolation.READ_COMMITTED)
    public Order createLinked(Long customer, LinkedCreate request) {
        requireUser(customer,"CUSTOMER");linkedPolicy.lock(request.inquiryId());
        String requestHash=hash("linked:"+request.inquiryId()+":"+request.quoteId()+":"+request.stage());
        var previous=orders.findByCustomerIdAndRequestId(customer,request.requestId()).orElse(null);
        if(previous!=null) {
            if(!requestHash.equals(previous.getRequestHash()))
                throw error(HttpStatus.CONFLICT,"REQUEST_CONFLICT","该提交编号已用于其他款项，请刷新后重试");
            return dto(previous);
        }
        requirePaymentEnabled();openId(customer);
        if(request.inquiryId()==null || request.quoteId()==null || !Set.of("BOOKING","BALANCE").contains(request.stage())
                || request.amountFen()<=0 || request.amountFen()>100000000 || request.terms()==null || request.terms().isBlank())
            throw error(HttpStatus.BAD_REQUEST,"LINKED_PAYMENT_INVALID","关联款项的金额或报价无效");
        var o=new ReservationOrder();
        o.setOrderNo("B"+UUID.randomUUID().toString().replace("-","").substring(0,30));
        o.setCustomerId(customer);o.setInquiryId(request.inquiryId());o.setQuoteId(request.quoteId());o.setPaymentStage(request.stage());
        o.setRequestId(request.requestId());o.setRequestHash(requestHash);
        o.setServiceId(request.serviceId());o.setServiceLabel(request.serviceLabel());
        o.setContactName(request.contactName());o.setContactPhone(request.contactPhone());
        o.setEventDate(request.eventDate());o.setLocationText(request.locationText());
        o.setRequirements(request.requirements()==null?"":request.requirements());
        o.setReferencesJson(request.referencesJson()==null?"[]":request.referencesJson());
        o.setAmountFen(request.amountFen());o.setPaymentLabel("BOOKING".equals(request.stage())?"预约款":"尾款");
        o.setTerms(request.terms());o.setSettingsVersion(config().getVersion());
        o.setStatus("PENDING_PAYMENT");o.setProgress("NEW");o.setProgressNote("");o.setPaymentStarted(false);
        o.setExpiresAt(Instant.now().plusSeconds(1800).truncatedTo(java.time.temporal.ChronoUnit.SECONDS));
        o.setCreatedBy(customer);o.setUpdatedBy(customer);
        linkedPolicy.assertPayable(o);
        // The lifecycle lock serializes all attempts, including attempts with different request ids.
        for(var existing:orders.findByInquiryIdAndDeletedFalseOrderByCreatedAtAscIdAsc(request.inquiryId())) {
            if(!request.stage().equals(existing.getPaymentStage()) || "CLOSED".equals(existing.getStatus())) continue;
            if("REFUNDED".equals(existing.getStatus()) && !Objects.equals(existing.getQuoteId(),request.quoteId())) continue;
            if("PENDING_PAYMENT".equals(existing.getStatus())) {
                if(!Objects.equals(existing.getQuoteId(),request.quoteId()))
                    throw error(HttpStatus.CONFLICT,"PAYMENT_QUOTE_CONFLICT","旧方案仍有待付款订单，请先处理");
                if(!existing.getExpiresAt().isAfter(Instant.now().plusSeconds(60))) reconcile(existing);
                if("PENDING_PAYMENT".equals(existing.getStatus())) return dto(existing);
                if("CLOSED".equals(existing.getStatus())) continue;
            }
            throw error(HttpStatus.CONFLICT,"PAYMENT_STAGE_EXISTS","该阶段已产生款项，请先查看付款或退款记录");
        }
        orders.saveAndFlush(o);log(customer,"CUSTOMER","CREATE_LINKED",o.getId(),"创建已确认方案的"+o.getPaymentLabel());
        return dto(o);
    }

    /** Internal lifecycle read. Public access is checked by the caller's customer/admin controller. */
    @Transactional(readOnly=true)
    public List<Order> linkedOrders(Long inquiryId) {
        return orders.findByInquiryIdAndDeletedFalseOrderByCreatedAtAscIdAsc(inquiryId).stream().map(this::dto).toList();
    }

    /** Close remotely before allowing a revision, cancellation or date change to invalidate its quote. */
    @Transactional(isolation=Isolation.READ_COMMITTED)
    public List<Order> closeLinkedPending(Long inquiryId) {
        linkedPolicy.lock(inquiryId);
        for(var o:orders.findByInquiryIdAndDeletedFalseOrderByCreatedAtAscIdAsc(inquiryId)) {
            if(!"PENDING_PAYMENT".equals(o.getStatus())) continue;
            if(!gateway.ready()) throw error(HttpStatus.SERVICE_UNAVAILABLE,"PAYMENT_UNAVAILABLE","暂时无法确认支付状态，请稍后重试");
            var payment=gateway.query(o.getOrderNo());
            if("SUCCESS".equals(payment.state())) applyPayment(o,payment);
            else {
                if(!Set.of("CLOSED","REVOKED").contains(payment.state())) gateway.close(o.getOrderNo());
                o.setStatus("CLOSED");
                log(null,"SYSTEM","CLOSE_LINKED",o.getId(),"需求业务变更，已关闭未支付款项");
            }
            orders.saveAndFlush(o);
        }
        return linkedOrders(inquiryId);
    }

    /**
     * 发起预约支付。
     *
     * @param customer 客户
     * @param no 编号
     * @return 键值映射结果
     */
    @Transactional(isolation=Isolation.READ_COMMITTED)
    public Map<String,String> payment(Long customer,String no) {
        requireUser(customer,"CUSTOMER");var o=owned(customer,no);requirePaymentEnabled();
        if(o.getInquiryId()!=null) linkedPolicy.assertPayable(o);
        if(!"PENDING_PAYMENT".equals(o.getStatus()) || !o.getExpiresAt().isAfter(Instant.now().plusSeconds(60)))
            throw error(HttpStatus.CONFLICT,"ORDER_NOT_PAYABLE","订单已支付、关闭或超时，请刷新订单");
        // Mark before invoking WeChat; sync queries by the stable order number even if the response is lost.
        o.setPaymentStarted(true);orders.saveAndFlush(o);
        return gateway.prepay(o.getOrderNo(),o.getServiceLabel()+"·"+o.getPaymentLabel(),o.getAmountFen(),openId(customer),o.getExpiresAt());
    }
    /**
     * 分页查询预约列表。
     *
     * @param user 用户
     * @param admin 是否管理端
     * @param page 页码（从 0 开始）
     * @param size 每页条数
     * @param status 状态
     * @return 订单分页结果
     */
    @Transactional(readOnly=true)
    public OrderPage list(Long user,boolean admin,int page,int size,String status) {
        requireUser(user,admin?"ADMIN":"CUSTOMER");
        if(page<0 || size<1 || size>50) throw error(HttpStatus.BAD_REQUEST,"INVALID_PAGE","分页参数无效");
        var result=orders.findAll((root,q,b)->{
            List<Predicate> predicates=new ArrayList<>();predicates.add(b.isFalse(root.get("deleted")));
            if(!admin) predicates.add(b.equal(root.get("customerId"),user));
            if(status!=null && !status.isBlank()) predicates.add(b.equal(root.get("status"),status));
            return b.and(predicates.toArray(Predicate[]::new));
        },PageRequest.of(page,size,Sort.by(Sort.Direction.DESC,"createdAt","id")));
        return new OrderPage(result.getContent().stream().map(this::dto).toList(),page,size,result.getTotalElements(),result.getTotalPages());
    }
    /**
     * 查询预约提交记录。
     *
     * @param customer 客户
     * @param requestId 请求ID
     * @return 订单
     */
    @Transactional(readOnly=true)
    public Order submission(Long customer,String requestId) {
        requireUser(customer,"CUSTOMER");
        var existing=orders.findByCustomerIdAndRequestId(customer,requestId)
                .filter(order->!Boolean.TRUE.equals(order.getDeleted()))
                .orElseThrow(()->error(HttpStatus.NOT_FOUND,"RESERVATION_NOT_FOUND","预约不存在或不可访问"));
        return dto(existing);
    }

    /**
     * 查询预约详情。
     *
     * @param user 用户
     * @param admin 是否管理端
     * @param no 编号
     * @return 订单
     */
    @Transactional(isolation=Isolation.READ_COMMITTED)
    public Order detail(Long user,boolean admin,String no) {
        requireUser(user,admin?"ADMIN":"CUSTOMER");return dto(admin?order(no):owned(user,no));
    }
    /**
     * 同步预约。
     *
     * @param user 用户
     * @param admin 是否管理端
     * @param no 编号
     * @return 订单
     */
    @Transactional(isolation=Isolation.READ_COMMITTED)
    public Order sync(Long user,boolean admin,String no) {
        requireUser(user,admin?"ADMIN":"CUSTOMER");var o=admin?order(no):owned(user,no);reconcile(o);return dto(o);
    }
    /**
     * 对账预约。
     *
     * @param no 编号
     */
    @Transactional(isolation=Isolation.READ_COMMITTED)
    public void reconcile(String no) { reconcile(order(no)); }
    /**
     * 标记对账尝试。
     *
     * @param no 编号
     */
    @Transactional(isolation=Isolation.READ_COMMITTED)
    public void markReconciliationAttempt(String no) {
        // Commit the queue rotation separately so a permanently failing order cannot starve later orders.
        var o=order(no);o.setUpdatedAt(Instant.now());orders.saveAndFlush(o);
    }
    private void reconcile(ReservationOrder o) {
        if("PENDING_PAYMENT".equals(o.getStatus())) {
            if(gateway.ready()) {
                // Always query. A previous prepay request may have succeeded remotely before a local rollback.
                var p=gateway.query(o.getOrderNo());
                if("SUCCESS".equals(p.state())) applyPayment(o,p);
                else if(Set.of("CLOSED","REVOKED").contains(p.state())) o.setStatus("CLOSED");
                else if(!o.getExpiresAt().isAfter(Instant.now())) { gateway.close(o.getOrderNo());o.setStatus("CLOSED"); }
            }
        } else if(Set.of("REFUNDING","REFUND_EXCEPTION").contains(o.getStatus()) && gateway.ready()) {
            var r=gateway.queryRefund(o.getRefundNo());
            if("NOT_FOUND".equals(r.state())) r=gateway.refund(o.getOrderNo(),o.getRefundNo(),o.getAmountFen(),o.getAmountFen(),o.getRefundReviewNote());
            applyRefund(o,r);
        }
        o.setUpdatedAt(Instant.now());orders.saveAndFlush(o);
    }
    /**
     * 取消预约。
     *
     * @param customer 客户
     * @param no 编号
     * @return 订单
     */
    @Transactional(isolation=Isolation.READ_COMMITTED)
    public Order cancel(Long customer,String no) {
        requireUser(customer,"CUSTOMER");var o=owned(customer,no);
        if("CLOSED".equals(o.getStatus())) return dto(o);
        if(!"PENDING_PAYMENT".equals(o.getStatus())) throw error(HttpStatus.CONFLICT,"ORDER_ALREADY_PAID","已支付订单请申请退款");
        if(!gateway.ready()) throw error(HttpStatus.SERVICE_UNAVAILABLE,"PAYMENT_UNAVAILABLE","暂时无法确认支付状态，请稍后重试");
        var p=gateway.query(no);
        if("SUCCESS".equals(p.state())) { applyPayment(o,p);orders.saveAndFlush(o);return dto(o); }
        gateway.close(no);o.setStatus("CLOSED");orders.saveAndFlush(o);log(customer,"CUSTOMER","CANCEL",o.getId(),"关闭未支付预约");return dto(o);
    }
    /**
     * 申请退款。
     *
     * @param customer 客户
     * @param no 编号
     * @param reason 原因说明
     * @return 订单
     */
    @Transactional(isolation=Isolation.READ_COMMITTED)
    public Order requestRefund(Long customer,String no,String reason) {
        requireUser(customer,"CUSTOMER");var o=owned(customer,no);
        if("REFUND_REQUESTED".equals(o.getStatus())) return dto(o);
        if(!"PAID".equals(o.getStatus())) throw error(HttpStatus.CONFLICT,"REFUND_NOT_AVAILABLE","当前订单不可申请退款");
        o.setStatus("REFUND_REQUESTED");o.setRefundReason(reason.trim());o.setRefundReviewNote(null);
        orders.saveAndFlush(o);log(customer,"CUSTOMER","REQUEST_REFUND",o.getId(),reason.trim());return dto(o);
    }
    /**
     * 审核退款。
     *
     * @param admin 管理员用户ID
     * @param no 编号
     * @param request 请求参数
     * @return 订单
     */
    @Transactional(isolation=Isolation.READ_COMMITTED)
    public Order reviewRefund(Long admin,String no,Review request) {
        requireUser(admin,"ADMIN");var o=order(no);version(o.getVersion(),request.version());
        if(!"REFUND_REQUESTED".equals(o.getStatus())) throw error(HttpStatus.CONFLICT,"INVALID_ORDER_STATE","退款申请已处理，请刷新");
        o.setRefundReviewNote(request.reason().trim());o.setUpdatedBy(admin);
        if(request.approve()) { o.setStatus("REFUNDING");o.setRefundNo("R"+o.getOrderNo()); }
        else o.setStatus("PAID");
        orders.saveAndFlush(o);log(admin,"ADMIN",request.approve()?"APPROVE_REFUND":"REJECT_REFUND",o.getId(),request.reason().trim());
        // Refund intent commits before the reconciler calls WeChat, with a stable refund number for retries.
        return dto(o);
    }
    /**
     * 更新预约进度。
     *
     * @param admin 管理员用户ID
     * @param no 编号
     * @param request 请求参数
     * @return 订单
     */
    @Transactional(isolation=Isolation.READ_COMMITTED)
    public Order progress(Long admin,String no,Progress request) {
        requireUser(admin,"ADMIN");var o=order(no);version(o.getVersion(),request.version());
        if(o.getInquiryId()!=null) throw error(HttpStatus.CONFLICT,"LIFECYCLE_PROGRESS_REQUIRED","关联需求的服务进度请在业务进度中更新");
        if(!"PAID".equals(o.getStatus())) throw error(HttpStatus.CONFLICT,"INVALID_ORDER_STATE","仅已支付预约可以更新服务进度");
        o.setProgress(request.progress());o.setProgressNote(request.note().trim());o.setUpdatedBy(admin);orders.saveAndFlush(o);
        log(admin,"ADMIN","UPDATE_PROGRESS",o.getId(),request.progress()+": "+request.note());return dto(o);
    }
    /**
     * 接收支付。
     *
     * @param p 支付
     */
    @Transactional(isolation=Isolation.READ_COMMITTED)
    public void receivePayment(PaymentGateway.Payment p) {
        if(!"SUCCESS".equals(p.state())) throw error(HttpStatus.BAD_REQUEST,"INVALID_PAYMENT_STATE","支付通知状态无效");
        var o=order(p.orderNo());applyPayment(o,p);orders.saveAndFlush(o);
    }
    private void applyPayment(ReservationOrder o,PaymentGateway.Payment p) {
        if(!Objects.equals(o.getOrderNo(),p.orderNo()) || !Objects.equals(o.getAmountFen(),p.amountFen()) || !"CNY".equals(p.currency())
            || !wechat.getAppId().equals(p.appId()) || !wechat.getMerchantId().equals(p.merchantId())
            || !openId(o.getCustomerId()).equals(p.openId()) || p.transactionId()==null || p.paidAt()==null)
            throw error(HttpStatus.BAD_REQUEST,"PAYMENT_MISMATCH","支付通知与订单不匹配");
        if(o.getTransactionId()!=null) {
            if(!o.getTransactionId().equals(p.transactionId())) throw error(HttpStatus.CONFLICT,"PAYMENT_MISMATCH","支付交易号不匹配");
            return; // Duplicate notifications must never regress a refund or service state.
        }
        o.setTransactionId(p.transactionId());o.setPaidAt(p.paidAt());o.setStatus("PAID");
        log(null,"SYSTEM","PAYMENT_CONFIRMED",o.getId(),"微信支付确认到账");
    }
    /**
     * 接收退款。
     *
     * @param r 退款
     */
    @Transactional(isolation=Isolation.READ_COMMITTED)
    public void receiveRefund(PaymentGateway.Refund r) {var o=order(r.orderNo());applyRefund(o,r);orders.saveAndFlush(o);}
    private void applyRefund(ReservationOrder o,PaymentGateway.Refund r) {
        if(!Objects.equals(o.getOrderNo(),r.orderNo()) || !Objects.equals(o.getRefundNo(),r.refundNo())
            || !Objects.equals(o.getAmountFen(),r.amountFen()) || !Objects.equals(o.getAmountFen(),r.totalFen())
            || !"CNY".equals(r.currency()) || !wechat.getMerchantId().equals(r.merchantId()))
            throw error(HttpStatus.BAD_REQUEST,"REFUND_MISMATCH","退款通知与订单不匹配");
        if("REFUNDED".equals(o.getStatus())) return;
        if(!Set.of("REFUNDING","REFUND_EXCEPTION").contains(o.getStatus())) throw error(HttpStatus.CONFLICT,"INVALID_ORDER_STATE","订单未进入退款处理");
        if("SUCCESS".equals(r.state())) {
            o.setStatus("REFUNDED");o.setRefundedAt(Instant.now());log(null,"SYSTEM","REFUND_CONFIRMED",o.getId(),"微信退款确认成功");
        } else if(Set.of("CLOSED","ABNORMAL").contains(r.state()) && !"REFUND_EXCEPTION".equals(o.getStatus())) {
            o.setStatus("REFUND_EXCEPTION");log(null,"SYSTEM","REFUND_EXCEPTION",o.getId(),"微信退款异常，需要商户平台核查");
        }
    }
    private ReservationSettings config() {return settings.findById(1L).orElseThrow();}
    private void requirePaymentEnabled() {
        if(!config().getEnabled() || !gateway.ready()) throw error(HttpStatus.SERVICE_UNAVAILABLE,"PAYMENT_UNAVAILABLE","预约收款暂未开放");
    }
    private ReservationOrder order(String no) {
        // Read only the immutable association so a managed entity is not cached before waiting for its lock.
        orders.inquiryIdByOrderNo(no).ifPresent(linkedPolicy::lock);
        return orders.lockByOrderNo(no).orElseThrow(()->error(HttpStatus.NOT_FOUND,"ORDER_NOT_FOUND","预约订单不存在"));
    }
    private ReservationOrder owned(Long user,String no) {
        var o=order(no);if(!o.getCustomerId().equals(user)) throw error(HttpStatus.NOT_FOUND,"ORDER_NOT_FOUND","预约订单不存在");return o;
    }
    private String openId(Long user) {
        return identities.findByAppIdAndUserId(wechat.getAppId(),user).map(WechatIdentity::getOpenId)
            .orElseThrow(()->error(HttpStatus.CONFLICT,"WECHAT_IDENTITY_REQUIRED","请使用微信登录后支付"));
    }
    private void requireUser(Long id,String type) {
        var u=users.findById(id).filter(v->!Boolean.TRUE.equals(v.getDeleted()) && "ACTIVE".equals(v.getAccountStatus()))
            .orElseThrow(()->error(HttpStatus.UNAUTHORIZED,"ACCOUNT_DISABLED","账号不可用"));
        if(!type.equals(u.getAccountType())) throw error(HttpStatus.FORBIDDEN,"RESERVATION_ACCESS_DENIED","无权操作预约订单");
    }
    private Order dto(ReservationOrder o) {
        return new Order(o.getOrderNo(),o.getVersion(),o.getServiceId(),o.getServiceLabel(),o.getContactName(),o.getContactPhone(),
            o.getEventDate(),o.getLocationText(),o.getRequirements(),mapper.readValue(o.getReferencesJson(),new TypeReference<List<Reference>>(){}),
            o.getAmountFen(),o.getPaymentLabel(),o.getTerms(),o.getStatus(),o.getProgress(),o.getProgressNote(),o.getRefundReason(),
            o.getRefundReviewNote(),o.getExpiresAt(),o.getPaidAt(),o.getRefundedAt(),o.getCreatedAt(),
            o.getInquiryId(),o.getQuoteId(),o.getPaymentStage());
    }
    private void version(Long actual,Long requested) {if(!actual.equals(requested)) throw error(HttpStatus.CONFLICT,"VERSION_CONFLICT","内容已更新，请刷新后重新确认");}
    private void log(Long id,String type,String action,Long business,String reason) {audit.record(id,type,"RESERVATION",action,"RESERVATION_ORDER",business,reason == null ? null : reason.substring(0,Math.min(reason.length(),500)),null);}
    private ApiException error(HttpStatus status,String code,String message) {return new ApiException(status,code,message);}
    private String hash(String value) {
        try {return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.UTF_8)));}
        catch(java.security.NoSuchAlgorithmException e) {throw new IllegalStateException(e);}
    }
}
