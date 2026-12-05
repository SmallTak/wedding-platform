package com.wedding.platform.shop.web;

import com.wedding.platform.shop.application.ShopInquiryService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** 管理端商城咨询接口控制器，提供管理端商城咨询相关的 HTTP 接口。 */
@RestController
@PreAuthorize("hasRole('ADMIN') and hasAuthority('/shop/products')")
public class AdminShopInquiryController {
    private final ShopInquiryService inquiries;

    /**
     * 构造管理端商城咨询控制器。
     *
     * @param inquiries 咨询
     */
    public AdminShopInquiryController(ShopInquiryService inquiries) {
        this.inquiries = inquiries;
    }

    /**
     * 分页查询管理端商城咨询列表。
     *
     * @return 咨询响应列表
     */
    @GetMapping("/api/admin/shop/inquiries")
    public List<ShopInquiryDtos.InquiryResponse> list() {
        return inquiries.listAll();
    }

    /**
     * 查询状态。
     *
     * @param jwt 登录用户 JWT
     * @param id ID
     * @param request 状态请求参数
     * @param servletRequest servlet请求
     * @return 咨询响应
     */
    @PutMapping("/api/admin/shop/inquiries/{id}/status")
    public ShopInquiryDtos.InquiryResponse status(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable long id,
            @Valid @RequestBody ShopInquiryDtos.StatusRequest request,
            HttpServletRequest servletRequest
    ) {
        return inquiries.updateStatus(userId(jwt), id, request.status(), clientIp(servletRequest));
    }

    /**
     * 获取管理端商城咨询配置。
     *
     * @return 通知配置响应
     */
    @GetMapping("/api/admin/shop/notify-config")
    public ShopInquiryDtos.NotifyConfigResponse config() {
        return inquiries.notifyConfig();
    }

    /**
     * 更新配置。
     *
     * @param jwt 登录用户 JWT
     * @param request 通知配置请求参数
     * @param servletRequest servlet请求
     * @return 通知配置响应
     */
    @PutMapping("/api/admin/shop/notify-config")
    public ShopInquiryDtos.NotifyConfigResponse updateConfig(
            @AuthenticationPrincipal Jwt jwt,
            @Valid @RequestBody ShopInquiryDtos.NotifyConfigRequest request,
            HttpServletRequest servletRequest
    ) {
        return inquiries.updateNotifyConfig(userId(jwt), request, clientIp(servletRequest));
    }

    /**
     * 发送通知Qr编码。
     *
     * @param jwt 登录用户 JWT
     * @param servletRequest servlet请求
     * @return byte响应
     */
    @GetMapping("/api/admin/shop/notify-qrcode")
    public ResponseEntity<byte[]> notifyQrCode(
            @AuthenticationPrincipal Jwt jwt,
            HttpServletRequest servletRequest
    ) {
        byte[] image = inquiries.notifyQrCode(userId(jwt), clientIp(servletRequest));
        return ResponseEntity.ok()
                .cacheControl(CacheControl.noStore())
                .contentType(imageMediaType(image))
                .body(image);
    }

    private MediaType imageMediaType(byte[] image) {
        if (image.length >= 2 && (image[0] & 0xFF) == 0xFF && (image[1] & 0xFF) == 0xD8) {
            return MediaType.IMAGE_JPEG;
        }
        return MediaType.IMAGE_PNG;
    }

    /**
     * 查询接收人。
     *
     * @return 接收人响应列表
     */
    @GetMapping("/api/admin/shop/notify-receivers")
    public List<ShopInquiryDtos.ReceiverResponse> receivers() {
        return inquiries.listReceivers();
    }

    /**
     * 删除接收人。
     *
     * @param jwt 登录用户 JWT
     * @param id ID
     * @param servletRequest servlet请求
     */
    @DeleteMapping("/api/admin/shop/notify-receivers/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void removeReceiver(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable long id,
            HttpServletRequest servletRequest
    ) {
        inquiries.removeReceiver(userId(jwt), id, clientIp(servletRequest));
    }

    private long userId(Jwt jwt) {
        return Long.parseLong(jwt.getClaimAsString("uid"));
    }

    private String clientIp(HttpServletRequest request) {
        String forwarded = request.getHeader("X-Forwarded-For");
        return forwarded == null || forwarded.isBlank() ? request.getRemoteAddr() : forwarded.split(",")[0].trim();
    }
}
