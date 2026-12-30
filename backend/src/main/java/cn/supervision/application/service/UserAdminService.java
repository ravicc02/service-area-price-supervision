package cn.supervision.application.service;

import cn.supervision.application.command.UserCommand;
import cn.supervision.application.dto.UserView;
import cn.supervision.application.port.in.UserAdminUseCase;
import cn.supervision.domain.exception.BusinessException;
import cn.supervision.domain.policy.AccessPolicy;
import cn.supervision.domain.port.AccountRepository;
import cn.supervision.domain.port.PasswordHasher;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class UserAdminService implements UserAdminUseCase {
    private final AccountRepository accounts;
    private final PasswordHasher hasher;
    private final ScopeService scope;
    private final AuthenticationService authentication;

    public UserAdminService(AccountRepository accounts, PasswordHasher hasher, ScopeService scope,
                            AuthenticationService authentication) {
        this.accounts = accounts;
        this.hasher = hasher;
        this.scope = scope;
        this.authentication = authentication;
    }

    @Override
    @Transactional(readOnly = true)
    public List<UserView> users(long actorId) {
        AccessPolicy.requireAdmin(scope.actor(actorId));
        return accounts.listAll().stream()
            .map(u -> authentication.userView(u, u.enabled())).toList();
    }

    @Override
    @Transactional
    public UserView createUser(long actorId, UserCommand command) {
        AccessPolicy.requireAdmin(scope.actor(actorId));
        if (!List.of("ADMIN", "REGULATOR", "STORE", "INSPECTOR").contains(command.role()))
            throw BusinessException.bad("role 不合法");
        if (command.password().length() < 6) throw BusinessException.bad("密码至少 6 位");
        if (accounts.findByUsername(command.username()).isPresent())
            throw BusinessException.conflict("用户名已存在");
        if ("REGULATOR".equals(command.role()) && command.regionId() == null)
            throw BusinessException.bad("监管员须绑定片区");
        if ("STORE".equals(command.role()) && command.storeId() == null)
            throw BusinessException.bad("门店经办人须绑定门店");
        List<Long> storeIds = command.storeIds();
        if ("INSPECTOR".equals(command.role()) && storeIds.isEmpty() && command.storeId() != null)
            storeIds = List.of(command.storeId());
        long id = accounts.insert(command.username(), hasher.hash(command.password()),
            command.displayName() != null ? command.displayName() : command.username(),
            command.role(), command.regionId(), command.storeId(), true);
        for (Long sid : storeIds) accounts.addUserStore(id, sid);
        return authentication.userView(accounts.findById(id).orElseThrow(), null);
    }

    @Override
    @Transactional
    public void disableUser(long actorId, long userId) {
        AccessPolicy.requireAdmin(scope.actor(actorId));
        accounts.findById(userId).orElseThrow(() -> BusinessException.notFound("用户不存在"));
        accounts.setEnabledAndBumpTokenVersion(userId, false);
    }

    @Override
    @Transactional
    public void enableUser(long actorId, long userId) {
        AccessPolicy.requireAdmin(scope.actor(actorId));
        accounts.findById(userId).orElseThrow(() -> BusinessException.notFound("用户不存在"));
        accounts.setEnabledAndBumpTokenVersion(userId, true);
    }
}
