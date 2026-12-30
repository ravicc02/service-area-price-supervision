package cn.supervision.application.service;

import cn.supervision.application.dto.BehaviorObservation;
import cn.supervision.application.dto.BehaviorObservationView;
import cn.supervision.application.dto.LoginObservation;
import cn.supervision.application.dto.LoginObservationView;
import cn.supervision.application.port.in.ObservationUseCase;
import cn.supervision.domain.exception.BusinessException;
import cn.supervision.domain.model.Account;
import cn.supervision.domain.model.BehaviorEvent;
import cn.supervision.domain.model.LoginLog;
import cn.supervision.domain.port.ObservationRepository;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ObservationService implements ObservationUseCase {
    private final ObservationRepository repository;
    private final ScopeService scope;

    public ObservationService(ObservationRepository repository, ScopeService scope) {
        this.repository = repository;
        this.scope = scope;
    }

    @Override
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void recordLogin(LoginObservation log) {
        repository.appendLogin(new LoginLog(0, log.username(), log.action(), log.success(),
            log.failReason(), log.ip(), log.userAgent(), log.deviceType(), log.os(), log.browser(),
            log.sessionId(), log.channel(), log.durationMs(), log.requestId(), log.occurredAt()));
    }

    @Override
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void recordBehavior(BehaviorObservation event) {
        repository.appendBehavior(new BehaviorEvent(0, event.actorLogin(), event.eventName(),
            event.succeeded(), event.errorCode(), event.durationMs(), event.requestId(),
            event.properties(), event.occurredAt()));
    }

    @Override
    @Transactional(readOnly = true)
    public List<LoginObservationView> recentLogins(long actorId, int limit) {
        authorize(actorId, limit);
        return repository.recentLogins(limit).stream().map(log -> new LoginObservationView(
            log.id(), log.username(), log.action(), log.success(), log.failReason(), log.ip(),
            log.userAgent(), log.deviceType(), log.os(), log.browser(), log.sessionId(),
            log.channel(), log.durationMs(), log.requestId(), ViewMapper.fmt(log.occurredAt()))).toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<BehaviorObservationView> recentBehaviors(long actorId, int limit) {
        authorize(actorId, limit);
        return repository.recentBehaviors(limit).stream().map(event -> new BehaviorObservationView(
            event.id(), event.actorLogin(), event.eventName(), event.succeeded(), event.errorCode(),
            event.durationMs(), event.requestId(), event.properties(),
            ViewMapper.fmt(event.occurredAt()))).toList();
    }

    private void authorize(long actorId, int limit) {
        Account actor = scope.actor(actorId);
        if (!actor.isAdmin() || !actor.enabled())
            throw BusinessException.forbidden("仅系统管理员可查看观察日志");
        if (limit < 1 || limit > 200) throw BusinessException.bad("查询条数须在 1–200 之间");
    }
}
