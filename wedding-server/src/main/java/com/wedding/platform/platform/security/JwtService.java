package com.wedding.platform.platform.security;

import com.wedding.platform.system.account.persistence.entity.SystemUser;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

/** JWT业务服务，处理JWT相关业务逻辑。 */
@Service
public class JwtService {

    private final JwtEncoder jwtEncoder;
    private final String issuer;
    private final Duration ttl;

    /**
     * 构造JWT服务。
     *
     * @param jwtEncoder JWT编码器
     * @param issuer 字符串
     * @param ttl 时长
     */
    public JwtService(
            JwtEncoder jwtEncoder,
            @Value("${app.security.jwt.issuer}") String issuer,
            @Value("${app.security.jwt.ttl}") Duration ttl
    ) {
        this.jwtEncoder = jwtEncoder;
        this.issuer = issuer;
        this.ttl = ttl;
    }

    /**
     * 发放JWT。
     *
     * @param user 用户
     * @param permissions 权限
     * @return Issued令牌
     */
    public IssuedToken issue(SystemUser user, List<String> permissions) {
        Instant issuedAt = Instant.now();
        Instant expiresAt = issuedAt.plus(ttl);
        java.util.TreeSet<String> roleSet = new java.util.TreeSet<>(
                user.getRoles().stream().map(role -> role.getCode()).toList());
        // 后台账号补 ADMIN 基础角色，满足各模块接口 hasRole('ADMIN')；权限仍只来自所绑角色。
        if ("ADMIN".equals(user.getAccountType())) roleSet.add("ADMIN");
        List<String> roles = List.copyOf(roleSet);

        JwtClaimsSet claims = JwtClaimsSet.builder()
                .issuer(issuer)
                .subject(user.getMobile() == null ? "user:" + user.getId() : user.getMobile())
                .issuedAt(issuedAt)
                .expiresAt(expiresAt)
                .id(UUID.randomUUID().toString())
                .claim("uid", user.getId().toString())
                .claim("accountType", user.getAccountType())
                .claim("roles", roles)
                .claim("permissions", permissions)
                .build();

        JwsHeader header = JwsHeader.with(MacAlgorithm.HS256).build();
        String value = jwtEncoder.encode(JwtEncoderParameters.from(header, claims)).getTokenValue();
        return new IssuedToken(value, expiresAt);
    }

    /**
     * Issued令牌记录。
     *
     * @param value 字符串
     * @param expiresAt 过期时间
     */
    public record IssuedToken(String value, Instant expiresAt) {
    }
}
