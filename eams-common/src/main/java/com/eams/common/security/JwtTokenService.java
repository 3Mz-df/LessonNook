package com.eams.common.security;

import com.eams.common.context.UserContext;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.JwtParser;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import javax.crypto.SecretKey;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.Date;

/** 系统服务签发令牌，系统和课程服务用同一套规则校验。 */
@Component
public class JwtTokenService {
    private static final String BEARER_PREFIX = "Bearer ";
    private static final Duration TOKEN_LIFETIME = Duration.ofDays(7);

    private final SecretKey signingKey;
    private final JwtParser parser;

    public JwtTokenService(@Value("${eams.jwt.secret:}") String configuredSecret) {
        if (configuredSecret.isBlank()) {
            throw new IllegalStateException("请配置 EAMS_JWT_SECRET 或在用户目录的 .eams/jwt.properties 中设置 eams.jwt.secret");
        }
        byte[] keyBytes;
        try {
            keyBytes = Base64.getDecoder().decode(configuredSecret.trim());
        } catch (IllegalArgumentException e) {
            throw new IllegalStateException("JWT 签名密钥必须使用 Base64 编码");
        }
        if (keyBytes.length < 32) {
            throw new IllegalStateException("JWT 签名密钥解码后至少需要 32 字节");
        }
        this.signingKey = Keys.hmacShaKeyFor(keyBytes);
        this.parser = Jwts.parser().verifyWith(signingKey).build();
    }

    public String generateToken(Long userId, String username) {
        Instant now = Instant.now();
        return Jwts.builder()
                .subject(username)
                .claim("userId", userId)
                .issuedAt(Date.from(now))
                .expiration(Date.from(now.plus(TOKEN_LIFETIME)))
                .signWith(signingKey)
                .compact();
    }

    /** 请求头无效时返回 null，验证通过后取出当前用户身份。 */
    public UserContext.UserInfo authenticate(String authorization) {
        if (authorization == null || !authorization.regionMatches(true, 0, BEARER_PREFIX, 0, BEARER_PREFIX.length())) {
            return null;
        }
        try {
            String token = authorization.substring(BEARER_PREFIX.length()).trim();
            Claims claims = parser.parseSignedClaims(token).getPayload();
            Long userId = claims.get("userId", Long.class);
            String username = claims.getSubject();
            if (claims.getExpiration() == null || userId == null || userId <= 0 || username == null || username.isBlank()) {
                return null;
            }
            UserContext.UserInfo user = new UserContext.UserInfo();
            user.setUserId(userId);
            user.setUsername(username);
            return user;
        } catch (JwtException | IllegalArgumentException e) {
            return null;
        }
    }
}
