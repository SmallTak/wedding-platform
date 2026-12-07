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
 * 生日彩蛋：生日当天每次打开首页都返回祝福语和赠送内容，供首页放礼花。
 * 积分仍按年只发一次。流水 reason 带年份（「生日积分奖励 2026」），
 * grantSystemReward 按 reason 去重；并发打开时先锁用户行串行化。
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
    private final BirthdayNotifyService notify;

    /**
     * 构造生日奖励服务。
     *
     * @param profiles 资料
     * @param users 系统用户仓储
     * @param accounts 账号
     * @param shop 商城
     * @param payConfig 支付配置
     * @param ledger 流水
     * @param notify 生日祝福与赠送文案
     */
    public BirthdayRewardService(CustomerProfileRepository profiles, SystemUserRepository users,
                                 AccountService accounts, ShopService shop, ShopPayConfigService payConfig,
                                 PointLedgerRepository ledger, BirthdayNotifyService notify) {
        this.profiles = profiles;
        this.users = users;
        this.accounts = accounts;
        this.shop = shop;
        this.payConfig = payConfig;
        this.ledger = ledger;
        this.notify = notify;
    }

    /** birthdayToday=今天是否生日；granted=本次是否刚发放；rewarded=今年积分是否已到账；points=配置积分；greeting/gift=首页文案。 */
    public record BirthdayStatus(boolean birthdayToday, boolean granted, boolean rewarded, int points,
                                 String greeting, String gift) {}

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
            return new BirthdayStatus(false, false, false, points, "", "");
        }
        String reason = REASON_PREFIX + " " + today.getYear();
        boolean already = ledger.existsByUserIdAndReason(userId, reason);
        boolean granted = false;
        if (!already && points > 0) {
            granted = shop.grantSystemReward(userId, points, reason);
        }
        return new BirthdayStatus(true, granted, already || granted, points,
                notify.homepageGreeting(), notify.homepageGift(points));
    }

    /** 登记的是阳历，生日按阴历月日过。表外日期退回阳历月日。 */
    static boolean isBirthday(LocalDate birthDate, LocalDate today) {
        return LunarDates.isBirthday(birthDate, today);
    }
}
