package cn.supervision.application.service;

import cn.supervision.application.dto.ActorView;
import cn.supervision.application.port.in.SessionUseCase;
import cn.supervision.domain.exception.BusinessException;
import cn.supervision.domain.model.Account;
import cn.supervision.domain.port.AccountRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class SessionService implements SessionUseCase {
    private final AccountRepository accounts;
    public SessionService(AccountRepository accounts) { this.accounts = accounts; }

    @Override
    @Transactional(readOnly = true)
    public ActorView authenticate(long userId, long tokenVersion) {
        Account account = accounts.findById(userId)
            .orElseThrow(() -> BusinessException.unauthorized("账号不存在"));
        if (!account.enabled()) throw BusinessException.forbidden("账号已停用");
        if (account.tokenVersion() != tokenVersion)
            throw BusinessException.unauthorized("令牌已失效");
        return new ActorView(account.id(), account.username(), account.role(),
            account.mustChangePassword());
    }

    @Override
    @Transactional(readOnly = true)
    public String usernameOf(long userId) {
        return accounts.findById(userId).map(Account::username).orElse(null);
    }
}
