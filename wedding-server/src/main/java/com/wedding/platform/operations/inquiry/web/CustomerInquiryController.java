package com.wedding.platform.operations.inquiry.web;

import com.wedding.platform.operations.inquiry.application.CustomerInquiryService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

/** 客户咨询接口控制器，提供客户咨询相关的 HTTP 接口。 */
@RestController
@RequestMapping("/api/customer/inquiries")
@PreAuthorize("hasRole('CUSTOMER')")
public class CustomerInquiryController {
    private final CustomerInquiryService service;
    /**
     * 构造客户咨询控制器。
     *
     * @param service 客户咨询服务
     */
    public CustomerInquiryController(CustomerInquiryService service){this.service=service;}
    /**
     * 创建客户咨询。
     *
     * @param jwt 登录用户 JWT
     * @param body 请求体
     * @param request HTTP 请求
     * @return 咨询
     */
    @PostMapping @ResponseStatus(HttpStatus.CREATED)
    public CustomerInquiryDtos.Inquiry create(@AuthenticationPrincipal Jwt jwt,@Valid @RequestBody CustomerInquiryDtos.Create body,
                                             HttpServletRequest request){return service.create(id(jwt),body,request.getRemoteAddr());}
    /**
     * 分页查询客户咨询列表。
     *
     * @param jwt 登录用户 JWT
     * @param page 页码（从 0 开始）
     * @param size 每页条数
     * @return 咨询分页结果
     */
    @GetMapping
    public CustomerInquiryDtos.InquiryPage list(@AuthenticationPrincipal Jwt jwt,@RequestParam(defaultValue="0") int page,
                                               @RequestParam(defaultValue="20") int size){return service.list(id(jwt),page,size);}
    /**
     * 查询客户咨询详情。
     *
     * @param jwt 登录用户 JWT
     * @param inquiryId 咨询ID
     * @return 咨询
     */
    @GetMapping("/{inquiryId}")
    public CustomerInquiryDtos.Inquiry detail(@AuthenticationPrincipal Jwt jwt,@PathVariable Long inquiryId){return service.detail(id(jwt),inquiryId);}
    private Long id(Jwt jwt){return Long.valueOf(jwt.getClaimAsString("uid"));}
}
