package com.wedding.platform.operations.inquiry.lifecycle;

import com.wedding.platform.booking.application.LinkedReservationPolicy;
import com.wedding.platform.booking.persistence.*;
import com.wedding.platform.operations.inquiry.persistence.repository.ConsultationLeadRepository;
import com.wedding.platform.platform.web.ApiException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import java.util.Objects;

/** Only repositories: keeps financial and lifecycle services free of circular dependencies. */
@Component
public class LifecyclePaymentPolicy implements LinkedReservationPolicy {
 private final ConsultationLeadRepository leads;
 private final InquiryLifecycleRepository lifecycles;
 private final InquiryQuoteRepository quotes;
 private final InquiryServiceRequestRepository requests;
 private final ReservationOrderRepository orders;
 /**
  * 构造生命周期支付策略。
  *
  * @param leads 线索
  * @param lifecycles 咨询生命周期仓储
  * @param quotes 报价
  * @param requests 请求
  * @param orders 预约订单仓储
  */
 public LifecyclePaymentPolicy(ConsultationLeadRepository leads,InquiryLifecycleRepository lifecycles,
  InquiryQuoteRepository quotes,InquiryServiceRequestRepository requests,ReservationOrderRepository orders) {
  this.leads=leads;this.lifecycles=lifecycles;this.quotes=quotes;this.requests=requests;this.orders=orders;
 }
 /**
  * 加锁生命周期支付。
  *
  * @param inquiryId 咨询ID
  */
 @Override public void lock(Long inquiryId) {
  leads.lockById(inquiryId).orElseThrow(()->new ApiException(HttpStatus.NOT_FOUND,"INQUIRY_NOT_FOUND","需求不存在"));
 }
 /**
  * 断言校验Payable。
  *
  * @param order 排序方向
  */
 @Override public void assertPayable(ReservationOrder order) {
  if(order.getInquiryId()==null) return;
  var lead=leads.findByIdAndDeletedFalse(order.getInquiryId()).orElseThrow(()->invalid("需求已不可用"));
  if(!Objects.equals(lead.getCustomerId(),order.getCustomerId())) throw invalid("订单归属与需求不一致");
  var lifecycle=lifecycles.findById(order.getInquiryId()).orElseThrow(()->invalid("尚未发布服务方案"));
  if(!"OPEN".equals(lifecycle.status) || !"CONFIRMED".equals(lifecycle.scheduleStatus)
    || !Objects.equals(lifecycle.acceptedQuoteId,order.getQuoteId())
    || !Objects.equals(lifecycle.currentQuoteId,order.getQuoteId())) throw invalid("请先确认当前方案并由团队核实档期");
  if(requests.existsByInquiryIdAndTypeAndStatus(order.getInquiryId(),"CANCEL","PENDING")) throw invalid("取消申请处理中，暂不可付款");
  var quote=quotes.findById(order.getQuoteId()).orElseThrow(()->invalid("方案不存在"));
  if(quote.confirmedAt==null || !Objects.equals(quote.inquiryId,order.getInquiryId())) throw invalid("方案尚未确认");
  int expected;
  if("BOOKING".equals(order.getPaymentStage())) expected=quote.bookingFen;
  else if("BALANCE".equals(order.getPaymentStage())) {
   expected=quote.totalFen-quote.bookingFen;
   if(!"IN_PROGRESS".equals(lifecycle.executionStatus) && !"COMPLETED".equals(lifecycle.executionStatus)) throw invalid("执行开始后方可支付尾款");
   if(quote.bookingFen>0 && !orders.findByInquiryIdAndDeletedFalseOrderByCreatedAtAscIdAsc(order.getInquiryId()).stream()
    .anyMatch(o->Objects.equals(o.getQuoteId(),quote.id)&&"BOOKING".equals(o.getPaymentStage())&&"PAID".equals(o.getStatus()))) throw invalid("请先支付预约款");
  } else throw invalid("收款阶段无效");
  if(expected<=0 || expected!=order.getAmountFen()) throw invalid("阶段金额与已确认方案不一致");
 }
 private static ApiException invalid(String message) {return new ApiException(HttpStatus.BAD_REQUEST,"LIFECYCLE_STATE_INVALID",message);}
}
