package com.wedding.platform.shop.web;

import com.wedding.platform.shop.application.BirthdayNotifyService;
import com.wedding.platform.shop.application.ShopInquiryService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/public/shop")
public class PublicShopNotifyController {
    private final ShopInquiryService inquiries;
    private final BirthdayNotifyService birthdayNotify;

    public PublicShopNotifyController(ShopInquiryService inquiries, BirthdayNotifyService birthdayNotify) {
        this.inquiries = inquiries;
        this.birthdayNotify = birthdayNotify;
    }

    @GetMapping("/notify-template")
    public ShopInquiryDtos.NotifyTemplateResponse template() {
        return new ShopInquiryDtos.NotifyTemplateResponse(inquiries.templateId());
    }

    @GetMapping("/birthday-template")
    public ShopInquiryDtos.NotifyTemplateResponse birthdayTemplate() {
        return new ShopInquiryDtos.NotifyTemplateResponse(birthdayNotify.birthdayTemplateId());
    }
}
