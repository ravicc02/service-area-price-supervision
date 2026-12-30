package cn.supervision.domain.port;

import java.time.Instant;

public interface RevokedTokenRepository {
    /** 幂等撤销单个 jti（重复退出成功），并清理已过期撤销行。 */
    void revoke(String tokenId, Long userId, Instant expiresAt);
    boolean isRevoked(String tokenId);
}
