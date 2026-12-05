package com.wedding.platform.shop.web;

import com.wedding.platform.shop.application.BirthdayNotifyService;
import com.wedding.platform.shop.application.ShopInquiryService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** 公开商城通知接口控制器，提供公开商城通知相关的 HTTP 接口。 */
@RestController
@RequestMapping("/api/public/shop")
public class PublicShopNotifyController {
    private final ShopInquiryService inquiries;
    private final BirthdayNotifyService birthdayNotify;

    /**
     * 构造公开商城通知控制器。
     *
     * @param inquiries 咨询
     * @param birthdayNotify 生日通知
     */
    public PublicShopNotifyController(ShopInquiryService inquiries, BirthdayNotifyService birthdayNotify) {
        this.inquiries = inquiries;
        this.birthdayNotify = birthdayNotify;
    }

    /**
     * 查询模板。
     *
     * @return 通知模板响应
     */
    @GetMapping("/notify-template")
    public ShopInquiryDtos.NotifyTemplateResponse template() {
        return new ShopInquiryDtos.NotifyTemplateResponse(inquiries.templateId());
    }

    /**
     * 查询生日模板。
     *
     * @return 通知模板响应
     */
    @GetMapping("/birthday-template")
    public ShopInquiryDtos.NotifyTemplateResponse birthdayTemplate() {
        return new ShopInquiryDtos.NotifyTemplateResponse(birthdayNotify.birthdayTemplateId());
    }
}
