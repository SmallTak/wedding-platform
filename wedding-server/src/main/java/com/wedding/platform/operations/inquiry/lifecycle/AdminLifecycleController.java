package com.wedding.platform.operations.inquiry.lifecycle;
import jakarta.validation.Valid;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;
import static com.wedding.platform.operations.inquiry.lifecycle.LifecycleDtos.*;
@RestController
@RequestMapping("/api/admin/inquiries/{id}/lifecycle")
@PreAuthorize("hasRole('ADMIN') and hasAuthority('/operations/inquiries')")
public class AdminLifecycleController {
 private final InquiryLifecycleService service;
 public AdminLifecycleController(InquiryLifecycleService service){this.service=service;}
 @GetMapping public Lifecycle get(@AuthenticationPrincipal Jwt jwt,@PathVariable Long id){return service.get(uid(jwt),id,true);}
 @PostMapping("/quotes") public Lifecycle quote(@AuthenticationPrincipal Jwt jwt,@PathVariable Long id,@Valid @RequestBody QuoteCreate body){return service.publish(uid(jwt),id,body);}
 @PutMapping("/schedule") public Lifecycle schedule(@AuthenticationPrincipal Jwt jwt,@PathVariable Long id,@Valid @RequestBody ScheduleUpdate body){return service.schedule(uid(jwt),id,body);}
 @PutMapping("/execution") public Lifecycle execution(@AuthenticationPrincipal Jwt jwt,@PathVariable Long id,@Valid @RequestBody ExecutionUpdate body){return service.execution(uid(jwt),id,body);}
 @PutMapping("/requests/{requestEntityId}/resolve") public Lifecycle resolve(@AuthenticationPrincipal Jwt jwt,@PathVariable Long id,@PathVariable Long requestEntityId,@Valid @RequestBody Resolve body){return service.resolve(uid(jwt),id,requestEntityId,body);}
 private Long uid(Jwt jwt){return Long.valueOf(jwt.getClaimAsString("uid"));}
}
