package com.wedding.platform.shop.application;

import com.wedding.platform.platform.web.ApiException;
import com.wedding.platform.shop.persistence.PointLedgerRepository;
import com.wedding.platform.system.account.application.AccountService;
import com.wedding.platform.system.account.persistence.repository.CustomerProfileRepository;
import com.wedding.platform.system.account.persistence.repository.SystemUserRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.ZoneId;

/**
 * 生日彩蛋：生日当天首次打开小程序时发放生日积分（后台可配，默认 20 分）。
 * 幂等：流水 reason 带年份（「生日积分奖励 2026」），grantSystemReward 按 reason 去重，
 * 同一年只发一次；并发打开时先锁用户行串行化，避免重复发放。
 */
@Service
public class BirthdayRewardService {
    private static final ZoneId ZONE = ZoneId.of("Asia/Shanghai");
    static final String REASON_PREFIX = "生日积分奖励";

    private final CustomerProfileRepository profiles;
    private final SystemUserRepository users;
    private final AccountService accounts;
    private final ShopService shop;
    private final ShopPayConfigService payConfig;
    private final PointLedgerRepository ledger;

    /**
     * 构造生日奖励服务。
     *
     * @param profiles 资料
     * @param users 系统用户仓储
     * @param accounts 账号
     * @param shop 商城
     * @param payConfig 支付配置
     * @param ledger 流水
     */
    public BirthdayRewardService(CustomerProfileRepository profiles, SystemUserRepository users,
                                 AccountService accounts, ShopService shop, ShopPayConfigService payConfig,
                                 PointLedgerRepository ledger) {
        this.profiles = profiles;
        this.users = users;
        this.accounts = accounts;
        this.shop = shop;
        this.payConfig = payConfig;
        this.ledger = ledger;
    }

    /** birthdayToday=今天是否生日；granted=本次调用是否刚发放；rewarded=今年生日积分是否已到账；points=配置的生日积分。 */
    public record BirthdayStatus(boolean birthdayToday, boolean granted, boolean rewarded, int points) {}

    /**
     * 领取生日奖励。
     *
     * @param userId 用户ID
     * @return 生日状态
     */
    @Transactional
    public BirthdayStatus claim(long userId) {
        users.lockById(userId).orElseThrow(() -> new ApiException(HttpStatus.UNAUTHORIZED, "ACCOUNT_NOT_FOUND", "请重新登录"));
        accounts.getUser(userId);
        int points = payConfig.birthdayPoints();
        LocalDate birthDate = profiles.findById(userId).map(p -> p.getBirthDate()).orElse(null);
        LocalDate today = LocalDate.now(ZONE);
        if (!isBirthday(birthDate, today)) {
            return new BirthdayStatus(false, false, false, points);
        }
        String reason = REASON_PREFIX + " " + today.getYear();
        boolean already = ledger.existsByUserIdAndReason(userId, reason);
        boolean granted = false;
        if (!already && points > 0) {
            granted = shop.grantSystemReward(userId, points, reason);
        }
        return new BirthdayStatus(true, granted, already || granted, points);
    }

    /** 生日判断：月日相同；2 月 29 日出生的人在平年按 2 月 28 日算。 */
    static boolean isBirthday(LocalDate birthDate, LocalDate today) {
        if (birthDate == null) return false;
        if (birthDate.getMonth() == today.getMonth() && birthDate.getDayOfMonth() == today.getDayOfMonth()) return true;
        return birthDate.getMonthValue() == 2 && birthDate.getDayOfMonth() == 29
                && today.getMonthValue() == 2 && today.getDayOfMonth() == 28 && !today.isLeapYear();
    }
}
