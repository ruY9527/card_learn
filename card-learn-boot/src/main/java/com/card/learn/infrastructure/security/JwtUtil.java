package com.card.learn.infrastructure.security;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Component;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.util.Date;
import java.util.UUID;
import java.util.concurrent.TimeUnit;

/**
 * JWT工具类
 * Token subject 仅含 username（保持 principal=String 的既有契约），
 * 附加 jti（用于登出黑名单）与 tv（token version，用于改密/注销后批量吊销）。
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class JwtUtil {

    public static final String TOKEN_VERSION_PREFIX = "user:tokenVersion:";
    public static final String TOKEN_BLACKLIST_PREFIX = "token:blacklist:";

    @Value("${jwt.secret}")
    private String secret;

    @Value("${jwt.expiration}")
    private Long expiration;

    private final RedisTemplate<String, Object> redisTemplate;

    private SecretKey getSigningKey() {
        return Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8));
    }

    /** 当前 token 版本号（默认 0） */
    public long currentTokenVersion(String username) {
        Object v = redisTemplate.opsForValue().get(TOKEN_VERSION_PREFIX + username);
        if (v == null) {
            return 0L;
        }
        try {
            return Long.parseLong(v.toString());
        } catch (NumberFormatException e) {
            return 0L;
        }
    }

    /** 吊销某用户当前全部 token（改密/注销时调用） */
    public void invalidateUserTokens(String username) {
        String key = TOKEN_VERSION_PREFIX + username;
        Object v = redisTemplate.opsForValue().get(key);
        long next = 1L;
        if (v != null) {
            try {
                next = Long.parseLong(v.toString()) + 1;
            } catch (NumberFormatException ignored) {
            }
        }
        redisTemplate.opsForValue().set(key, String.valueOf(next), 30, TimeUnit.DAYS);
    }

    /** 单 token 拉黑（登出时调用） */
    public void blacklistToken(String token, String jti) {
        if (jti == null || jti.isEmpty()) {
            return;
        }
        long ttlMs = expiration;
        try {
            ttlMs = getExpirationFromToken(token).getTime() - System.currentTimeMillis();
        } catch (Exception ignored) {
        }
        if (ttlMs <= 0) {
            return;
        }
        redisTemplate.opsForValue().set(TOKEN_BLACKLIST_PREFIX + jti, "1", ttlMs, TimeUnit.MILLISECONDS);
    }

    /** 是否已被拉黑 */
    public boolean isTokenBlacklisted(String jti) {
        return jti != null && Boolean.TRUE.equals(redisTemplate.hasKey(TOKEN_BLACKLIST_PREFIX + jti));
    }

    /** 生成Token */
    public String generateToken(String username) {
        Date now = new Date();
        Date expiryDate = new Date(now.getTime() + expiration);
        return Jwts.builder()
                .subject(username)
                .claim("jti", UUID.randomUUID().toString())
                .claim("tv", currentTokenVersion(username))
                .issuedAt(now)
                .expiration(expiryDate)
                .signWith(getSigningKey())
                .compact();
    }

    /** 从Token中获取用户名 */
    public String getUsernameFromToken(String token) {
        return parseClaims(token).getSubject();
    }

    /** 获取 jti */
    public String getJtiFromToken(String token) {
        Object jti = parseClaims(token).get("jti");
        return jti == null ? null : jti.toString();
    }

    /** 获取 token version；老 token 无该字段时返回 0 */
    public long getTokenVersionFromToken(String token) {
        Object tv = parseClaims(token).get("tv");
        if (tv == null) {
            return 0L;
        }
        try {
            return Long.parseLong(tv.toString());
        } catch (NumberFormatException e) {
            return 0L;
        }
    }

    /** 获取过期时间 */
    public Date getExpirationFromToken(String token) {
        return parseClaims(token).getExpiration();
    }

    private Claims parseClaims(String token) {
        return Jwts.parser()
                .verifyWith(getSigningKey())
                .build()
                .parseSignedClaims(token)
                .getPayload();
    }

    /** 验证Token是否有效 */
    public boolean validateToken(String token) {
        try {
            Jwts.parser()
                    .verifyWith(getSigningKey())
                    .build()
                    .parseSignedClaims(token);
            return true;
        } catch (io.jsonwebtoken.ExpiredJwtException e) {
            log.warn("JWT token已过期: {}", e.getMessage());
            return false;
        } catch (io.jsonwebtoken.security.SecurityException e) {
            log.warn("JWT签名验证失败: {}", e.getMessage());
            return false;
        } catch (io.jsonwebtoken.MalformedJwtException e) {
            log.warn("JWT格式无效: {}", e.getMessage());
            return false;
        } catch (Exception e) {
            log.warn("JWT验证失败: {}", e.getMessage());
            return false;
        }
    }
}
