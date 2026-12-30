package cn.supervision;

import cn.supervision.infrastructure.persistence.JdbcSchemaRepository;
import java.sql.Connection;
import java.sql.DatabaseMetaData;
import java.sql.ResultSet;
import javax.sql.DataSource;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;

import static org.junit.jupiter.api.Assertions.assertTrue;

/** schema 幂等：存量旧表补 version/token_version 列，重复执行不报错。 */
class SchemaMigrationTest {
    @Test void applySchemaIdempotentAndAddsMissingColumns() throws Exception {
        DriverManagerDataSource ds = new DriverManagerDataSource(
            "jdbc:h2:mem:schema-migration;MODE=MySQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1",
            "sa", "");
        JdbcTemplate jdbc = new JdbcTemplate(ds);
        // 存量旧表：无 version / token_version 列
        jdbc.execute("CREATE TABLE tickets (id BIGINT AUTO_INCREMENT PRIMARY KEY, status VARCHAR(30))");
        jdbc.execute("CREATE TABLE app_users (id BIGINT AUTO_INCREMENT PRIMARY KEY, username VARCHAR(50))");
        JdbcSchemaRepository schema = new JdbcSchemaRepository(jdbc, ds);
        schema.applySchema();
        schema.applySchema();
        assertTrue(hasColumn(ds, "tickets", "version"));
        assertTrue(hasColumn(ds, "app_users", "token_version"));
        assertTrue(hasColumn(ds, "revoked_tokens", "token_id"));
        assertTrue(hasColumn(ds, "login_logs", "session_id"));
        assertTrue(hasColumn(ds, "behavior_events", "event_name"));
        assertTrue(hasColumn(ds, "stores", "version"));
        assertTrue(hasColumn(ds, "inspections", "version"));
    }

    private boolean hasColumn(DataSource ds, String table, String column) throws Exception {
        try (Connection con = ds.getConnection()) {
            DatabaseMetaData meta = con.getMetaData();
            try (ResultSet rs = meta.getColumns(null, null, table, column)) {
                return rs.next();
            }
        }
    }
}
