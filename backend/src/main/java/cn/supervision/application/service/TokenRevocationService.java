package cn.supervision.application.service;

import cn.supervision.application.port.in.TokenRevocationUseCase;
import cn.supervision.domain.port.RevokedTokenRepository;
import java.time.Instant;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class TokenRevocationService implements TokenRevocationUseCase {
    private final RevokedTokenRepository repository;
    public TokenRevocationService(RevokedTokenRepository repository) { this.repository = repository; }

    @Override
    @Transactional
    public void revoke(String tokenId, Long userId, Instant expiresAt) {
        repository.revoke(tokenId, userId, expiresAt);
    }

    @Override
    @Transactional(readOnly = true)
    public boolean isRevoked(String tokenId) {
        return repository.isRevoked(tokenId);
    }
}
