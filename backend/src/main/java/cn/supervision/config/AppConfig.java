package cn.supervision.config;

import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;
import javax.sql.DataSource;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** 数据源装配：DB_HOST 存在时切 MySQL 8，否则 H2（MySQL 兼容模式）。 */
@Configuration
public class AppConfig {
    @Bean
    public DataSource dataSource(@Value("${app.db.host:}") String host,
                                 @Value("${app.db.port:3306}") String port,
                                 @Value("${app.db.name:price_supervision}") String name,
                                 @Value("${app.db.user:root}") String user,
                                 @Value("${app.db.password:}") String password,
                                 @Value("${app.db.h2-url}") String h2Url) {
        HikariConfig cfg = new HikariConfig();
        if (host != null && !host.isBlank()) {
            cfg.setDriverClassName("com.mysql.cj.jdbc.Driver");
            cfg.setJdbcUrl("jdbc:mysql://" + host + ":" + port + "/" + name
                + "?connectionTimeZone=Asia/Shanghai&characterEncoding=utf8"
                + "&allowPublicKeyRetrieval=true&useSSL=false");
            cfg.setUsername(user);
            cfg.setPassword(password);
        } else {
            cfg.setDriverClassName("org.h2.Driver");
            cfg.setJdbcUrl(h2Url);
            cfg.setUsername("sa");
            cfg.setPassword("");
        }
        cfg.setMaximumPoolSize(10);
        return new HikariDataSource(cfg);
    }
}
