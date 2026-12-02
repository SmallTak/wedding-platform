package com.wedding.platform.operations.inquiry.web;

import com.wedding.platform.operations.inquiry.application.CustomerInquiryService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/customer/inquiries")
@PreAuthorize("hasRole('CUSTOMER')")
public class CustomerInquiryController {
    private final CustomerInquiryService service;
    public CustomerInquiryController(CustomerInquiryService service){this.service=service;}
    @PostMapping @ResponseStatus(HttpStatus.CREATED)
    public CustomerInquiryDtos.Inquiry create(@AuthenticationPrincipal Jwt jwt,@Valid @RequestBody CustomerInquiryDtos.Create body,
                                             HttpServletRequest request){return service.create(id(jwt),body,request.getRemoteAddr());}
    @GetMapping
    public CustomerInquiryDtos.InquiryPage list(@AuthenticationPrincipal Jwt jwt,@RequestParam(defaultValue="0") int page,
                                               @RequestParam(defaultValue="20") int size){return service.list(id(jwt),page,size);}
    @GetMapping("/{inquiryId}")
    public CustomerInquiryDtos.Inquiry detail(@AuthenticationPrincipal Jwt jwt,@PathVariable Long inquiryId){return service.detail(id(jwt),inquiryId);}
    private Long id(Jwt jwt){return Long.valueOf(jwt.getClaimAsString("uid"));}
}
