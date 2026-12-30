package cn.supervision.api.controller;

import cn.supervision.api.security.CurrentActorResolver;
import cn.supervision.api.security.JwtTokenService;
import cn.supervision.application.command.ChangePasswordCommand;
import cn.supervision.application.command.LoginCommand;
import cn.supervision.application.dto.LoginResponse;
import cn.supervision.application.dto.LoginResult;
import cn.supervision.application.dto.OkResponse;
import cn.supervision.application.dto.UserView;
import cn.supervision.application.observation.TrackLogin;
import cn.supervision.application.port.in.AuthenticationUseCase;
import jakarta.servlet.http.HttpServletRequest;
import java.util.Map;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api")
public class AuthenticationController {
    private final AuthenticationUseCase authentication;
    private final JwtTokenService tokens;
    private final CurrentActorResolver actors;

    public AuthenticationController(AuthenticationUseCase authentication, JwtTokenService tokens,
                                    CurrentActorResolver actors) {
        this.authentication = authentication;
        this.tokens = tokens;
        this.actors = actors;
    }

    @PostMapping("/auth/login")
    @TrackLogin
    public LoginResponse login(@RequestBody Map<String, Object> body) {
        LoginResult result = authentication.login(LoginCommand.from(body));
        String token = tokens.issue(result.userId(), result.username(), result.role(),
            result.tokenVersion());
        return new LoginResponse(token, result.user());
    }

    @PostMapping("/auth/change-password")
    public OkResponse changePassword(HttpServletRequest req, @RequestBody Map<String, Object> body) {
        authentication.changePassword(actors.requireActorId(req), ChangePasswordCommand.from(body));
        return OkResponse.of();
    }

    /** 退出只撤销当前 token 的 jti，重复退出成功，其他设备不受影响。 */
    @PostMapping("/auth/logout")
    @TrackLogin(action = TrackLogin.Action.LOGOUT)
    public OkResponse logout(HttpServletRequest req) {
        String header = req.getHeader("Authorization");
        tokens.revoke(header.substring(7).trim());
        return OkResponse.of();
    }

    @GetMapping("/me")
    public UserView me(HttpServletRequest req) {
        return authentication.me(actors.requireActorId(req));
    }
}
