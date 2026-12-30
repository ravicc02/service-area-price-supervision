package cn.supervision.infrastructure.persistence;

import cn.supervision.domain.model.BehaviorEvent;
import cn.supervision.domain.model.LoginLog;
import cn.supervision.domain.port.ObservationRepository;
import java.util.List;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
public class JdbcObservationRepository implements ObservationRepository {
    private final JdbcTemplate jdbc;
    public JdbcObservationRepository(JdbcTemplate jdbc) { this.jdbc = jdbc; }

    @Override public void appendLogin(LoginLog log) {
        jdbc.update("INSERT INTO login_logs(username,action,success,fail_reason,ip,user_agent,"
            + "device_type,os,browser,session_id,channel,duration_ms,request_id,occurred_at) "
            + "VALUES(?,?,?,?,?,?,?,?,?,?,?,?,?,?)",
            log.username(), log.action(), log.success(), log.failReason(), log.ip(), log.userAgent(),
            log.deviceType(), log.os(), log.browser(), log.sessionId(), log.channel(),
            log.durationMs(), log.requestId(), JdbcSupport.ts(log.occurredAt()));
    }
    @Override public void appendBehavior(BehaviorEvent event) {
        jdbc.update("INSERT INTO behavior_events(actor_login,event_name,succeeded,error_code,"
            + "duration_ms,request_id,properties,occurred_at) VALUES(?,?,?,?,?,?,?,?)",
            event.actorLogin(), event.eventName(), event.succeeded(), event.errorCode(),
            event.durationMs(), event.requestId(), event.properties(),
            JdbcSupport.ts(event.occurredAt()));
    }
    @Override public List<LoginLog> recentLogins(int limit) {
        return jdbc.query("SELECT * FROM login_logs ORDER BY occurred_at DESC,id DESC LIMIT ?",
            (rs, n) -> new LoginLog(rs.getLong("id"), rs.getString("username"), rs.getString("action"),
                rs.getBoolean("success"), rs.getString("fail_reason"), rs.getString("ip"),
                rs.getString("user_agent"), rs.getString("device_type"), rs.getString("os"),
                rs.getString("browser"), rs.getString("session_id"), rs.getString("channel"),
                rs.getLong("duration_ms"), rs.getString("request_id"),
                JdbcSupport.ldt(rs, "occurred_at")), limit);
    }
    @Override public List<BehaviorEvent> recentBehaviors(int limit) {
        return jdbc.query("SELECT * FROM behavior_events ORDER BY occurred_at DESC,id DESC LIMIT ?",
            (rs, n) -> new BehaviorEvent(rs.getLong("id"), rs.getString("actor_login"),
                rs.getString("event_name"), rs.getBoolean("succeeded"), rs.getString("error_code"),
                rs.getLong("duration_ms"), rs.getString("request_id"), rs.getString("properties"),
                JdbcSupport.ldt(rs, "occurred_at")), limit);
    }
}
