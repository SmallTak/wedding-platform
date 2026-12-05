package com.wedding.platform.shop.web;

import com.wedding.platform.shop.application.BirthdayRewardService;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 小程序首页生日彩蛋：登录用户打开首页时调用，生日当天首次调用发放生日积分（幂等），
 * 返回是否生日、积分是否到账，供首页展示祝福文案。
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
