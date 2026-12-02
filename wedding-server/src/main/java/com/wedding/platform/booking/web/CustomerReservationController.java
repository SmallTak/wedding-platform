package com.wedding.platform.booking.web;
import com.wedding.platform.booking.application.ReservationService;
import jakarta.validation.Valid;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;
import java.util.Map;
@RestController @RequestMapping("/api/customer/reservations") @PreAuthorize("hasRole('CUSTOMER')")
public class CustomerReservationController {
    private final ReservationService service;
    public CustomerReservationController(ReservationService service) {this.service=service;}
    @PostMapping public ReservationDtos.Order create(@AuthenticationPrincipal Jwt jwt,@Valid @RequestBody ReservationDtos.Create body) {return service.create(id(jwt),body);}
    @GetMapping public ReservationDtos.OrderPage list(@AuthenticationPrincipal Jwt jwt,@RequestParam(defaultValue="0") int page,
        @RequestParam(defaultValue="20") int size,@RequestParam(required=false) String status) {return service.list(id(jwt),false,page,size,status);}
    @GetMapping("/submissions/{requestId}") public ReservationDtos.Order submission(@AuthenticationPrincipal Jwt jwt,@PathVariable String requestId) {return service.submission(id(jwt),requestId);}
    @GetMapping("/{no}") public ReservationDtos.Order detail(@AuthenticationPrincipal Jwt jwt,@PathVariable String no) {return service.detail(id(jwt),false,no);}
    @PostMapping("/{no}/payment") public Map<String,String> payment(@AuthenticationPrincipal Jwt jwt,@PathVariable String no) {return service.payment(id(jwt),no);}
    @PostMapping("/{no}/sync") public ReservationDtos.Order sync(@AuthenticationPrincipal Jwt jwt,@PathVariable String no) {return service.sync(id(jwt),false,no);}
    @PostMapping("/{no}/cancel") public ReservationDtos.Order cancel(@AuthenticationPrincipal Jwt jwt,@PathVariable String no) {return service.cancel(id(jwt),no);}
    @PostMapping("/{no}/refund") public ReservationDtos.Order refund(@AuthenticationPrincipal Jwt jwt,@PathVariable String no,@Valid @RequestBody ReservationDtos.Reason body) {return service.requestRefund(id(jwt),no,body.reason());}
    private Long id(Jwt jwt) {return Long.valueOf(jwt.getClaimAsString("uid"));}
}
