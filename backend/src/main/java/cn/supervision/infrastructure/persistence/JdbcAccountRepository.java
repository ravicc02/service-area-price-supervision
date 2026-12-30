package cn.supervision.infrastructure.persistence;

import cn.supervision.domain.model.Account;
import cn.supervision.domain.port.AccountRepository;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;
import java.util.Optional;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
public class JdbcAccountRepository implements AccountRepository {
    private final JdbcTemplate jdbc;
    public JdbcAccountRepository(JdbcTemplate jdbc) { this.jdbc = jdbc; }

    private Account map(ResultSet rs) throws SQLException {
        long id = rs.getLong("id");
        List<Long> storeIds = jdbc.queryForList(
            "SELECT store_id FROM user_stores WHERE user_id=? ORDER BY store_id", Long.class, id);
        return new Account(id, rs.getString("username"), rs.getString("password_hash"),
            rs.getString("display_name"), rs.getString("role"),
            JdbcSupport.lng(rs, "region_id"), JdbcSupport.lng(rs, "store_id"), storeIds,
            rs.getBoolean("must_change"), rs.getBoolean("enabled"), rs.getInt("token_version"));
    }

    private Optional<Account> one(String sql, Object... args) {
        List<Account> rows = jdbc.query(sql, (rs, n) -> map(rs), args);
        return rows.isEmpty() ? Optional.empty() : Optional.of(rows.get(0));
    }

    @Override public Optional<Account> findById(long id) {
        return one("SELECT * FROM app_users WHERE id=?", id);
    }
    @Override public Optional<Account> findByUsername(String username) {
        return one("SELECT * FROM app_users WHERE username=?", username);
    }
    @Override public Optional<Account> findByUsernameForUpdate(String username) {
        return one("SELECT * FROM app_users WHERE username=? FOR UPDATE", username);
    }
    @Override public Optional<Account> findByIdForUpdate(long id) {
        return one("SELECT * FROM app_users WHERE id=? FOR UPDATE", id);
    }
    @Override public List<Account> listAll() {
        return jdbc.query("SELECT * FROM app_users ORDER BY id", (rs, n) -> map(rs));
    }
    @Override public long count() {
        Long n = jdbc.queryForObject("SELECT COUNT(*) FROM app_users", Long.class);
        return n == null ? 0 : n;
    }
    @Override public long insert(String username, String passwordHash, String displayName, String role,
                                 Long regionId, Long storeId, boolean mustChange) {
        return JdbcSupport.insert(jdbc,
            "INSERT INTO app_users(username,password_hash,display_name,role,region_id,store_id,"
                + "must_change,enabled,token_version) VALUES(?,?,?,?,?,?,?,TRUE,0)",
            username, passwordHash, displayName, role, regionId, storeId, mustChange);
    }
    @Override public void addUserStore(long userId, long storeId) {
        Long n = jdbc.queryForObject(
            "SELECT COUNT(*) FROM user_stores WHERE user_id=? AND store_id=?", Long.class, userId, storeId);
        if (n == null || n == 0)
            jdbc.update("INSERT INTO user_stores(user_id,store_id) VALUES(?,?)", userId, storeId);
    }
    @Override public void updatePasswordAndBumpTokenVersion(long id, String passwordHash) {
        jdbc.update("UPDATE app_users SET password_hash=?,must_change=FALSE,"
            + "token_version=token_version+1 WHERE id=?", passwordHash, id);
    }
    @Override public void setEnabledAndBumpTokenVersion(long id, boolean enabled) {
        jdbc.update("UPDATE app_users SET enabled=?,token_version=token_version+1 WHERE id=?",
            enabled, id);
    }
}
