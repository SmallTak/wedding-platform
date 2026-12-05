package com.wedding.platform.operations.inquiry.lifecycle;

import com.wedding.platform.operations.inquiry.persistence.entity.ConsultationLead;
import com.wedding.platform.operations.inquiry.persistence.repository.ConsultationLeadRepository;
import com.wedding.platform.system.account.persistence.repository.SystemUserRepository;
import com.wedding.platform.booking.application.ReservationService;
import com.wedding.platform.booking.persistence.ReservationOrder;
import com.wedding.platform.booking.web.ReservationDtos.Order;
import com.wedding.platform.platform.audit.AuditLogService;
import com.wedding.platform.platform.web.ApiException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.ObjectMapper;
import java.time.*;
import java.util.*;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import static com.wedding.platform.operations.inquiry.lifecycle.LifecycleDtos.*;

/** 咨询生命周期业务服务，处理咨询生命周期相关业务逻辑。 */
@Service
@Transactional(isolation=org.springframework.transaction.annotation.Isolation.READ_COMMITTED)
public class InquiryLifecycleService {
 private final ConsultationLeadRepository leads;
 private final SystemUserRepository users;
 private final InquiryLifecycleRepository states;
 private final InquiryQuoteRepository quotes;
 private final InquiryServiceRequestRepository requests;
 private final InquiryLifecycleEventRepository events;
 private final InquiryLifecycleCommandRepository commands;
 private final ReservationService reservations;
 private final LifecyclePaymentPolicy paymentPolicy;
 private final ObjectMapper mapper;
 private final AuditLogService audit;
 /**
  * 构造咨询生命周期服务。
  *
  * @param leads 线索
  * @param users 系统用户仓储
  * @param states 咨询生命周期仓储
  * @param quotes 报价
  * @param requests 请求
  * @param events 事件
  * @param commands 咨询生命周期Command仓储
  * @param reservations 预约
  * @param paymentPolicy 支付策略
  * @param mapper 对象映射器
  * @param audit 审计日志服务
  */
 public InquiryLifecycleService(ConsultationLeadRepository leads,SystemUserRepository users,InquiryLifecycleRepository states,
  InquiryQuoteRepository quotes,InquiryServiceRequestRepository requests,InquiryLifecycleEventRepository events,
  InquiryLifecycleCommandRepository commands,ReservationService reservations,LifecyclePaymentPolicy paymentPolicy,ObjectMapper mapper,AuditLogService audit) {
  this.leads=leads;this.users=users;this.states=states;this.quotes=quotes;this.requests=requests;this.events=events;
  this.commands=commands;this.reservations=reservations;this.paymentPolicy=paymentPolicy;this.mapper=mapper;this.audit=audit;
 }
 /**
  * 获取咨询生命周期。
  *
  * @param actor 长整型数值
  * @param id ID
  * @param admin 是否管理端
  * @return 生命周期
  */
 @Transactional(readOnly=true)
 public Lifecycle get(Long actor,Long id,boolean admin) {
  access(actor,id,admin,false);
  return aggregate(id,admin);
 }
 /**
  * 发布咨询生命周期。
  *
  * @param actor 长整型数值
  * @param id ID
  * @param body 报价创建参数
  * @return 生命周期
  */
 public Lifecycle publish(Long actor,Long id,QuoteCreate body) {
  var c=prepare(actor,id,true,body.version(),body.requestId(),"QUOTE",body);
  if(c.replay()) return aggregate(id,true);
  var s=c.state(); open(s); beforeExecution(s);
  if(c.lead().getAssignedAdminId()==null) throw bad("LIFECYCLE_STATE_INVALID","请先指定负责接待的团队成员");
  if(body.bookingFen()>body.totalFen() || !body.validUntil().isAfter(Instant.now()) || body.eventDate().isBefore(today()))
   throw bad("QUOTE_INVALID","请检查报价金额、有效期和活动日期");
  var ledger=reservations.closeLinkedPending(id);
  if(ledger.stream().anyMatch(o->!Set.of("CLOSED","REFUNDED").contains(o.status())))
   throw conflict("PAYMENT_SETTLEMENT_REQUIRED","已有收款或退款处理中的订单，请先完成财务处理再修订方案");
  if(requests.existsByInquiryIdAndTypeAndStatus(id,"RESCHEDULE","PENDING") || requests.existsByInquiryIdAndTypeAndStatus(id,"CANCEL","PENDING"))
   throw bad("LIFECYCLE_STATE_INVALID","请先处理现有改期或取消申请");
  var q=new InquiryQuote();q.inquiryId=id;q.versionNo=quotes.findByInquiryIdOrderByVersionNoDesc(id).stream().mapToInt(v->v.versionNo).max().orElse(0)+1;
  q.title=body.title().trim();q.scope=body.scope().trim();q.exclusions=text(body.exclusions());q.totalFen=body.totalFen();q.bookingFen=body.bookingFen();
  q.terms=body.terms().trim();q.validUntil=body.validUntil();q.eventDate=body.eventDate();q.locationText=body.locationText().trim();q.publishedAt=Instant.now();
  quotes.saveAndFlush(q);s.currentQuoteId=q.id;s.acceptedQuoteId=null;s.eventDate=q.eventDate;s.locationText=q.locationText;resetSchedule(s);
  finish(c,"QUOTE_PUBLISHED","团队发布了第 "+q.versionNo+" 版服务方案，请查看内容与费用后确认。",null);
  return aggregate(id,true);
 }
 /**
  * 接受咨询生命周期。
  *
  * @param actor 长整型数值
  * @param id ID
  * @param quoteId 报价ID
  * @param body 请求体
  * @return 生命周期
  */
 public Lifecycle accept(Long actor,Long id,Long quoteId,Command body) {
  var c=prepare(actor,id,false,body.version(),body.requestId(),"ACCEPT:"+quoteId,body);
  if(c.replay()) return aggregate(id,false);
  open(c.state());
  var q=quotes.findById(quoteId).filter(v->v.inquiryId.equals(id)&&Objects.equals(c.state().currentQuoteId,v.id))
    .orElseThrow(()->bad("QUOTE_UNAVAILABLE","该方案已被替换，请查看最新版本"));
  if(!q.validUntil.isAfter(Instant.now())) throw bad("QUOTE_UNAVAILABLE","方案已过有效期，请联系团队重新确认");
  if(c.state().acceptedQuoteId!=null) throw bad("LIFECYCLE_STATE_INVALID","该方案已经确认");
  q.confirmedAt=Instant.now();c.state().acceptedQuoteId=q.id;
  finish(c,"QUOTE_ACCEPTED","客户已确认第 "+q.versionNo+" 版服务方案，等待团队核实档期。",null);
  return aggregate(id,false);
 }
 /**
  * 定时执行咨询生命周期。
  *
  * @param actor 长整型数值
  * @param id ID
  * @param body 调度更新参数
  * @return 生命周期
  */
 public Lifecycle schedule(Long actor,Long id,ScheduleUpdate body) {
  var c=prepare(actor,id,true,body.version(),body.requestId(),"SCHEDULE",body);
  if(c.replay()) return aggregate(id,true);
  open(c.state());beforeExecution(c.state());accepted(c.state());
  if(!Objects.equals(body.eventDate(),c.state().eventDate)||!Objects.equals(body.locationText().trim(),c.state().locationText))
   throw bad("SCHEDULE_MISMATCH","核实日期和地点须与已确认方案或获批改期一致");
  if(body.eventDate().isBefore(today())) throw bad("SCHEDULE_MISMATCH","活动日期已过，请先处理改期");
  c.state().scheduleStatus="CONFIRMED";c.state().scheduleNote=body.note().trim();c.state().scheduleConfirmedAt=Instant.now();
  finish(c,"SCHEDULE_CONFIRMED","团队已人工核实档期："+body.eventDate()+"。"+body.note().trim(),null);
  return aggregate(id,true);
 }
 /**
  * 咨询生命周期相关操作。
  *
  * @param actor 长整型数值
  * @param id ID
  * @param body Execution更新参数
  * @return 生命周期
  */
 public Lifecycle execution(Long actor,Long id,ExecutionUpdate body) {
  var c=prepare(actor,id,true,body.version(),body.requestId(),"EXECUTION",body);
  if(c.replay()) return aggregate(id,true);
  var s=c.state();open(s);var q=accepted(s);
  if(!"CONFIRMED".equals(s.scheduleStatus) || requests.existsByInquiryIdAndTypeAndStatus(id,"CANCEL","PENDING") || requests.existsByInquiryIdAndTypeAndStatus(id,"RESCHEDULE","PENDING"))
   throw bad("LIFECYCLE_STATE_INVALID","请先核实档期并处理改期、取消申请");
  var ledger=reservations.linkedOrders(id);
  if(q.bookingFen>0&&!paid(ledger,q.id,"BOOKING")) throw bad("LIFECYCLE_STATE_INVALID","预约款尚未完成支付");
  switch(body.status()) {
   case "PLANNED" -> {
    beforeExecution(s);
    if(body.scheduledAt()==null||!body.scheduledAt().isAfter(Instant.now())) throw bad("LIFECYCLE_STATE_INVALID","执行安排须填写未来时间");
    s.scheduledAt=body.scheduledAt();
   }
   case "IN_PROGRESS" -> {if(!"PLANNED".equals(s.executionStatus)) throw bad("LIFECYCLE_STATE_INVALID","请先安排执行计划");}
   case "COMPLETED" -> {
    if(!"IN_PROGRESS".equals(s.executionStatus)||(q.totalFen>q.bookingFen&&!paid(ledger,q.id,"BALANCE"))) throw bad("LIFECYCLE_STATE_INVALID","开始执行且应收款结清后才能完成服务");
    s.completedAt=Instant.now();s.status="COMPLETED";
   }
   default -> throw bad("LIFECYCLE_STATE_INVALID","执行状态无效");
  }
  s.executionStatus=body.status();s.arrangements=body.arrangements().trim();s.internalNote=text(body.internalNote());
  finish(c,"EXECUTION_UPDATED",switch(body.status()){case "PLANNED"->"团队已更新执行安排。";case "IN_PROGRESS"->"服务已开始执行。";default->"服务已完成。如需后续协助，可提交售后申请。";},null);
  return aggregate(id,true);
 }
 /**
  * 发起咨询生命周期支付。
  *
  * @param actor 长整型数值
  * @param id ID
  * @param body 支付创建参数
  * @return 订单
  */
 public Order payment(Long actor,Long id,PaymentCreate body) {
  var c=prepare(actor,id,false,body.version(),body.requestId(),"PAYMENT",body);
  if(c.replay()) return reservations.linkedOrders(id).stream().filter(o->Objects.equals(o.orderNo(),c.command().resultOrderNo)).findFirst()
   .orElseThrow(()->bad("LIFECYCLE_STATE_INVALID","关联订单不可用，请联系客服"));
  open(c.state());var q=accepted(c.state());
  int amount=switch(body.stage()){case "BOOKING"->q.bookingFen;case "BALANCE"->q.totalFen-q.bookingFen;default->throw bad("PAYMENT_STAGE_INVALID","收款阶段无效");};
  if(amount<=0) throw bad("PAYMENT_STAGE_INVALID","本阶段无需付款");
  var lead=c.lead();
  var order=reservations.createLinked(actor,new ReservationService.LinkedCreate(id,q.id,body.stage(),body.requestId(),lead.getServiceId(),
   lead.getServiceLabel(),lead.getName(),lead.getContact(),c.state().eventDate,c.state().locationText,lead.getCustomerRequirements(),lead.getReferencesJson(),amount,q.terms));
  finish(c,"PAYMENT_CREATED","已生成"+("BOOKING".equals(body.stage())?"预约款":"尾款")+"订单，支付结果以订单状态为准。",order.orderNo());
  return order;
 }
 /**
  * 申请咨询生命周期。
  *
  * @param actor 长整型数值
  * @param id ID
  * @param body 请求创建参数
  * @return 生命周期
  */
 public Lifecycle request(Long actor,Long id,RequestCreate body) {
  var c=prepare(actor,id,false,body.version(),body.requestId(),"REQUEST",body);
  if(c.replay()) return aggregate(id,false);
  if(requests.existsByInquiryIdAndTypeAndStatus(id,body.type(),"PENDING")) throw bad("LIFECYCLE_STATE_INVALID","同类申请正在处理中");
  switch(body.type()) {
   case "RESCHEDULE" -> {open(c.state());beforeExecution(c.state());accepted(c.state());if(body.requestedDate()==null||body.requestedDate().isBefore(today())||Objects.equals(body.requestedDate(),c.state().eventDate)) throw bad("LIFECYCLE_STATE_INVALID","请填写新的有效活动日期");}
   case "CANCEL" -> open(c.state());
   case "AFTER_SALES" -> {if("OPEN".equals(c.state().status)) throw bad("LIFECYCLE_STATE_INVALID","服务结束后可提交售后申请");}
   default -> throw bad("LIFECYCLE_STATE_INVALID","申请类型无效");
  }
  var r=new InquiryServiceRequest();r.inquiryId=id;r.type=body.type();r.status="PENDING";r.reason=body.reason().trim();r.requestedDate="RESCHEDULE".equals(body.type())?body.requestedDate():null;r.createdAt=Instant.now();requests.save(r);
  finish(c,"REQUEST_CREATED","已收到"+requestLabel(body.type())+"申请，等待团队处理。",null);
  return aggregate(id,false);
 }
 /**
  * 解析咨询生命周期。
  *
  * @param actor 长整型数值
  * @param id ID
  * @param requestEntityId 请求实体ID
  * @param body 请求体
  * @return 生命周期
  */
 public Lifecycle resolve(Long actor,Long id,Long requestEntityId,Resolve body) {
  var c=prepare(actor,id,true,body.version(),body.requestId(),"RESOLVE:"+requestEntityId,body);
  if(c.replay()) return aggregate(id,true);
  var r=requests.findById(requestEntityId).filter(v->v.inquiryId.equals(id)).orElseThrow(()->new ApiException(HttpStatus.NOT_FOUND,"REQUEST_NOT_FOUND","申请不存在"));
  if(!"PENDING".equals(r.status)) throw bad("LIFECYCLE_STATE_INVALID","该申请已处理");
  boolean approved="APPROVE".equals(body.decision());
  if(approved) switch(r.type) {
   case "RESCHEDULE" -> {
    open(c.state());beforeExecution(c.state());
    if(r.requestedDate.isBefore(today())) throw bad("LIFECYCLE_STATE_INVALID","申请日期已过，请拒绝后重新申请");
    reservations.closeLinkedPending(id);c.state().eventDate=r.requestedDate;resetSchedule(c.state());
   }
   case "CANCEL" -> {open(c.state());reservations.closeLinkedPending(id);c.state().status="CANCELLED";resetSchedule(c.state());}
   case "AFTER_SALES" -> { /* Reply is not a refund instruction. Financial review retains its own permission. */ }
   default -> throw bad("LIFECYCLE_STATE_INVALID","申请类型无效");
  }
  r.status=approved?"APPROVED":"REJECTED";r.reply=body.customerMessage().trim();r.handledAt=Instant.now();
  finish(c,"REQUEST_RESOLVED",requestLabel(r.type)+"申请"+(approved?"已同意。":"未通过。")+r.reply+
   (approved&&"CANCEL".equals(r.type)?" 已支付款项须单独申请并审核退款，本次取消不会自动退款。":""),null);
  return aggregate(id,true);
 }
 /**
  * 上下文记录。
  *
  * @param actor 长整型数值
  * @param admin 是否管理端
  * @param lead 线索
  * @param state 状态
  * @param command 咨询生命周期Command参数
  * @param replay 布尔值
  */
 private record Context(Long actor,boolean admin,ConsultationLead lead,InquiryLifecycle state,InquiryLifecycleCommand command,boolean replay) {}
 private Context prepare(Long actor,Long id,boolean admin,Long version,String requestId,String action,Object body) {
  var lead=access(actor,id,admin,true);
  if(lead.getCustomerId()==null) throw bad("CUSTOMER_INQUIRY_REQUIRED","请先使用客户需求流程建立关联，官网匿名咨询不可直接收款履约");
  String hash=hash(action+":"+mapper.writeValueAsString(body));
  var previous=commands.findByInquiryIdAndActorIdAndRequestId(id,actor,requestId).orElse(null);
  var s=states.findById(id).orElse(null);
  if(previous!=null) {
   if(!hash.equals(previous.requestHash)) throw conflict("REQUEST_CONFLICT","该提交编号已用于其他操作");
   return new Context(actor,admin,lead,s,previous,true);
  }
  if(version==null||version!=(s==null?0L:s.version.longValue())) throw conflict("LIFECYCLE_VERSION_CONFLICT","服务进度已更新，请刷新后操作");
  if(s==null){s=new InquiryLifecycle();s.inquiryId=id;s.updatedAt=Instant.now();states.saveAndFlush(s);}
  var command=new InquiryLifecycleCommand();command.inquiryId=id;command.actorId=actor;command.requestId=requestId;command.requestHash=hash;
  return new Context(actor,admin,lead,s,command,false);
 }
 private ConsultationLead access(Long actor,Long id,boolean admin,boolean lock) {
  var user=users.findById(actor).filter(u->!Boolean.TRUE.equals(u.getDeleted())&&"ACTIVE".equals(u.getAccountStatus()))
   .orElseThrow(()->new ApiException(HttpStatus.UNAUTHORIZED,"ACCOUNT_NOT_FOUND","账号不可用"));
  if(!(admin?"ADMIN":"CUSTOMER").equals(user.getAccountType())) throw new ApiException(HttpStatus.FORBIDDEN,"INQUIRY_ACCESS_DENIED","无权访问服务流程");
  var lead=(lock?leads.lockById(id):leads.findByIdAndDeletedFalse(id)).orElseThrow(InquiryLifecycleService::notFound);
  if(!admin&&!Objects.equals(actor,lead.getCustomerId())) throw notFound();
  return lead;
 }
 private void finish(Context c,String type,String message,String orderNo) {
  c.state().updatedAt=Instant.now();states.flush();
  var e=new InquiryLifecycleEvent();e.inquiryId=c.lead().getId();e.type=type;e.message=message;e.createdAt=Instant.now();events.save(e);
  c.command().resultOrderNo=orderNo;c.command().createdAt=Instant.now();commands.saveAndFlush(c.command());
  audit.record(c.actor(),c.admin()?"ADMIN":"CUSTOMER","INQUIRY_LIFECYCLE",type,"CONSULTATION_LEAD",c.lead().getId(),message.substring(0,Math.min(500,message.length())),null);
 }
 private Lifecycle aggregate(Long id,boolean admin) {
  var s=states.findById(id).orElseGet(()->{var v=new InquiryLifecycle();v.inquiryId=id;v.version=0L;return v;});
  var allQuotes=quotes.findByInquiryIdOrderByVersionNoDesc(id);
  var current=allQuotes.stream().filter(q->Objects.equals(q.id,s.currentQuoteId)).findFirst().orElse(null);
  var ledger=reservations.linkedOrders(id);
  var paymentSettings=reservations.settings();
  var paymentDtos=ledger.stream().map(o->{String blocked=null;boolean canPay=false;
   if("PENDING_PAYMENT".equals(o.status())) {
    var candidate=new ReservationOrder();candidate.setInquiryId(id);candidate.setQuoteId(o.quoteId());candidate.setCustomerId(leads.findById(id).orElseThrow().getCustomerId());candidate.setPaymentStage(o.paymentStage());candidate.setAmountFen(o.amountFen());
    try{paymentPolicy.assertPayable(candidate);
     if(o.expiresAt()==null || !o.expiresAt().isAfter(Instant.now().plusSeconds(60))) blocked="订单即将到期或已过期，请刷新订单";
     else if(!paymentSettings.enabled() || !paymentSettings.paymentReady()) blocked="当前暂停在线收款，请联系团队";
     else canPay=true;}catch(ApiException ex){blocked=ex.getMessage();}
   } else blocked="该订单当前不可支付";
   return new Payment(o.quoteId(),o.paymentStage(),o.orderNo(),o.status(),o.amountFen(),canPay,blocked);
  }).toList();
  long paid=ledger.stream().filter(o->o.paidAt()!=null).mapToLong(Order::amountFen).sum();
  long refunded=ledger.stream().filter(o->"REFUNDED".equals(o.status())).mapToLong(Order::amountFen).sum();
  int total=current==null?0:current.totalFen;
  String stage=stage(s,current,ledger);
  var serviceRequests=requests.findByInquiryIdOrderByIdDesc(id);
  String next=nextStep(stage);
  if(ledger.stream().anyMatch(o->Set.of("REFUND_REQUESTED","REFUNDING","REFUND_EXCEPTION").contains(o.status()))) next="退款申请正在处理，请在订单中查看进度或联系团队";
  else if(current!=null && ledger.stream().anyMatch(o->Objects.equals(o.quoteId(),current.id)&&"REFUNDED".equals(o.status()))) next="当前方案已有款项退回，请联系团队处理方案；原退款阶段不会自动再次收款";
  if(serviceRequests.stream().anyMatch(r->"PENDING".equals(r.status)&&"RESCHEDULE".equals(r.type))) next="改期申请处理中，新的档期须经团队核实";
  if(serviceRequests.stream().anyMatch(r->"PENDING".equals(r.status)&&"CANCEL".equals(r.type))) next="取消申请处理中，暂不可支付或开始执行";
  return new Lifecycle(id,s.version,s.status,stage,next,s.acceptedQuoteId,
   allQuotes.stream().map(q->new Quote(q.id,q.versionNo,!Objects.equals(q.id,s.currentQuoteId)?"SUPERSEDED":Objects.equals(q.id,s.acceptedQuoteId)?"ACCEPTED":q.validUntil.isAfter(Instant.now())?"PUBLISHED":"EXPIRED",
    q.title,q.scope,q.exclusions,q.totalFen,q.bookingFen,q.totalFen-q.bookingFen,q.terms,q.validUntil,q.eventDate,q.locationText,q.publishedAt,q.confirmedAt)).toList(),
   new Schedule(s.scheduleStatus,s.eventDate,s.locationText,s.scheduleNote,s.scheduleConfirmedAt),paymentDtos,
   new Financial(total,paid,refunded,"CANCELLED".equals(s.status)?0:Math.max(0,total-paid+refunded)),new Execution(s.executionStatus,s.scheduledAt,s.arrangements,s.completedAt),
   serviceRequests.stream().map(r->new ServiceRequest(r.id,r.type,r.status,r.reason,r.requestedDate,r.reply,r.createdAt,r.handledAt)).toList(),
   events.findByInquiryIdOrderByIdAsc(id).stream().map(e->new Event(e.id,e.type,e.message,e.createdAt)).toList(),admin?s.internalNote:null);
 }
 private static String stage(InquiryLifecycle s,InquiryQuote q,List<Order> ledger) {
  if(!"OPEN".equals(s.status)) return s.status;
  if(q==null)return "CONSULTING";
  if(s.acceptedQuoteId==null)return "QUOTED";
  if(!"CONFIRMED".equals(s.scheduleStatus))return "AWAITING_SCHEDULE";
  if(q.bookingFen>0&&!paid(ledger,q.id,"BOOKING"))return "AWAITING_BOOKING";
  if("IN_PROGRESS".equals(s.executionStatus))return "IN_PROGRESS";
  return "READY";
 }
 private static String nextStep(String stage) {return switch(stage){case "CONSULTING"->"等待团队沟通并发布服务方案";case "QUOTED"->"请查看并确认最新服务方案";case "AWAITING_SCHEDULE"->"等待团队人工核实档期";case "AWAITING_BOOKING"->"档期已核实，请按方案支付预约款";case "READY"->"等待团队安排执行";case "IN_PROGRESS"->"服务执行中，请按已确认方案结清尾款";case "COMPLETED"->"服务已完成，可提交售后申请";default->"服务已取消；已付款项需单独申请退款";};}
 private static boolean paid(List<Order> ledger,Long quote,String stage){return ledger.stream().anyMatch(o->Objects.equals(o.quoteId(),quote)&&stage.equals(o.paymentStage())&&"PAID".equals(o.status()));}
 private InquiryQuote accepted(InquiryLifecycle s){if(s.acceptedQuoteId==null||!Objects.equals(s.acceptedQuoteId,s.currentQuoteId))throw bad("LIFECYCLE_STATE_INVALID","客户须先确认当前服务方案");return quotes.findById(s.acceptedQuoteId).orElseThrow(()->bad("QUOTE_UNAVAILABLE","方案不可用"));}
 private static void open(InquiryLifecycle s){if(!"OPEN".equals(s.status))throw bad("LIFECYCLE_STATE_INVALID","服务已结束，不能继续此操作");}
 private static void beforeExecution(InquiryLifecycle s){if(Set.of("IN_PROGRESS","COMPLETED").contains(s.executionStatus))throw bad("LIFECYCLE_STATE_INVALID","执行开始后不能修订方案或改期");}
 private static void resetSchedule(InquiryLifecycle s){s.scheduleStatus="UNVERIFIED";s.scheduleConfirmedAt=null;s.scheduleNote=null;if("PLANNED".equals(s.executionStatus)){s.executionStatus="NOT_STARTED";s.scheduledAt=null;s.arrangements=null;}}
 private static String requestLabel(String type){return switch(type){case "RESCHEDULE"->"改期";case "CANCEL"->"取消";default->"售后";};}
 private static LocalDate today(){return LocalDate.now(ZoneId.of("Asia/Shanghai"));}
 private static String text(String value){return value==null?"":value.trim();}
 private static String hash(String value){try{return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.UTF_8)));}catch(Exception e){throw new IllegalStateException(e);}}
 private static ApiException bad(String code,String message){return new ApiException(HttpStatus.BAD_REQUEST,code,message);}
 private static ApiException conflict(String code,String message){return new ApiException(HttpStatus.CONFLICT,code,message);}
 private static ApiException notFound(){return new ApiException(HttpStatus.NOT_FOUND,"INQUIRY_NOT_FOUND","需求不存在");}
}
