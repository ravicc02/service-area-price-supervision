package cn.supervision.application.port.in;
import java.time.Instant;
public interface TokenRevocationUseCase {
    void revoke(String tokenId, Long userId, Instant expiresAt);
    boolean isRevoked(String tokenId);
}
