package cn.supervision.bootstrap;

import cn.supervision.domain.port.AccountRepository;
import cn.supervision.domain.port.PasswordHasher;
import cn.supervision.domain.port.SchemaRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

/**
 * 启动初始化：幂等建表后二选一——
 * SEED_DEMO=true 灌演示种子；否则空库只建管理员（INITIAL_PASSWORD，首次登录强制改密），
 * 已有账号则不做任何种子写入。
 */
@Component
public class DatabaseInitializer implements ApplicationRunner {
    private final SchemaRepository schema;
    private final AccountRepository accounts;
    private final PasswordHasher hasher;
    private final DemoDataSeeder demoSeeder;
    private final boolean seedDemo;
    private final String initialPassword;

    public DatabaseInitializer(SchemaRepository schema, AccountRepository accounts,
                               PasswordHasher hasher, DemoDataSeeder demoSeeder,
                               @Value("${app.seed-demo:false}") boolean seedDemo,
                               @Value("${app.initial-password:}") String initialPassword) {
        this.schema = schema;
        this.accounts = accounts;
        this.hasher = hasher;
        this.demoSeeder = demoSeeder;
        this.seedDemo = seedDemo;
        this.initialPassword = initialPassword;
    }

    @Override
    public void run(ApplicationArguments args) {
        schema.applySchema();
        if (seedDemo) {
            demoSeeder.seed();
            return;
        }
        if (accounts.count() == 0) {
            if (initialPassword == null || initialPassword.isBlank())
                throw new IllegalStateException(
                    "空库首次启动须通过 INITIAL_PASSWORD 设置管理员初始密码"
                        + "（演示模式请设置 SEED_DEMO=true）");
            accounts.insert("admin", hasher.hash(initialPassword), "系统管理员", "ADMIN",
                null, null, true);
        }
    }
}
