package com.wedding.platform.operations.inquiry.web;

import com.wedding.platform.operations.inquiry.application.ConsultationLeadService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** 公开咨询接口控制器，提供公开咨询相关的 HTTP 接口。 */
@RestController
@RequestMapping("/api/public/inquiries")
public class PublicInquiryController {

    private final ConsultationLeadService leadService;

    /**
     * 构造公开咨询控制器。
     *
     * @param leadService 线索服务
     */
    public PublicInquiryController(ConsultationLeadService leadService) {
        this.leadService = leadService;
    }

    /**
     * 查询选项。
     *
     * @return 咨询选项
     */
    @GetMapping("/options")
    public InquiryDtos.InquiryOptions options() {
        return leadService.options();
    }

    /**
     * 查询来源作品集。
     *
     * @param collectionId 作品集ID
     * @return 来源作品集响应
     */
    @GetMapping("/source-collections/{collectionId}")
    public InquiryDtos.SourceCollectionResponse sourceCollection(@PathVariable Long collectionId) {
        return leadService.sourceCollection(collectionId);
    }

    /**
     * 创建公开咨询。
     *
     * @param request 创建咨询请求参数
     * @param servletRequest servlet请求
     * @return 咨询Receipt
     */
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public InquiryDtos.InquiryReceipt create(
            @Valid @RequestBody InquiryDtos.CreateInquiryRequest request,
            HttpServletRequest servletRequest
    ) {
        return leadService.create(request, clientIp(servletRequest));
    }

    private String clientIp(HttpServletRequest request) {
        String realIp = request.getHeader("X-Real-IP");
        if (realIp != null && !realIp.isBlank()) {
            return realIp.trim();
        }
        String forwarded = request.getHeader("X-Forwarded-For");
        return forwarded == null || forwarded.isBlank() ? request.getRemoteAddr() : forwarded.split(",")[0].trim();
    }
}
