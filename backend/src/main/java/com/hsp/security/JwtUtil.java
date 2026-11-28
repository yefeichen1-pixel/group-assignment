package com.hsp.security;

import com.hsp.common.BusinessException;
import com.hsp.common.enums.Role;
import com.hsp.config.AppProperties;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.ExpiredJwtException;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.springframework.stereotype.Component;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.util.Date;

/**
 * JWT 工具：生成与解析登录令牌（HS256 签名）。
 * 令牌中携带用户ID、角色和令牌版本号（ver）。用户修改或重置密码后版本号递增，
 * 旧令牌即使尚未过期也会被拦截器拒绝，实现“改密后强制重新登录”。
 */
@Component
public class JwtUtil {

    public static final String CLAIM_ROLE = "role";
    public static final String CLAIM_VERSION = "ver";

    private final SecretKey key;
    private final long expireMillis;

    public JwtUtil(AppProperties props) {
        this.key = Keys.hmacShaKeyFor(props.getJwt().getSecret().getBytes(StandardCharsets.UTF_8));
        this.expireMillis = props.getJwt().getExpireHours() * 3600_000L;
    }

    public String generate(Long userId, Role role, Integer tokenVersion) {
        Date now = new Date();
        return Jwts.builder()
                .subject(String.valueOf(userId))
                .claim(CLAIM_ROLE, role.name())
                .claim(CLAIM_VERSION, tokenVersion == null ? 0 : tokenVersion)
                .issuedAt(now)
                .expiration(new Date(now.getTime() + expireMillis))
                .signWith(key)
                .compact();
    }

    /** 解析 token，无效或过期时抛出 401 */
    public Claims parse(String token) {
        try {
            return Jwts.parser().verifyWith(key).build().parseSignedClaims(token).getPayload();
        } catch (ExpiredJwtException e) {
            throw BusinessException.unauthorized("登录已过期，请重新登录");
        } catch (JwtException | IllegalArgumentException e) {
            throw BusinessException.unauthorized("未登录或登录凭证无效");
        }
    }

    /** 读取令牌中的版本号；缺失视为无效 */
    public static int versionOf(Claims claims) {
        Object ver = claims.get(CLAIM_VERSION);
        return ver instanceof Number n ? n.intValue() : -1;
    }
}
