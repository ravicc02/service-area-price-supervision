package cn.supervision.api.controller;

import cn.supervision.api.security.CurrentActorResolver;
import cn.supervision.application.dto.BehaviorObservationView;
import cn.supervision.application.dto.LoginObservationView;
import cn.supervision.application.port.in.ObservationUseCase;
import jakarta.servlet.http.HttpServletRequest;
import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** 管理员只读观察接口（登录日志/行为埋点，limit 1–200，非管理员 403）。 */
@RestController
@RequestMapping("/api/observability")
public class ObservationController {
    private final ObservationUseCase observations;
    private final CurrentActorResolver actors;

    public ObservationController(ObservationUseCase observations, CurrentActorResolver actors) {
        this.observations = observations;
        this.actors = actors;
    }

    @GetMapping("/logins")
    public List<LoginObservationView> logins(HttpServletRequest request,
                                             @RequestParam(defaultValue = "50") int limit) {
        return observations.recentLogins(actors.requireActorId(request), limit);
    }

    @GetMapping("/behaviors")
    public List<BehaviorObservationView> behaviors(HttpServletRequest request,
                                                   @RequestParam(defaultValue = "50") int limit) {
        return observations.recentBehaviors(actors.requireActorId(request), limit);
    }
}
