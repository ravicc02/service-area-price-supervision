package cn.supervision.infrastructure.persistence;

import cn.supervision.domain.model.Notification;
import cn.supervision.domain.port.NotificationRepository;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
public class JdbcNotificationRepository implements NotificationRepository {
    private final JdbcTemplate jdbc;
    public JdbcNotificationRepository(JdbcTemplate jdbc) { this.jdbc = jdbc; }

    @Override public void insert(long userId, String title, String content, Long ticketId) {
        jdbc.update("INSERT INTO notifications(user_id,title,content,ticket_id,is_read,created_at) "
            + "VALUES(?,?,?,?,FALSE,?)", userId, title, content, ticketId,
            JdbcSupport.ts(LocalDateTime.now()));
    }
    @Override public List<Notification> listByUser(long userId, int limit) {
        return jdbc.query("SELECT * FROM notifications WHERE user_id=? ORDER BY id DESC LIMIT ?",
            (rs, n) -> new Notification(rs.getLong("id"), rs.getLong("user_id"), rs.getString("title"),
                rs.getString("content"), JdbcSupport.lng(rs, "ticket_id"), rs.getBoolean("is_read"),
                JdbcSupport.ldt(rs, "created_at")), userId, limit);
    }
    @Override public int markRead(long id, long userId) {
        return jdbc.update("UPDATE notifications SET is_read=TRUE WHERE id=? AND user_id=?", id, userId);
    }
    @Override public List<Long> enabledUserIdsOfStore(long storeId) {
        return jdbc.queryForList("SELECT id FROM app_users WHERE store_id=? AND enabled=TRUE",
            Long.class, storeId);
    }
    @Override public List<Long> enabledRegulatorIds(long regionId) {
        return jdbc.queryForList(
            "SELECT id FROM app_users WHERE role='REGULATOR' AND region_id=? AND enabled=TRUE",
            Long.class, regionId);
    }
    @Override public Optional<Long> firstEnabledUserOfStore(long storeId) {
        return jdbc.queryForList(
            "SELECT id FROM app_users WHERE store_id=? AND enabled=TRUE ORDER BY id LIMIT 1",
            Long.class, storeId).stream().findFirst();
    }
    @Override public Optional<String> displayNameOf(long userId) {
        return jdbc.queryForList("SELECT display_name FROM app_users WHERE id=?", String.class, userId)
            .stream().findFirst();
    }
}
