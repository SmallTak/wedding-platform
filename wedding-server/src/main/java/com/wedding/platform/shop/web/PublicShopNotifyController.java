package com.wedding.platform.shop.web;

import com.wedding.platform.shop.application.ShopInquiryService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/public/shop")
public class PublicShopNotifyController {
    private final ShopInquiryService inquiries;

    public PublicShopNotifyController(ShopInquiryService inquiries) {
        this.inquiries = inquiries;
    }

    @GetMapping("/notify-template")
    public ShopInquiryDtos.NotifyTemplateResponse template() {
        return new ShopInquiryDtos.NotifyTemplateResponse(inquiries.templateId());
    }
}
