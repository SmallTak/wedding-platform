package com.wedding.platform.operations.inquiry.lifecycle;
import jakarta.validation.Valid;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;
import static com.wedding.platform.operations.inquiry.lifecycle.LifecycleDtos.*;
/** 管理端生命周期接口控制器，提供管理端生命周期相关的 HTTP 接口。 */
@RestController
@RequestMapping("/api/admin/inquiries/{id}/lifecycle")
@PreAuthorize("hasRole('ADMIN') and hasAuthority('/operations/inquiries')")
public class AdminLifecycleController {
 private final InquiryLifecycleService service;
 /**
  * 构造管理端生命周期控制器。
  *
  * @param service 咨询生命周期服务
  */
 public AdminLifecycleController(InquiryLifecycleService service){this.service=service;}
 /**
  * 获取管理端生命周期。
  *
  * @param jwt 登录用户 JWT
  * @param id ID
  * @return 生命周期
  */
 @GetMapping public Lifecycle get(@AuthenticationPrincipal Jwt jwt,@PathVariable Long id){return service.get(uid(jwt),id,true);}
 /**
  * 查询报价。
  *
  * @param jwt 登录用户 JWT
  * @param id ID
  * @param body 报价创建参数
  * @return 生命周期
  */
 @PostMapping("/quotes") public Lifecycle quote(@AuthenticationPrincipal Jwt jwt,@PathVariable Long id,@Valid @RequestBody QuoteCreate body){return service.publish(uid(jwt),id,body);}
 /**
  * 定时执行管理端生命周期。
  *
  * @param jwt 登录用户 JWT
  * @param id ID
  * @param body 调度更新参数
  * @return 生命周期
  */
 @PutMapping("/schedule") public Lifecycle schedule(@AuthenticationPrincipal Jwt jwt,@PathVariable Long id,@Valid @RequestBody ScheduleUpdate body){return service.schedule(uid(jwt),id,body);}
 /**
  * 管理端生命周期相关操作。
  *
  * @param jwt 登录用户 JWT
  * @param id ID
  * @param body Execution更新参数
  * @return 生命周期
  */
 @PutMapping("/execution") public Lifecycle execution(@AuthenticationPrincipal Jwt jwt,@PathVariable Long id,@Valid @RequestBody ExecutionUpdate body){return service.execution(uid(jwt),id,body);}
 /**
  * 解析管理端生命周期。
  *
  * @param jwt 登录用户 JWT
  * @param id ID
  * @param requestEntityId 请求实体ID
  * @param body 请求体
  * @return 生命周期
  */
 @PutMapping("/requests/{requestEntityId}/resolve") public Lifecycle resolve(@AuthenticationPrincipal Jwt jwt,@PathVariable Long id,@PathVariable Long requestEntityId,@Valid @RequestBody Resolve body){return service.resolve(uid(jwt),id,requestEntityId,body);}
 private Long uid(Jwt jwt){return Long.valueOf(jwt.getClaimAsString("uid"));}
}
