package com.wedding.platform.shop.web;

import com.wedding.platform.shop.application.BirthdayRewardService;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 小程序首页生日：登录用户每次进入首页调用。生日当天返回祝福语和赠送内容，供首页放礼花。
 * 积分按年幂等，同一年只发放一次。
 */
@RestController
@RequestMapping("/api/customer/birthday")
@PreAuthorize("hasRole('CUSTOMER')")
public class CustomerBirthdayController {
    private final BirthdayRewardService service;

    /**
     * 构造客户生日控制器。
     *
     * @param service 生日奖励服务
     */
    public CustomerBirthdayController(BirthdayRewardService service) {
        this.service = service;
    }

    /**
     * 领取客户生日。
     *
     * @param jwt 登录用户 JWT
     * @return 生日状态
     */
    @PostMapping("/claim")
    public BirthdayRewardService.BirthdayStatus claim(@AuthenticationPrincipal Jwt jwt) {
        return service.claim(Long.valueOf(jwt.getClaimAsString("uid")));
    }
}
