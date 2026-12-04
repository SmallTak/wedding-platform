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

@RestController
@PreAuthorize("hasRole('ADMIN') and hasAuthority('/shop/products')")
public class AdminShopInquiryController {
    private final ShopInquiryService inquiries;

    public AdminShopInquiryController(ShopInquiryService inquiries) {
        this.inquiries = inquiries;
    }

    @GetMapping("/api/admin/shop/inquiries")
    public List<ShopInquiryDtos.InquiryResponse> list() {
        return inquiries.listAll();
    }

    @PutMapping("/api/admin/shop/inquiries/{id}/status")
    public ShopInquiryDtos.InquiryResponse status(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable long id,
            @Valid @RequestBody ShopInquiryDtos.StatusRequest request,
            HttpServletRequest servletRequest
    ) {
        return inquiries.updateStatus(userId(jwt), id, request.status(), clientIp(servletRequest));
    }

    @GetMapping("/api/admin/shop/notify-config")
    public ShopInquiryDtos.NotifyConfigResponse config() {
        return inquiries.notifyConfig();
    }

    @PutMapping("/api/admin/shop/notify-config")
    public ShopInquiryDtos.NotifyConfigResponse updateConfig(
            @AuthenticationPrincipal Jwt jwt,
            @Valid @RequestBody ShopInquiryDtos.NotifyConfigRequest request,
            HttpServletRequest servletRequest
    ) {
        return inquiries.updateNotifyConfig(userId(jwt), request, clientIp(servletRequest));
    }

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

    @GetMapping("/api/admin/shop/notify-receivers")
    public List<ShopInquiryDtos.ReceiverResponse> receivers() {
        return inquiries.listReceivers();
    }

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
