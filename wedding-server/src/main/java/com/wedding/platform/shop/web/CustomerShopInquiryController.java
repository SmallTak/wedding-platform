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

/** 客户商城咨询接口控制器，提供客户商城咨询相关的 HTTP 接口。 */
@RestController
@RequestMapping("/api/customer")
@PreAuthorize("hasRole('CUSTOMER')")
public class CustomerShopInquiryController {
    private final ShopInquiryService inquiries;

    /**
     * 构造客户商城咨询控制器。
     *
     * @param inquiries 咨询
     */
    public CustomerShopInquiryController(ShopInquiryService inquiries) {
        this.inquiries = inquiries;
    }

    /**
     * 创建客户商城咨询。
     *
     * @param jwt 登录用户 JWT
     * @param request 创建咨询请求参数
     * @return 咨询响应
     */
    @PostMapping("/shop/inquiries")
    @ResponseStatus(HttpStatus.CREATED)
    public ShopInquiryDtos.InquiryResponse create(
            @AuthenticationPrincipal Jwt jwt,
            @Valid @RequestBody ShopInquiryDtos.CreateInquiryRequest request
    ) {
        return inquiries.create(userId(jwt), request);
    }

    /**
     * 查询我的客户商城咨询。
     *
     * @param jwt 登录用户 JWT
     * @return 咨询响应列表
     */
    @GetMapping("/shop/inquiries")
    public List<ShopInquiryDtos.InquiryResponse> mine(@AuthenticationPrincipal Jwt jwt) {
        return inquiries.listMine(userId(jwt));
    }

    /**
     * 查询客户商城咨询详情。
     *
     * @param jwt 登录用户 JWT
     * @param id ID
     * @return 咨询响应
     */
    @GetMapping("/shop/inquiries/{id}")
    public ShopInquiryDtos.InquiryResponse detail(@AuthenticationPrincipal Jwt jwt, @PathVariable long id) {
        return inquiries.detail(userId(jwt), id);
    }

    /**
     * 客户商城咨询相关操作。
     *
     * @param jwt 登录用户 JWT
     * @return Subscription响应
     */
    @GetMapping("/shop/notify/subscription")
    public ShopInquiryDtos.SubscriptionResponse subscription(@AuthenticationPrincipal Jwt jwt) {
        return inquiries.subscriptionStatus(userId(jwt));
    }

    /**
     * 订阅客户商城咨询。
     *
     * @param jwt 登录用户 JWT
     * @param request 订阅请求参数
     * @return 订阅响应
     */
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
