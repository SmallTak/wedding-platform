package com.wedding.platform.operations.inquiry.lifecycle;
import jakarta.validation.Valid;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;
import com.wedding.platform.booking.web.ReservationDtos.Order;
import static com.wedding.platform.operations.inquiry.lifecycle.LifecycleDtos.*;
/** 客户生命周期接口控制器，提供客户生命周期相关的 HTTP 接口。 */
@RestController
@RequestMapping("/api/customer/inquiries/{id}/lifecycle")
@PreAuthorize("hasRole('CUSTOMER')")
public class CustomerLifecycleController {
 private final InquiryLifecycleService service;
 /**
  * 构造客户生命周期控制器。
  *
  * @param service 咨询生命周期服务
  */
 public CustomerLifecycleController(InquiryLifecycleService service){this.service=service;}
 /**
  * 获取客户生命周期。
  *
  * @param jwt 登录用户 JWT
  * @param id ID
  * @return 生命周期
  */
 @GetMapping public Lifecycle get(@AuthenticationPrincipal Jwt jwt,@PathVariable Long id){return service.get(uid(jwt),id,false);}
 /**
  * 接受客户生命周期。
  *
  * @param jwt 登录用户 JWT
  * @param id ID
  * @param quoteId 报价ID
  * @param body 请求体
  * @return 生命周期
  */
 @PostMapping("/quotes/{quoteId}/accept") public Lifecycle accept(@AuthenticationPrincipal Jwt jwt,@PathVariable Long id,@PathVariable Long quoteId,@Valid @RequestBody Command body){return service.accept(uid(jwt),id,quoteId,body);}
 /**
  * 发起客户生命周期支付。
  *
  * @param jwt 登录用户 JWT
  * @param id ID
  * @param body 支付创建参数
  * @return 订单
  */
 @PostMapping("/payments") public Order payment(@AuthenticationPrincipal Jwt jwt,@PathVariable Long id,@Valid @RequestBody PaymentCreate body){return service.payment(uid(jwt),id,body);}
 /**
  * 申请客户生命周期。
  *
  * @param jwt 登录用户 JWT
  * @param id ID
  * @param body 请求创建参数
  * @return 生命周期
  */
 @PostMapping("/requests") public Lifecycle request(@AuthenticationPrincipal Jwt jwt,@PathVariable Long id,@Valid @RequestBody RequestCreate body){return service.request(uid(jwt),id,body);}
 private Long uid(Jwt jwt){return Long.valueOf(jwt.getClaimAsString("uid"));}
}
