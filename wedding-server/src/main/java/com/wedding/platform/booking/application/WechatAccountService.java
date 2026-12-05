package com.wedding.platform.booking.application;
import com.wedding.platform.booking.payment.WechatProperties;
import com.wedding.platform.booking.persistence.*;
import com.wedding.platform.platform.audit.AuditLogService;
import com.wedding.platform.platform.security.JwtService;
import com.wedding.platform.platform.web.ApiException;
import com.wedding.platform.system.account.application.AccountService;
import com.wedding.platform.system.account.persistence.entity.*;
import com.wedding.platform.system.account.persistence.repository.*;
import com.wedding.platform.system.account.web.AccountDtos;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.time.Instant;
import java.util.*;
/** 微信账号业务服务，处理微信账号相关业务逻辑。 */
@Service
public class WechatAccountService {
    private final WechatLoginClient login;
    private final WechatProperties properties;
    private final WechatIdentityRepository identities;
    private final SystemUserRepository users;
    private final SystemRoleRepository roles;
    private final CustomerProfileRepository profiles;
    private final PasswordEncoder passwords;
    private final JwtService jwt;
    private final AccountService accounts;
    private final AuditLogService audit;
    /**
     * 构造微信账号服务。
     *
     * @param login 登录
     * @param properties 微信配置属性
     * @param identities 微信身份仓储
     * @param users 系统用户仓储
     * @param roles 角色
     * @param profiles 资料
     * @param passwords 密码编码器
     * @param jwt 登录用户 JWT
     * @param accounts 账号
     * @param audit 审计日志服务
     */
    public WechatAccountService(WechatLoginClient login, WechatProperties properties, WechatIdentityRepository identities,
        SystemUserRepository users, SystemRoleRepository roles, CustomerProfileRepository profiles, PasswordEncoder passwords,
        JwtService jwt, AccountService accounts, AuditLogService audit) {
        this.login=login;this.properties=properties;this.identities=identities;this.users=users;this.roles=roles;
        this.profiles=profiles;this.passwords=passwords;this.jwt=jwt;this.accounts=accounts;this.audit=audit;
    }
    /**
     * 登录。
     *
     * @param code 编码
     * @return 登录响应
     */
    @Transactional
    public AccountDtos.LoginResponse login(String code) {
        String openId=login.exchange(code);
        var identity=identities.findByAppIdAndOpenId(properties.getAppId(),openId).orElse(null);
        SystemUser user;
        if(identity==null) {
            user=new SystemUser();user.setAccountType("CUSTOMER");user.setAccountStatus("ACTIVE");
            user.setPasswordHash(passwords.encode(UUID.randomUUID().toString()));user.setDisplayName("微信客户");
            user.setMustChangePassword(false);user.setProfileCompleted(true);
            user.getRoles().add(roles.findByCodeAndStatus("CUSTOMER","ACTIVE").orElseThrow());users.saveAndFlush(user);
            var profile=new CustomerProfile();profile.setUserId(user.getId());profile.setNickname("微信客户");profiles.save(profile);
            identity=new WechatIdentity();identity.setAppId(properties.getAppId());identity.setOpenId(openId);identity.setUserId(user.getId());
            identities.saveAndFlush(identity);
        } else user=users.findById(identity.getUserId()).orElseThrow();
        if(Boolean.TRUE.equals(user.getDeleted()) || !"ACTIVE".equals(user.getAccountStatus()) || !"CUSTOMER".equals(user.getAccountType()))
            throw new ApiException(HttpStatus.FORBIDDEN,"ACCOUNT_DISABLED","客户账号已停用");
        user.setLastLoginAt(Instant.now());users.save(user);
        var token=jwt.issue(user,List.of());
        audit.record(user.getId(),"CUSTOMER","ACCOUNT","WECHAT_LOGIN","SYS_USER",user.getId(),null,null);
        return new AccountDtos.LoginResponse(token.value(),token.expiresAt(),accounts.getCurrentUser(user.getId()));
    }
}
