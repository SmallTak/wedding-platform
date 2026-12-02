package com.wedding.platform.operations.inquiry.lifecycle;
import jakarta.validation.Valid;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;
import com.wedding.platform.booking.web.ReservationDtos.Order;
import static com.wedding.platform.operations.inquiry.lifecycle.LifecycleDtos.*;
@RestController
@RequestMapping("/api/customer/inquiries/{id}/lifecycle")
@PreAuthorize("hasRole('CUSTOMER')")
public class CustomerLifecycleController {
 private final InquiryLifecycleService service;
 public CustomerLifecycleController(InquiryLifecycleService service){this.service=service;}
 @GetMapping public Lifecycle get(@AuthenticationPrincipal Jwt jwt,@PathVariable Long id){return service.get(uid(jwt),id,false);}
 @PostMapping("/quotes/{quoteId}/accept") public Lifecycle accept(@AuthenticationPrincipal Jwt jwt,@PathVariable Long id,@PathVariable Long quoteId,@Valid @RequestBody Command body){return service.accept(uid(jwt),id,quoteId,body);}
 @PostMapping("/payments") public Order payment(@AuthenticationPrincipal Jwt jwt,@PathVariable Long id,@Valid @RequestBody PaymentCreate body){return service.payment(uid(jwt),id,body);}
 @PostMapping("/requests") public Lifecycle request(@AuthenticationPrincipal Jwt jwt,@PathVariable Long id,@Valid @RequestBody RequestCreate body){return service.request(uid(jwt),id,body);}
 private Long uid(Jwt jwt){return Long.valueOf(jwt.getClaimAsString("uid"));}
}
