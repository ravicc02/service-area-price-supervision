package cn.supervision.api.security;

import cn.supervision.application.port.in.TokenRevocationUseCase;
import cn.supervision.domain.exception.BusinessException;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Date;
import java.util.UUID;
import javax.crypto.SecretKey;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

/**
 * JWT 签发与校验：带 jti 与 token_version（tv）。
 * 退出按 jti 持久化撤销；改密/停用/启用递增 token_version 使旧 token 全部失效。
 * 非演示模式必须通过 JWT_SECRET 提供至少 32 字节密钥；
 * 仅演示模式（SEED_DEMO=true）未提供时使用内置演示密钥，提供了仍校验长度。
 */
@Service
public class JwtTokenService {
    private static final String DEMO_SECRET = "demo-only-secret-do-not-use-in-production-0123456789";
    private final SecretKey key;
    private final long ttlHours;
    private final TokenRevocationUseCase revocations;

    public JwtTokenService(@Value("${app.jwt.secret:}") String secret,
                           @Value("${app.token-ttl-hours:12}") long ttlHours,
                           @Value("${app.seed-demo:false}") boolean seedDemo,
                           TokenRevocationUseCase revocations) {
        String effective = secret == null ? "" : secret;
        if (effective.isBlank()) {
            if (!seedDemo)
                throw new IllegalStateException(
                    "产品模式必须通过 JWT_SECRET 提供至少 32 字节的随机密钥");
            effective = DEMO_SECRET;
        }
        if (effective.getBytes(StandardCharsets.UTF_8).length < 32)
            throw new IllegalStateException("JWT_SECRET 至少需要 32 字节");
        this.key = Keys.hmacShaKeyFor(effective.getBytes(StandardCharsets.UTF_8));
        this.ttlHours = ttlHours;
        this.revocations = revocations;
    }

    public String issue(long userId, String username, String role, int tokenVersion) {
        Date now = new Date();
        return Jwts.builder()
            .id(UUID.randomUUID().toString())
            .subject(String.valueOf(userId))
            .claim("username", username)
            .claim("role", role)
            .claim("tv", tokenVersion)
            .issuedAt(now)
            .expiration(new Date(now.getTime() + ttlHours * 3600_000L))
            .signWith(key)
            .compact();
    }

    /** 仅验签解析（不查撤销表），退出幂等处理用。 */
    public Identity parse(String token) {
        Claims claims = Jwts.parser().verifyWith(key).build().parseSignedClaims(token).getPayload();
        Number tv = claims.get("tv", Number.class);
        if (claims.getId() == null || claims.getSubject() == null || claims.getExpiration() == null
            || tv == null)
            throw BusinessException.unauthorized("令牌已失效，请重新登录");
        return new Identity(Long.parseLong(claims.getSubject()),
            claims.get("username", String.class), tv.longValue(), claims.getId(),
            claims.getExpiration().toInstant());
    }

    /** 验签 + 撤销检查，受保护接口用。 */
    public Identity identity(String token) {
        Identity identity = parse(token);
        if (revocations.isRevoked(identity.tokenId()))
            throw BusinessException.unauthorized("令牌已失效");
        return identity;
    }

    public void revoke(String token) {
        Identity identity = parse(token);
        revocations.revoke(identity.tokenId(), identity.userId(), identity.expiresAt());
    }

    /** 会话标识脱敏：日志只存首尾片段，不存完整 jti。 */
    public static String maskSessionId(String tokenId) {
        if (tokenId == null) return null;
        if (tokenId.length() <= 12) return tokenId.substring(0, Math.min(4, tokenId.length())) + "…";
        return tokenId.substring(0, 8) + "…" + tokenId.substring(tokenId.length() - 4);
    }

    public record Identity(long userId, String username, long tokenVersion, String tokenId,
                           Instant expiresAt) {}
}
