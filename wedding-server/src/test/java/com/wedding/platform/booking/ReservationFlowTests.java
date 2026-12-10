package com.wedding.platform.booking;
import com.wedding.platform.booking.application.*;
import com.wedding.platform.booking.payment.*;
import com.wedding.platform.booking.persistence.*;
import com.wedding.platform.booking.web.ReservationDtos.*;
import com.wedding.platform.operations.site.application.ServiceCatalogService;
import com.wedding.platform.platform.security.JwtService;
import com.wedding.platform.system.account.persistence.entity.*;
import com.wedding.platform.system.account.persistence.repository.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.ObjectMapper;
import java.time.*;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;
@SpringBootTest(properties={"app.wechat.app-id=wx-test","app.wechat.merchant-id=merchant-test","app.wechat.reconcile-delay-ms=3600000"})
@AutoConfigureMockMvc @ActiveProfiles("test") @Transactional
class ReservationFlowTests {
    @Autowired MockMvc mvc;
    @Autowired ObjectMapper mapper;
    @Autowired ReservationService service;
    @Autowired ReservationSettingsRepository settings;
    @Autowired ReservationOrderRepository orders;
    @Autowired SystemUserRepository users;
    @Autowired SystemRoleRepository roles;
    @Autowired WechatIdentityRepository identities;
    @Autowired ServiceCatalogService catalog;
    @Autowired com.wedding.platform.content.collection.persistence.repository.WorkCollectionRepository collections;
    @Autowired com.wedding.platform.content.collection.persistence.repository.ContentCategoryRepository categories;
    @Autowired JwtService jwt;
    @MockitoBean PaymentGateway gateway;
    @MockitoBean WechatLoginClient loginClient;
    @MockitoBean com.wedding.platform.operations.inquiry.lifecycle.LifecyclePaymentPolicy linkedPolicy;
    Long admin,customer,other,creator;
    String adminToken,customerToken,otherToken,creatorToken,serviceId;
    @BeforeEach void setup() {
        when(gateway.ready()).thenReturn(true);
        admin=user("ADMIN");customer=user("CUSTOMER");other=user("CUSTOMER");creator=user("CREATOR");
        adminToken=token(admin,List.of("/operations/reservations"));customerToken=token(customer,List.of());otherToken=token(other,List.of());creatorToken=token(creator,List.of("/operations/reservations"));
        identity(customer,"openid-"+customer);identity(other,"openid-"+other);
        serviceId=catalog.publicGroups().get(0).options().get(0).id();
        var s=service.settings();service.updateSettings(admin,new UpdateSettings(s.version(),true,10000,"预约款","测试条款：抵扣后续费用，退改按约定办理；日期待确认。"));
        when(gateway.prepay(anyString(),anyString(),anyInt(),anyString(),any())).thenReturn(Map.of("timeStamp","123","nonceStr","nonce","package","prepay_id=test","signType","RSA","paySign","test"));
        when(gateway.query(anyString())).thenAnswer(i->new PaymentGateway.Payment(i.getArgument(0),null,"NOTPAY",0,"CNY",null,null,null,null));
    }
    @Test void submissionLookupIsOwnedReadOnlyAndNeverCreatesAnOrder() throws Exception {
        Create request=request();var order=create(request);long before=orders.count();
        String path="/api/customer/reservations/submissions/"+request.requestId();
        mvc.perform(get(path).header("Authorization",customerToken)).andExpect(status().isOk())
                .andExpect(jsonPath("$.orderNo").value(order.orderNo()));
        mvc.perform(get(path).header("Authorization",otherToken)).andExpect(status().isNotFound());
        mvc.perform(get(path)).andExpect(status().isUnauthorized());
        mvc.perform(get(path).header("Authorization",creatorToken)).andExpect(status().isForbidden());
        mvc.perform(get("/api/customer/reservations/submissions/unknown-request-id").header("Authorization",customerToken))
                .andExpect(status().isNotFound());
        assertEquals(before,orders.count());verify(gateway,never()).prepay(anyString(),anyString(),anyInt(),anyString(),any());
    }

    @Test void settingsRequireAdminPermissionAndReadiness() throws Exception {
        mvc.perform(get("/api/admin/reservation-settings")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/admin/reservation-settings").header("Authorization",creatorToken)).andExpect(status().isForbidden());
        mvc.perform(get("/api/admin/reservation-settings").header("Authorization",token(admin,List.of()))).andExpect(status().isForbidden());
        var s=service.settings();when(gateway.ready()).thenReturn(false);
        mvc.perform(put("/api/admin/reservation-settings").header("Authorization",adminToken).contentType(MediaType.APPLICATION_JSON)
            .content(mapper.writeValueAsString(new UpdateSettings(s.version(),true,10000,"预约款","条款"))))
            .andExpect(status().isBadRequest());
        assertTrue(service.settings().enabled());
        mvc.perform(post("/api/customer/reservations").header("Authorization",customerToken).contentType(MediaType.APPLICATION_JSON).content(mapper.writeValueAsString(request())))
            .andExpect(status().isServiceUnavailable());
    }
    @Test void orderOwnsServerPriceAndTermsSnapshotAndDeduplicatesRetries() throws Exception {
        Create request=request();Order first=create(request);assertEquals(10000,first.amountFen());
        var s=service.settings();service.updateSettings(admin,new UpdateSettings(s.version(),true,25000,"新的名称","新的条款"));
        assertEquals(first.orderNo(),create(request).orderNo());assertEquals(10000,service.detail(customer,false,first.orderNo()).amountFen());
        assertTrue(service.detail(customer,false,first.orderNo()).terms().contains("测试条款"));
        var conflict=new Create(request.requestId(),request.settingsVersion(),true,serviceId,"不同客户","13800000000",request.eventDate(),"上海","",List.of());
        mvc.perform(post("/api/customer/reservations").header("Authorization",customerToken).contentType(MediaType.APPLICATION_JSON).content(mapper.writeValueAsString(conflict)))
            .andExpect(status().isConflict());
        service.payment(customer,first.orderNo());verify(gateway).prepay(eq(first.orderNo()),anyString(),eq(10000),eq("openid-"+customer),any());
        var stale=new Create(UUID.randomUUID().toString(),request.settingsVersion(),true,serviceId,"客户","13800000000",request.eventDate(),"上海","",List.of());
        mvc.perform(post("/api/customer/reservations").header("Authorization",customerToken).contentType(MediaType.APPLICATION_JSON).content(mapper.writeValueAsString(stale)))
            .andExpect(status().isConflict());
    }
    @Test void customerIsolationAndRoleChecksCoverEveryOrderAction() throws Exception {
        var o=create(request());String path="/api/customer/reservations/"+o.orderNo();
        mvc.perform(get(path).header("Authorization",otherToken)).andExpect(status().isNotFound());
        for(String action:List.of("payment","sync","cancel","refund")) {
            mvc.perform(post(path+"/"+action).header("Authorization",otherToken).contentType(MediaType.APPLICATION_JSON).content("{\"reason\":\"申请退款\"}"))
                .andExpect(status().isNotFound());
        }
        mvc.perform(get("/api/customer/reservations").header("Authorization",otherToken)).andExpect(jsonPath("$.totalElements").value(0));
        mvc.perform(get(path).header("Authorization",creatorToken)).andExpect(status().isForbidden());
        mvc.perform(get("/api/admin/reservations").header("Authorization",customerToken)).andExpect(status().isForbidden());
    }
    @Test void paymentValidationRejectsWrongMoneyPayerMerchantAndApp() {
        var o=create(request());var valid=payment(o);
        for(var invalid:List.of(
            new PaymentGateway.Payment(o.orderNo(),"tx","SUCCESS",1,"CNY","wx-test","merchant-test","openid-"+customer,Instant.now()),
            new PaymentGateway.Payment(o.orderNo(),"tx","SUCCESS",10000,"CNY","wrong","merchant-test","openid-"+customer,Instant.now()),
            new PaymentGateway.Payment(o.orderNo(),"tx","SUCCESS",10000,"CNY","wx-test","wrong","openid-"+customer,Instant.now()),
            new PaymentGateway.Payment(o.orderNo(),"tx","SUCCESS",10000,"CNY","wx-test","merchant-test","wrong",Instant.now()))) {
            assertThrows(com.wedding.platform.platform.web.ApiException.class,()->service.receivePayment(invalid));
        }
        service.receivePayment(valid);service.receivePayment(valid);
        assertEquals("PAID",service.detail(customer,false,o.orderNo()).status());
    }
    @Test void refundApprovalCommitsIntentAndRepeatedPaymentCannotRegressRefund() {
        var o=create(request());var paid=payment(o);service.receivePayment(paid);
        var request=service.requestRefund(customer,o.orderNo(),"活动取消");
        var approved=service.reviewRefund(admin,o.orderNo(),new Review(request.version(),true,"同意全额退回"));
        assertEquals("REFUNDING",approved.status());verify(gateway,never()).refund(anyString(),anyString(),anyInt(),anyInt(),anyString());
        String refundNo="R"+o.orderNo();
        when(gateway.queryRefund(refundNo)).thenReturn(new PaymentGateway.Refund(null,refundNo,"NOT_FOUND",0,0,"CNY","merchant-test"));
        var success=new PaymentGateway.Refund(o.orderNo(),refundNo,"SUCCESS",10000,10000,"CNY","merchant-test");
        when(gateway.refund(eq(o.orderNo()),eq(refundNo),eq(10000),eq(10000),anyString())).thenReturn(success);
        service.reconcile(o.orderNo());service.receivePayment(paid);service.receiveRefund(success);
        assertEquals("REFUNDED",service.detail(customer,false,o.orderNo()).status());
        verify(gateway,times(1)).refund(eq(o.orderNo()),eq(refundNo),eq(10000),eq(10000),anyString());
    }
    @Test void refundMismatchNeverMarksRefundedAndReviewRejectNeedsReason() throws Exception {
        var o=create(request());service.receivePayment(payment(o));var requested=service.requestRefund(customer,o.orderNo(),"取消");
        mvc.perform(post("/api/admin/reservations/"+o.orderNo()+"/refund-review").header("Authorization",adminToken)
            .contentType(MediaType.APPLICATION_JSON).content(mapper.writeValueAsString(new Review(requested.version(),false," "))))
            .andExpect(status().isBadRequest());
        var approved=service.reviewRefund(admin,o.orderNo(),new Review(requested.version(),true,"同意"));
        assertThrows(com.wedding.platform.platform.web.ApiException.class,()->service.receiveRefund(new PaymentGateway.Refund(o.orderNo(),"R"+o.orderNo(),"SUCCESS",1,10000,"CNY","merchant-test")));
        assertEquals("REFUNDING",service.detail(customer,false,o.orderNo()).status());
    }
    @Test void unknownRefundResponseIsRecoveredByQueryingTheSameRefundNumber() {
        var o=create(request());service.receivePayment(payment(o));var requested=service.requestRefund(customer,o.orderNo(),"取消");
        service.reviewRefund(admin,o.orderNo(),new Review(requested.version(),true,"同意"));String refundNo="R"+o.orderNo();
        when(gateway.queryRefund(refundNo)).thenReturn(new PaymentGateway.Refund(null,refundNo,"NOT_FOUND",0,0,"CNY","merchant-test"));
        when(gateway.refund(eq(o.orderNo()),eq(refundNo),eq(10000),eq(10000),anyString())).thenThrow(new com.wedding.platform.platform.web.ApiException(org.springframework.http.HttpStatus.BAD_GATEWAY,"WECHAT_PAYMENT_ERROR","响应丢失"));
        assertThrows(com.wedding.platform.platform.web.ApiException.class,()->service.reconcile(o.orderNo()));
        assertEquals("REFUNDING",service.detail(customer,false,o.orderNo()).status());
        when(gateway.queryRefund(refundNo)).thenReturn(new PaymentGateway.Refund(o.orderNo(),refundNo,"SUCCESS",10000,10000,"CNY","merchant-test"));
        service.reconcile(o.orderNo());assertEquals("REFUNDED",service.detail(customer,false,o.orderNo()).status());
        verify(gateway,times(1)).refund(eq(o.orderNo()),eq(refundNo),eq(10000),eq(10000),anyString());
    }
    @Test void expiryClosesWechatOrderAndCancelPaymentRaceKeepsPaid() {
        var expired=create(request());var entity=orders.lockByOrderNo(expired.orderNo()).orElseThrow();entity.setExpiresAt(Instant.now().minusSeconds(1));orders.saveAndFlush(entity);
        service.reconcile(expired.orderNo());assertEquals("CLOSED",service.detail(customer,false,expired.orderNo()).status());verify(gateway).close(expired.orderNo());
        var race=create(request());when(gateway.query(race.orderNo())).thenReturn(payment(race));
        assertEquals("PAID",service.cancel(customer,race.orderNo()).status());verify(gateway,never()).close(race.orderNo());
    }
    @Test void termsConsentAndReferenceVisibilityAreValidated() throws Exception {
        var valid=request();
        var noConsent=new Create(valid.requestId(),valid.settingsVersion(),false,serviceId,"客户","13800000000",valid.eventDate(),"上海","",List.of());
        mvc.perform(post("/api/customer/reservations").header("Authorization",customerToken).contentType(MediaType.APPLICATION_JSON).content(mapper.writeValueAsString(noConsent)))
            .andExpect(status().isBadRequest());
        var missing=new Create(valid.requestId(),valid.settingsVersion(),true,serviceId,"客户","13800000000",valid.eventDate(),"上海","",List.of(Long.MAX_VALUE));
        mvc.perform(post("/api/customer/reservations").header("Authorization",customerToken).contentType(MediaType.APPLICATION_JSON).content(mapper.writeValueAsString(missing)))
            .andExpect(status().isBadRequest());
    }
    @Test void wechatLoginCreatesOneCustomerAndDisabledAccountsCannotReturn() throws Exception {
        String open="new-open-"+UUID.randomUUID();when(loginClient.exchange(anyString())).thenReturn(open);
        String response=mvc.perform(post("/api/public/wechat/login").contentType(MediaType.APPLICATION_JSON).content("{\"code\":\"one-time-code\"}"))
            .andExpect(status().isOk()).andExpect(jsonPath("$.user.accountType").value("CUSTOMER")).andExpect(jsonPath("$.user.mobile").isEmpty())
            .andReturn().getResponse().getContentAsString();
        long id=mapper.readTree(response).path("user").path("id").asLong();
        mvc.perform(post("/api/public/wechat/login").contentType(MediaType.APPLICATION_JSON).content("{\"code\":\"next-code\"}"))
            .andExpect(jsonPath("$.user.id").value(id));
        var u=users.findById(id).orElseThrow();u.setAccountStatus("DISABLED");users.saveAndFlush(u);
        mvc.perform(post("/api/public/wechat/login").contentType(MediaType.APPLICATION_JSON).content("{\"code\":\"next-code\"}"))
            .andExpect(status().isForbidden());
    }
    @Test void privateOfflineAndDeletedCollectionsCannotBeExposedByMiniappOrAttachedToOrders() throws Exception {
        var category=new com.wedding.platform.content.collection.persistence.entity.ContentCategory();
        category.setName("Mini visibility "+UUID.randomUUID());category.setStatus("ACTIVE");category.setSortOrder(0);category.setCreatedBy(admin);category.setUpdatedBy(admin);
        categories.saveAndFlush(category);
        var work=new com.wedding.platform.content.collection.persistence.entity.WorkCollection();
        work.setTitle("作品访问测试");work.setCategoryId(category.getId());work.setCreatedBy(admin);work.setUpdatedBy(admin);
        work.setVisibility(com.wedding.platform.content.shared.ContentVisibility.PUBLIC);
        work.setPublishStatus(com.wedding.platform.content.shared.PublishStatus.PUBLISHED);
        work.setReviewStatus(com.wedding.platform.content.shared.ReviewStatus.APPROVED);
        work.setSortOrder(0);work.setFeatured(false);work.setPinned(false);collections.saveAndFlush(work);
        mvc.perform(get("/api/public/mini/collections/"+work.getId())).andExpect(status().isOk()).andExpect(header().string("Cache-Control","no-store"));
        work.setVisibility(com.wedding.platform.content.shared.ContentVisibility.PASSWORD);collections.saveAndFlush(work);
        mvc.perform(get("/api/public/mini/collections/"+work.getId())).andExpect(status().isNotFound());
        var r=request();var withPrivate=new Create(r.requestId(),r.settingsVersion(),true,serviceId,r.contactName(),r.contactPhone(),r.eventDate(),r.locationText(),"",List.of(work.getId()));
        mvc.perform(post("/api/customer/reservations").header("Authorization",customerToken).contentType(MediaType.APPLICATION_JSON).content(mapper.writeValueAsString(withPrivate)))
            .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("REFERENCE_UNAVAILABLE"));
        work.setVisibility(com.wedding.platform.content.shared.ContentVisibility.PUBLIC);work.setPublishStatus(com.wedding.platform.content.shared.PublishStatus.OFFLINE);collections.saveAndFlush(work);
        mvc.perform(get("/api/public/mini/collections/"+work.getId())).andExpect(status().isNotFound());
        work.setPublishStatus(com.wedding.platform.content.shared.PublishStatus.PUBLISHED);work.setDeleted(true);collections.saveAndFlush(work);
        mvc.perform(get("/api/public/mini/collections/"+work.getId())).andExpect(status().isNotFound());
    }
    @Test void accountDisabledAfterLoginCannotReadOrMutateFinancialResources() throws Exception {
        var o=create(request());var u=users.findById(customer).orElseThrow();u.setAccountStatus("DISABLED");users.saveAndFlush(u);
        mvc.perform(get("/api/customer/reservations/"+o.orderNo()).header("Authorization",customerToken)).andExpect(status().isUnauthorized());
        var a=users.findById(admin).orElseThrow();a.setAccountStatus("DISABLED");users.saveAndFlush(a);
        mvc.perform(get("/api/admin/reservation-settings").header("Authorization",adminToken)).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/admin/reservations").header("Authorization",adminToken)).andExpect(status().isUnauthorized());
    }
    @Test void linkedOrderSnapshotsQuoteMoneyAndDeduplicatesStageAndRequest() {
        var command=linked(UUID.randomUUID().toString(),9001L,"BOOKING",3000);
        var first=service.createLinked(customer,command);
        assertEquals(3000,first.amountFen());assertEquals(9000L,first.inquiryId());assertEquals(9001L,first.quoteId());
        assertEquals("BOOKING",first.paymentStage());assertEquals("方案约定的收款与退改条款",first.terms());
        var config=service.settings();service.updateSettings(admin,new UpdateSettings(config.version(),true,77700,"全局名称","全局条款"));
        assertEquals(first.orderNo(),service.createLinked(customer,command).orderNo());
        assertEquals(first.orderNo(),service.createLinked(customer,linked(UUID.randomUUID().toString(),9001L,"BOOKING",3000)).orderNo());
        assertThrows(com.wedding.platform.platform.web.ApiException.class,
            ()->service.createLinked(customer,linked(command.requestId(),9001L,"BALANCE",7000)));
        assertEquals(1,service.linkedOrders(9000L).size());
        service.payment(customer,first.orderNo());
        verify(gateway).prepay(eq(first.orderNo()),anyString(),eq(3000),eq("openid-"+customer),any());
    }
    @Test void linkedPaymentRechecksLifecycleAndLegacyProgressCannotBypassIt() {
        var first=service.createLinked(customer,linked(UUID.randomUUID().toString(),9001L,"BOOKING",3000));
        doThrow(new com.wedding.platform.platform.web.ApiException(org.springframework.http.HttpStatus.CONFLICT,"LIFECYCLE_STATE_INVALID","已取消"))
            .when(linkedPolicy).assertPayable(any());
        assertThrows(com.wedding.platform.platform.web.ApiException.class,()->service.payment(customer,first.orderNo()));
        verify(gateway,never()).prepay(anyString(),anyString(),anyInt(),anyString(),any());
        service.receivePayment(linkedPayment(first));
        var paid=service.detail(admin,true,first.orderNo());
        assertThrows(com.wedding.platform.platform.web.ApiException.class,
            ()->service.progress(admin,first.orderNo(),new Progress(paid.version(),"COMPLETED","不能跳过履约流程")));
        assertEquals("NEW",service.detail(customer,false,first.orderNo()).progress());
        verify(linkedPolicy,atLeastOnce()).lock(9000L);
    }
    @Test void closingLinkedOrdersPreservesPaymentRaceAndClosesOtherUnpaidOrders() {
        var booking=service.createLinked(customer,linked(UUID.randomUUID().toString(),9001L,"BOOKING",3000));
        var balance=service.createLinked(customer,linked(UUID.randomUUID().toString(),9001L,"BALANCE",7000));
        when(gateway.query(booking.orderNo())).thenReturn(linkedPayment(booking));
        var result=service.closeLinkedPending(9000L);
        assertEquals("PAID",result.stream().filter(o->o.orderNo().equals(booking.orderNo())).findFirst().orElseThrow().status());
        assertEquals("CLOSED",result.stream().filter(o->o.orderNo().equals(balance.orderNo())).findFirst().orElseThrow().status());
        verify(gateway,never()).close(booking.orderNo());verify(gateway).close(balance.orderNo());
    }
    @Test void closedStageCanBeRetriedButRefundedStageRequiresNewQuote() {
        var first=service.createLinked(customer,linked(UUID.randomUUID().toString(),9001L,"BOOKING",3000));
        service.cancel(customer,first.orderNo());
        var second=service.createLinked(customer,linked(UUID.randomUUID().toString(),9001L,"BOOKING",3000));
        assertNotEquals(first.orderNo(),second.orderNo());service.receivePayment(linkedPayment(second));
        var requested=service.requestRefund(customer,second.orderNo(),"更换方案前结清原款项");
        service.reviewRefund(admin,second.orderNo(),new Review(requested.version(),true,"同意全额退回"));
        service.receiveRefund(new PaymentGateway.Refund(second.orderNo(),"R"+second.orderNo(),"SUCCESS",3000,3000,"CNY","merchant-test"));
        assertThrows(com.wedding.platform.platform.web.ApiException.class,
            ()->service.createLinked(customer,linked(UUID.randomUUID().toString(),9001L,"BOOKING",3000)));
        var replacement=service.createLinked(customer,linked(UUID.randomUUID().toString(),9002L,"BOOKING",4000));
        assertEquals(9002L,replacement.quoteId());assertEquals(4000,replacement.amountFen());
        assertEquals(3,service.linkedOrders(9000L).size());
    }
    private ReservationService.LinkedCreate linked(String requestId,Long quoteId,String stage,int amount) {
        return new ReservationService.LinkedCreate(9000L,quoteId,stage,requestId,serviceId,"关联服务","测试客户","13800000000",
            LocalDate.now().plusDays(30),"上海测试场地","已确认范围","[]",amount,"方案约定的收款与退改条款");
    }
    private PaymentGateway.Payment linkedPayment(Order order) {
        return new PaymentGateway.Payment(order.orderNo(),"tx-"+order.orderNo(),"SUCCESS",order.amountFen(),"CNY","wx-test","merchant-test","openid-"+customer,Instant.now());
    }
    private Order create(Create request) {return service.create(customer,request);}
    private Create request() {return new Create(UUID.randomUUID().toString(),service.settings().version(),true,serviceId,"测试客户","13800000000",LocalDate.now().plusDays(30),"上海测试场地","喜欢自然花艺",List.of());}
    private PaymentGateway.Payment payment(Order o) {return new PaymentGateway.Payment(o.orderNo(),"tx-"+o.orderNo(),"SUCCESS",10000,"CNY","wx-test","merchant-test","openid-"+customer,Instant.now());}
    private Long user(String type) {
        var u=new SystemUser();u.setMobile(null);u.setAccountType(type);u.setAccountStatus("ACTIVE");u.setDisplayName(type);u.setPasswordHash("unusable-test-hash");
        u.setMustChangePassword(false);u.setProfileCompleted(true);u.getRoles().add(roles.findByCodeAndStatus(type,"ACTIVE").orElseThrow());return users.saveAndFlush(u).getId();
    }
    private String token(Long id,List<String> permissions) {return "Bearer "+jwt.issue(users.findById(id).orElseThrow(),permissions).value();}
    private void identity(Long user,String openId) {var i=new WechatIdentity();i.setUserId(user);i.setAppId("wx-test");i.setOpenId(openId);identities.saveAndFlush(i);}
}
