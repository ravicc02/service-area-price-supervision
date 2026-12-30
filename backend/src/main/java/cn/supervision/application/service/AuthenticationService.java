package cn.supervision.application.service;

import cn.supervision.application.command.ChangePasswordCommand;
import cn.supervision.application.command.LoginCommand;
import cn.supervision.application.dto.LoginResult;
import cn.supervision.application.dto.UserView;
import cn.supervision.application.port.in.AuthenticationUseCase;
import cn.supervision.domain.exception.BusinessException;
import cn.supervision.domain.model.Account;
import cn.supervision.domain.port.AccountRepository;
import cn.supervision.domain.port.OrgRepository;
import cn.supervision.domain.port.PasswordHasher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AuthenticationService implements AuthenticationUseCase {
    private final AccountRepository accounts;
    private final OrgRepository org;
    private final PasswordHasher hasher;
    private final ScopeService scope;

    public AuthenticationService(AccountRepository accounts, OrgRepository org, PasswordHasher hasher,
                                 ScopeService scope) {
        this.accounts = accounts;
        this.org = org;
        this.hasher = hasher;
        this.scope = scope;
    }

    @Override
    @Transactional
    public LoginResult login(LoginCommand command) {
        Account account = accounts.findByUsernameForUpdate(command.username()).orElse(null);
        if (account == null || !hasher.matches(command.password(), account.passwordHash()))
            throw BusinessException.unauthorized("用户名或密码错误");
        if (!account.enabled()) throw BusinessException.forbidden("账号已停用");
        return new LoginResult(account.id(), account.username(), account.role(), account.tokenVersion(),
            userView(account, null));
    }

    @Override
    @Transactional
    public void changePassword(long actorId, ChangePasswordCommand command) {
        if (command.newPassword().length() < 6) throw BusinessException.bad("新密码至少 6 位");
        Account account = accounts.findByIdForUpdate(actorId)
            .orElseThrow(() -> BusinessException.unauthorized("账号不存在"));
        if (!hasher.matches(command.oldPassword(), account.passwordHash()))
            throw BusinessException.unauthorized("原密码错误");
        accounts.updatePasswordAndBumpTokenVersion(actorId, hasher.hash(command.newPassword()));
    }

    @Override
    @Transactional(readOnly = true)
    public UserView me(long actorId) {
        return userView(scope.actor(actorId), null);
    }

    UserView userView(Account u, Boolean enabled) {
        String regionName = u.regionId() == null ? null
            : org.regionById(u.regionId()).map(r -> r.name()).orElse(null);
        String storeName = u.storeId() == null ? null
            : org.storeById(u.storeId()).map(s -> s.name()).orElse(null);
        return ViewMapper.user(u, regionName, storeName, enabled);
    }
}
