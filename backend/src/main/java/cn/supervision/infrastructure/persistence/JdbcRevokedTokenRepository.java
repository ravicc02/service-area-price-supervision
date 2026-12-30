package cn.supervision.infrastructure.persistence;

import cn.supervision.domain.port.RevokedTokenRepository;
import java.sql.Timestamp;
import java.time.Instant;
import java.time.LocalDateTime;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
public class JdbcRevokedTokenRepository implements RevokedTokenRepository {
    private final JdbcTemplate jdbc;
    public JdbcRevokedTokenRepository(JdbcTemplate jdbc) { this.jdbc = jdbc; }

    @Override public void revoke(String tokenId, Long userId, Instant expiresAt) {
        jdbc.update("DELETE FROM revoked_tokens WHERE expires_at<=?", Timestamp.from(Instant.now()));
        try {
            jdbc.update("INSERT INTO revoked_tokens(token_id,user_id,expires_at,created_at) VALUES(?,?,?,?)",
                tokenId, userId, Timestamp.from(expiresAt), JdbcSupport.ts(LocalDateTime.now()));
        } catch (DuplicateKeyException ignored) {
            // 重复退出：jti 已撤销，视为成功。
        }
    }
    @Override public boolean isRevoked(String tokenId) {
        Long n = jdbc.queryForObject("SELECT COUNT(*) FROM revoked_tokens WHERE token_id=?",
            Long.class, tokenId);
        return n != null && n > 0;
    }
}
