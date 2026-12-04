package com.wedding.platform.shop.web;

import com.wedding.platform.shop.application.ShopInquiryService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/customer")
@PreAuthorize("hasRole('CUSTOMER')")
public class CustomerShopInquiryController {
    private final ShopInquiryService inquiries;

    public CustomerShopInquiryController(ShopInquiryService inquiries) {
        this.inquiries = inquiries;
    }

    @PostMapping("/shop/inquiries")
    @ResponseStatus(HttpStatus.CREATED)
    public ShopInquiryDtos.InquiryResponse create(
            @AuthenticationPrincipal Jwt jwt,
            @Valid @RequestBody ShopInquiryDtos.CreateInquiryRequest request
    ) {
        return inquiries.create(userId(jwt), request);
    }

    @GetMapping("/shop/inquiries")
    public List<ShopInquiryDtos.InquiryResponse> mine(@AuthenticationPrincipal Jwt jwt) {
        return inquiries.listMine(userId(jwt));
    }

    @GetMapping("/shop/inquiries/{id}")
    public ShopInquiryDtos.InquiryResponse detail(@AuthenticationPrincipal Jwt jwt, @PathVariable long id) {
        return inquiries.detail(userId(jwt), id);
    }

    @GetMapping("/shop/notify/subscription")
    public ShopInquiryDtos.SubscriptionResponse subscription(@AuthenticationPrincipal Jwt jwt) {
        return inquiries.subscriptionStatus(userId(jwt));
    }

    @PostMapping("/shop/notify/subscribe")
    public ShopInquiryDtos.SubscribeResponse subscribe(
            @AuthenticationPrincipal Jwt jwt,
            @Valid @RequestBody ShopInquiryDtos.SubscribeRequest request
    ) {
        return inquiries.subscribe(userId(jwt), request.bindCode());
    }

    private long userId(Jwt jwt) {
        return Long.parseLong(jwt.getClaimAsString("uid"));
    }
}
