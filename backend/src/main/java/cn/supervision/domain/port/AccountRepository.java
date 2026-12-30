package cn.supervision.domain.port;

import cn.supervision.domain.model.Account;
import java.util.List;
import java.util.Optional;

public interface AccountRepository {
    Optional<Account> findById(long id);
    Optional<Account> findByUsername(String username);
    /** 登录/改密时锁账号行，保证密码核对与 token_version 读取一致。 */
    Optional<Account> findByUsernameForUpdate(String username);
    Optional<Account> findByIdForUpdate(long id);
    List<Account> listAll();
    long count();
    long insert(String username, String passwordHash, String displayName, String role,
                Long regionId, Long storeId, boolean mustChange);
    void addUserStore(long userId, long storeId);
    /** 改密并递增 token_version，使全部旧 token 失效。 */
    void updatePasswordAndBumpTokenVersion(long id, String passwordHash);
    /** 停用/启用并递增 token_version，使全部旧 token 失效。 */
    void setEnabledAndBumpTokenVersion(long id, boolean enabled);
}
