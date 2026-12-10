package com.wedding.platform.operations.inquiry;
import com.wedding.platform.operations.inquiry.lifecycle.*;
import com.wedding.platform.operations.inquiry.persistence.entity.*;
import com.wedding.platform.operations.inquiry.persistence.repository.*;
import com.wedding.platform.booking.application.ReservationService;
import com.wedding.platform.booking.payment.*;
import com.wedding.platform.booking.persistence.*;
import com.wedding.platform.booking.web.ReservationDtos;
import com.wedding.platform.platform.security.JwtService;
import com.wedding.platform.platform.web.ApiException;
import com.wedding.platform.system.account.persistence.entity.*;
import com.wedding.platform.system.account.persistence.repository.*;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.http.MediaType;
import java.time.*;
import java.util.*;
import java.util.concurrent.*;
import static com.wedding.platform.operations.inquiry.lifecycle.LifecycleDtos.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.mockito.ArgumentMatchers.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(properties={"app.wechat.app-id=wx-test","app.wechat.merchant-id=merchant-test","app.wechat.reconcile-delay-ms=3600000"})
@AutoConfigureMockMvc @ActiveProfiles("test")
class InquiryLifecycleTests {
 @Autowired InquiryLifecycleService service;
 @Autowired LifecyclePaymentPolicy policy;
 @Autowired ReservationService reservations;
 @Autowired ConsultationLeadRepository leads;
 @Autowired InquiryLifecycleRepository states;
 @Autowired InquiryQuoteRepository quotes;
 @Autowired InquiryLifecycleCommandRepository commands;
 @Autowired ReservationOrderRepository orders;
 @Autowired SystemUserRepository users;
 @Autowired SystemRoleRepository roles;
 @Autowired WechatIdentityRepository identities;
 @Autowired JwtService jwt;
 @Autowired MockMvc mvc;
 @Autowired tools.jackson.databind.ObjectMapper mapper;
 @MockitoBean PaymentGateway gateway;
 Long admin,customer,other,creator,id;
 LocalDate date=LocalDate.now(ZoneId.of("Asia/Shanghai")).plusDays(60);
 @BeforeEach void setup(){
  when(gateway.ready()).thenReturn(true);
  when(gateway.query(anyString())).thenAnswer(i->new PaymentGateway.Payment(i.getArgument(0),null,"NOTPAY",0,"CNY",null,null,null,null));
  when(gateway.prepay(anyString(),anyString(),anyInt(),anyString(),any())).thenReturn(Map.of("package","prepay_id=test"));
  admin=user("ADMIN");customer=user("CUSTOMER");other=user("CUSTOMER");creator=user("CREATOR");
  var identity=new WechatIdentity();identity.setUserId(customer);identity.setAppId("wx-test");identity.setOpenId("openid-"+customer);identities.saveAndFlush(identity);
  var settings=reservations.settings();reservations.updateSettings(admin,new ReservationDtos.UpdateSettings(settings.version(),true,10000,"booking","terms"));
  var lead=new ConsultationLead();lead.setReferenceCode("IQ"+UUID.randomUUID().toString().replace("-","").substring(0,30));lead.setCustomerId(customer);
  lead.setAssignedAdminId(admin);lead.setName("Customer");lead.setContact("13800000000");lead.setServiceId("service-test");lead.setServiceLabel("Service");
  lead.setServiceNeeds("Service");lead.setCustomerRequirements("Requirements");lead.setReferencesJson("[]");lead.setSource("MINIAPP");lead.setFollowStatus(InquiryFollowStatus.NEW);
  lead.setSiteVisitStatus(SiteVisitStatus.NOT_REQUESTED);lead.setActivityType(InquiryActivityType.WEDDING);id=leads.saveAndFlush(lead).getId();
 }
 @Test void permissionsOwnershipAndReadOnlyInitialAggregate() throws Exception {
  String publicPath="/api/customer/inquiries/"+id+"/lifecycle",adminPath="/api/admin/inquiries/"+id+"/lifecycle";
  mvc.perform(get(publicPath)).andExpect(status().isUnauthorized());
  mvc.perform(get(publicPath).header("Authorization",token(other,true))).andExpect(status().isNotFound());
  mvc.perform(get(publicPath).header("Authorization",token(creator,true))).andExpect(status().isForbidden());
  mvc.perform(get(adminPath).header("Authorization",token(admin,false))).andExpect(status().isForbidden());
  mvc.perform(get(adminPath).header("Authorization",token(creator,true))).andExpect(status().isForbidden());
  mvc.perform(get(publicPath).header("Authorization",token(customer,true))).andExpect(status().isOk()).andExpect(jsonPath("$.version").value(0));
  assertFalse(states.existsById(id));
  var lead=leads.findById(id).orElseThrow();lead.setCustomerId(null);leads.saveAndFlush(lead);
  assertCode("CUSTOMER_INQUIRY_REQUIRED",()->service.publish(admin,id,quote(0,key(),10000,3000)));
  assertFalse(states.existsById(id));
  lead=leads.findById(id).orElseThrow();lead.setDeleted(true);leads.saveAndFlush(lead);
  mvc.perform(get(adminPath).header("Authorization",token(admin,true))).andExpect(status().isNotFound());
 }
 @Test void immutableQuoteExactAcceptanceVersionAndIdempotentRecovery() {
  var request=quote(0,"quote-original-request",10000,3000);
  var first=service.publish(admin,id,request);assertEquals(1,first.version());
  assertEquals(first.version(),service.publish(admin,id,request).version());
  var second=service.publish(admin,id,quote(first.version(),key(),15000,4000));
  assertEquals("SUPERSEDED",second.quotes().get(1).status());assertEquals(10000,second.quotes().get(1).totalFen());
  assertCode("QUOTE_UNAVAILABLE",()->service.accept(customer,id,first.quotes().get(0).id(),new Command(second.version(),key())));
  assertCode("LIFECYCLE_VERSION_CONFLICT",()->service.accept(customer,id,second.quotes().get(0).id(),new Command(0L,key())));
  assertCode("REQUEST_CONFLICT",()->service.publish(admin,id,quote(0,"quote-original-request",20000,3000)));
  var accepted=service.accept(customer,id,second.quotes().get(0).id(),new Command(second.version(),key()));
  assertEquals("AWAITING_SCHEDULE",accepted.stage());
  assertEquals(2,quotes.findByInquiryIdOrderByVersionNoDesc(id).size());
  assertEquals(accepted.version(),service.publish(admin,id,request).version());
 }
 @Test void quoteRequiresOwnerAndValidMoneyDateAndRejectsExpiredAcceptance() throws Exception {
  var lead=leads.findById(id).orElseThrow();lead.setAssignedAdminId(null);lead=leads.saveAndFlush(lead);
  assertCode("LIFECYCLE_STATE_INVALID",()->publish(10000,3000));
  lead.setAssignedAdminId(admin);leads.saveAndFlush(lead);
  assertCode("QUOTE_INVALID",()->publish(100,101));
  mvc.perform(post("/api/admin/inquiries/{id}/lifecycle/quotes",id).header("Authorization",token(admin,true)).contentType(MediaType.APPLICATION_JSON)
    .content(mapper.writeValueAsString(quote(0,key(),0,0)))).andExpect(status().isBadRequest());
  var published=publish(10000,3000);var q=quotes.findById(published.quotes().get(0).id()).orElseThrow();q.validUntil=Instant.now().minusSeconds(1);quotes.saveAndFlush(q);
  assertCode("QUOTE_UNAVAILABLE",()->service.accept(customer,id,q.id,new Command(published.version(),key())));
  assertEquals("EXPIRED",current().quotes().get(0).status());
 }
 @Test void concurrentSameCommandPublishesOneRevision() throws Exception {
  var pool=Executors.newFixedThreadPool(2);var start=new CountDownLatch(1);var body=quote(0,key(),10000,3000);
  try {
   Callable<Lifecycle> call=()->{start.await();return service.publish(admin,id,body);};
   var a=pool.submit(call);var b=pool.submit(call);start.countDown();
   assertEquals(a.get(20,TimeUnit.SECONDS).quotes().get(0).id(),b.get(20,TimeUnit.SECONDS).quotes().get(0).id());
   assertEquals(1,quotes.findByInquiryIdOrderByVersionNoDesc(id).size());
  } finally {pool.shutdownNow();}
 }
 @Test void fullLifecycleEnforcesPaymentStagesAndKeepsInternalNotesPrivate() throws Exception {
  var p=publish(10000,3000);
  assertCode("LIFECYCLE_STATE_INVALID",()->pay("BOOKING"));
  service.accept(customer,id,p.quotes().get(0).id(),new Command(p.version(),key()));
  assertCode("LIFECYCLE_STATE_INVALID",()->pay("BOOKING"));
  assertCode("SCHEDULE_MISMATCH",()->service.schedule(admin,id,new ScheduleUpdate(current().version(),key(),date.plusDays(1),"Venue","checked")));
  schedule();
  assertCode("LIFECYCLE_STATE_INVALID",()->pay("BALANCE"));
  var body=new PaymentCreate(current().version(),key(),"BOOKING");var booking=service.payment(customer,id,body);
  assertEquals(3000,booking.amountFen());assertEquals(booking.orderNo(),service.payment(customer,id,body).orderNo());
  assertEquals(booking.orderNo(),pay("BOOKING").orderNo());
  reservations.payment(customer,booking.orderNo());settle(booking);
  execute("PLANNED");execute("IN_PROGRESS");
  assertCode("LIFECYCLE_STATE_INVALID",()->execute("COMPLETED"));
  var balance=pay("BALANCE");assertEquals(7000,balance.amountFen());settle(balance);
  var completed=execute("COMPLETED");assertEquals("COMPLETED",completed.status());assertEquals(0,completed.financial().outstandingFen());
  assertCode("LIFECYCLE_STATE_INVALID",()->pay("BOOKING"));
  assertNull(current().internalNote());assertEquals("internal supplier margin",service.get(admin,id,true).internalNote());
  mvc.perform(get("/api/customer/inquiries/{id}/lifecycle",id).header("Authorization",token(customer,true)))
   .andExpect(status().isOk()).andExpect(jsonPath("$.internalNote").doesNotExist()).andExpect(content().string(org.hamcrest.Matchers.not(org.hamcrest.Matchers.containsString("supplier margin"))));
  var after=request("AFTER_SALES",null);var resolved=resolve(after.requests().get(0).id(),"APPROVE");
  assertEquals("APPROVED",resolved.requests().get(0).status());assertEquals(0,resolved.financial().refundedFen());
  verify(gateway,never()).refund(anyString(),anyString(),anyInt(),anyInt(),anyString());
 }
 @Test void reschedulePreservesQuoteAndInvalidatesSchedulePlanAndClosesPending() {
  ready(10000,0);execute("PLANNED");
  var original=current().quotes().get(0);var r=request("RESCHEDULE",date.plusDays(10));
  assertCode("LIFECYCLE_STATE_INVALID",()->execute("IN_PROGRESS"));
  assertTrue(current().nextStep().contains("改期"));
  var result=resolve(r.requests().get(0).id(),"APPROVE");
  assertEquals(date.plusDays(10),result.schedule().eventDate());assertEquals(date,result.quotes().get(0).eventDate());
  assertEquals("UNVERIFIED",result.schedule().status());assertEquals("NOT_STARTED",result.execution().status());
  assertNull(result.execution().arrangements());assertEquals(original.id(),result.acceptedQuoteId());
  assertCode("LIFECYCLE_STATE_INVALID",()->execute("IN_PROGRESS"));
  service.schedule(admin,id,new ScheduleUpdate(current().version(),key(),date.plusDays(10),"Venue","rechecked"));
  execute("PLANNED");execute("IN_PROGRESS");
  assertCode("LIFECYCLE_STATE_INVALID",()->request("RESCHEDULE",date.plusDays(20)));
 }
 @Test void pendingCancelBlocksExistingPaymentAndApprovalClosesOrdersWithoutRefund() {
  ready(10000,3000);var booking=pay("BOOKING");var r=request("CANCEL",null);
  assertCode("LIFECYCLE_STATE_INVALID",()->reservations.payment(customer,booking.orderNo()));
  assertFalse(current().payments().get(0).canPay());
  resolve(r.requests().get(0).id(),"REJECT");reservations.payment(customer,booking.orderNo());
  var second=request("CANCEL",null);var result=resolve(second.requests().get(0).id(),"APPROVE");
  assertEquals("CANCELLED",result.status());assertEquals(0,result.financial().outstandingFen());assertEquals("CLOSED",reservations.detail(customer,false,booking.orderNo()).status());
  verify(gateway).close(booking.orderNo());verify(gateway,never()).refund(anyString(),anyString(),anyInt(),anyInt(),anyString());
  assertCode("LIFECYCLE_STATE_INVALID",()->request("CANCEL",null));
 }
 @Test void revisionCannotHidePaidRaceAndCancelRetainsPaidLiability() {
  ready(10000,3000);var booking=pay("BOOKING");
  when(gateway.query(booking.orderNo())).thenReturn(payment(booking));
  assertCode("PAYMENT_SETTLEMENT_REQUIRED",()->service.publish(admin,id,quote(current().version(),key(),12000,4000)));
  assertEquals(1,current().quotes().size());
  // The rejected revision rolls back its local transaction. Cancellation queries the gateway again.
  var r=request("CANCEL",null);var result=resolve(r.requests().get(0).id(),"APPROVE");
  assertEquals("PAID",reservations.detail(customer,false,booking.orderNo()).status());assertEquals(3000,result.financial().paidFen());
  assertEquals(0,result.financial().refundedFen());verify(gateway,never()).close(booking.orderNo());
 }
 @Test void refundedOldQuoteMayBeReplacedButSameQuoteStageCannotBeChargedAgain() {
  ready(10000,3000);var booking=pay("BOOKING");settle(booking);
  var refund=reservations.requestRefund(customer,booking.orderNo(),"replace scope");
  reservations.reviewRefund(admin,booking.orderNo(),new ReservationDtos.Review(refund.version(),true,"approved"));
  assertCode("PAYMENT_SETTLEMENT_REQUIRED",()->service.publish(admin,id,quote(current().version(),key(),14000,4000)));
  reservations.receiveRefund(new PaymentGateway.Refund(booking.orderNo(),"R"+booking.orderNo(),"SUCCESS",3000,3000,"CNY","merchant-test"));
  assertCode("PAYMENT_STAGE_EXISTS",()->pay("BOOKING"));
  assertTrue(current().nextStep().contains("退回"));
  var revised=service.publish(admin,id,quote(current().version(),key(),14000,4000));
  service.accept(customer,id,revised.quotes().get(0).id(),new Command(revised.version(),key()));schedule();
  var next=pay("BOOKING");assertEquals(4000,next.amountFen());assertNotEquals(booking.quoteId(),next.quoteId());
 }
 @Test void zeroBookingStageAndIndependentCollectionSwitchAreRespected() {
  ready(10000,0);assertCode("PAYMENT_STAGE_INVALID",()->pay("BOOKING"));execute("PLANNED");execute("IN_PROGRESS");
  var settings=reservations.settings();reservations.updateSettings(admin,new ReservationDtos.UpdateSettings(settings.version(),false,10000,"booking","terms"));
  assertThrows(ApiException.class,()->pay("BALANCE"));
  assertEquals("IN_PROGRESS",current().stage());
 }
 @Test void aggregatePaymentReadinessAndLongPublicReplyStayAccurate() {
  ready(10000,3000);var booking=pay("BOOKING");assertTrue(current().payments().get(0).canPay());
  var settings=reservations.settings();reservations.updateSettings(admin,new ReservationDtos.UpdateSettings(settings.version(),false,10000,"booking","terms"));
  assertFalse(current().payments().get(0).canPay());
  settings=reservations.settings();reservations.updateSettings(admin,new ReservationDtos.UpdateSettings(settings.version(),true,10000,"booking","terms"));
  var order=orders.findByOrderNoAndDeletedFalse(booking.orderNo()).orElseThrow();order.setExpiresAt(Instant.now().plusSeconds(30));orders.saveAndFlush(order);
  assertFalse(current().payments().get(0).canPay());
  var r=request("CANCEL",null);String reply="详细回复".repeat(400);
  var resolved=service.resolve(admin,id,r.requests().get(0).id(),new Resolve(current().version(),key(),"REJECT",reply));
  assertEquals(reply,resolved.requests().get(0).reply());assertTrue(resolved.timeline().get(resolved.timeline().size()-1).message().contains(reply));
 }
 @Test void realPaymentPolicyRejectsForgedOwnershipQuoteAndAmount() {
  ready(10000,3000);var q=current().acceptedQuoteId();var forged=new ReservationOrder();forged.setInquiryId(id);forged.setQuoteId(q);forged.setCustomerId(customer);forged.setPaymentStage("BOOKING");forged.setAmountFen(1);
  assertCode("LIFECYCLE_STATE_INVALID",()->policy.assertPayable(forged));
  forged.setAmountFen(3000);policy.assertPayable(forged);
  forged.setCustomerId(other);assertCode("LIFECYCLE_STATE_INVALID",()->policy.assertPayable(forged));
  forged.setCustomerId(customer);forged.setQuoteId(q+1000);assertCode("LIFECYCLE_STATE_INVALID",()->policy.assertPayable(forged));
 }
 private Lifecycle publish(int total,int booking){return service.publish(admin,id,quote(current().version(),key(),total,booking));}
 private QuoteCreate quote(long version,String key,int total,int booking){return new QuoteCreate(version,key,"Proposal","Flowers and photography","Travel extra",total,booking,"Terms and refund agreement",Instant.now().plusSeconds(86400),date,"Venue");}
 private Lifecycle current(){return service.get(customer,id,false);}
 private void ready(int total,int booking){var p=publish(total,booking);service.accept(customer,id,p.quotes().get(0).id(),new Command(p.version(),key()));schedule();}
 private void schedule(){service.schedule(admin,id,new ScheduleUpdate(current().version(),key(),date,"Venue","Checked with venue"));}
 private ReservationDtos.Order pay(String stage){return service.payment(customer,id,new PaymentCreate(current().version(),key(),stage));}
 private Lifecycle execute(String status){return service.execution(admin,id,new ExecutionUpdate(current().version(),key(),status,Instant.now().plusSeconds(86400),"Public arrangements","internal supplier margin"));}
 private Lifecycle request(String type,LocalDate date){return service.request(customer,id,new RequestCreate(current().version(),key(),type,"Customer reason",date));}
 private Lifecycle resolve(Long request,String decision){return service.resolve(admin,id,request,new Resolve(current().version(),key(),decision,"Public response"));}
 private PaymentGateway.Payment payment(ReservationDtos.Order o){return new PaymentGateway.Payment(o.orderNo(),"tx-"+o.orderNo(),"SUCCESS",o.amountFen(),"CNY","wx-test","merchant-test","openid-"+customer,Instant.now());}
 private void settle(ReservationDtos.Order o){reservations.receivePayment(payment(o));}
 private static String key(){return UUID.randomUUID().toString();}
 private static void assertCode(String code,Runnable action){assertEquals(code,assertThrows(ApiException.class,action::run).getCode());}
 private Long user(String type){var u=new SystemUser();u.setAccountType(type);u.setAccountStatus("ACTIVE");u.setDisplayName(type);u.setPasswordHash("test-unusable");u.setMustChangePassword(false);u.setProfileCompleted(true);u.getRoles().add(roles.findByCodeAndStatus(type,"ACTIVE").orElseThrow());return users.saveAndFlush(u).getId();}
 private String token(Long user,boolean permission){return "Bearer "+jwt.issue(users.findById(user).orElseThrow(),permission?List.of("/operations/inquiries"):List.of()).value();}
}
