package cn.supervision.api.controller;

import cn.supervision.api.security.CurrentActorResolver;
import cn.supervision.application.command.UserCommand;
import cn.supervision.application.dto.OkResponse;
import cn.supervision.application.dto.UserView;
import cn.supervision.application.port.in.UserAdminUseCase;
import jakarta.servlet.http.HttpServletRequest;
import java.util.List;
import java.util.Map;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api")
public class UserAdminController {
    private final UserAdminUseCase users;
    private final CurrentActorResolver actors;

    public UserAdminController(UserAdminUseCase users, CurrentActorResolver actors) {
        this.users = users;
        this.actors = actors;
    }

    @GetMapping("/users")
    public List<UserView> users(HttpServletRequest req) {
        return users.users(actors.requireActorId(req));
    }

    @PostMapping("/users")
    public UserView createUser(HttpServletRequest req, @RequestBody Map<String, Object> body) {
        return users.createUser(actors.requireActorId(req), UserCommand.from(body));
    }

    @PostMapping("/users/{id}/disable")
    public OkResponse disableUser(HttpServletRequest req, @PathVariable long id) {
        users.disableUser(actors.requireActorId(req), id);
        return OkResponse.of();
    }

    @PostMapping("/users/{id}/enable")
    public OkResponse enableUser(HttpServletRequest req, @PathVariable long id) {
        users.enableUser(actors.requireActorId(req), id);
        return OkResponse.of();
    }
}
