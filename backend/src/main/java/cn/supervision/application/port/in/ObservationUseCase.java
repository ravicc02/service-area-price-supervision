package cn.supervision.application.port.in;
import cn.supervision.application.dto.BehaviorObservation;
import cn.supervision.application.dto.BehaviorObservationView;
import cn.supervision.application.dto.LoginObservation;
import cn.supervision.application.dto.LoginObservationView;
import java.util.List;
public interface ObservationUseCase {
    /** 独立事务写入，埋点失败不影响业务（切面兜底）。 */
    void recordLogin(LoginObservation observation);
    void recordBehavior(BehaviorObservation observation);
    List<LoginObservationView> recentLogins(long actorId, int limit);
    List<BehaviorObservationView> recentBehaviors(long actorId, int limit);
}
