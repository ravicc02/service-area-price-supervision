package cn.supervision.domain.port;

import cn.supervision.domain.model.BehaviorEvent;
import cn.supervision.domain.model.LoginLog;
import java.util.List;

public interface ObservationRepository {
    void appendLogin(LoginLog log);
    void appendBehavior(BehaviorEvent event);
    List<LoginLog> recentLogins(int limit);
    List<BehaviorEvent> recentBehaviors(int limit);
}
