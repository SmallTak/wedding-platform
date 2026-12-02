package com.wedding.platform.booking.web;
import com.wedding.platform.booking.application.ReservationService;
import jakarta.validation.Valid;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;
@RestController @RequestMapping("/api/admin") @PreAuthorize("hasRole('ADMIN') and hasAuthority('/operations/reservations')")
public class ReservationAdminController {
    private final ReservationService service;
    public ReservationAdminController(ReservationService service) {this.service=service;}
    @GetMapping("/reservation-settings") public ReservationDtos.Settings settings(@AuthenticationPrincipal Jwt jwt) {return service.adminSettings(id(jwt));}
    @PutMapping("/reservation-settings") public ReservationDtos.Settings settings(@AuthenticationPrincipal Jwt jwt,@Valid @RequestBody ReservationDtos.UpdateSettings body) {return service.updateSettings(id(jwt),body);}
    @GetMapping("/reservations") public ReservationDtos.OrderPage list(@AuthenticationPrincipal Jwt jwt,@RequestParam(defaultValue="0") int page,
        @RequestParam(defaultValue="20") int size,@RequestParam(required=false) String status) {return service.list(id(jwt),true,page,size,status);}
    @GetMapping("/reservations/{no}") public ReservationDtos.Order detail(@AuthenticationPrincipal Jwt jwt,@PathVariable String no) {return service.detail(id(jwt),true,no);}
    @PostMapping("/reservations/{no}/sync") public ReservationDtos.Order sync(@AuthenticationPrincipal Jwt jwt,@PathVariable String no) {return service.sync(id(jwt),true,no);}
    @PostMapping("/reservations/{no}/refund-review") public ReservationDtos.Order review(@AuthenticationPrincipal Jwt jwt,@PathVariable String no,@Valid @RequestBody ReservationDtos.Review body) {return service.reviewRefund(id(jwt),no,body);}
    @PutMapping("/reservations/{no}/progress") public ReservationDtos.Order progress(@AuthenticationPrincipal Jwt jwt,@PathVariable String no,@Valid @RequestBody ReservationDtos.Progress body) {return service.progress(id(jwt),no,body);}
    private Long id(Jwt jwt) {return Long.valueOf(jwt.getClaimAsString("uid"));}
}
