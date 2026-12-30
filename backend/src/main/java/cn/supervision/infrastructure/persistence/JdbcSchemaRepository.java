package cn.supervision.infrastructure.persistence;

import cn.supervision.domain.port.SchemaRepository;
import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.sql.DatabaseMetaData;
import java.sql.ResultSet;
import java.util.List;
import java.util.Map;
import javax.sql.DataSource;
import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

/**
 * 幂等 schema：先执行 schema.sql 的 CREATE TABLE IF NOT EXISTS，
 * 再按 information_schema 语义（JDBC 元数据）给存量表补列、补索引。
 * MySQL 8 与 H2 MySQL 模式均可重复执行。
 */
@Repository
public class JdbcSchemaRepository implements SchemaRepository {
    private final JdbcTemplate jdbc;
    private final DataSource dataSource;

    /** 存量表补列：表 -> 列 -> 类型定义。 */
    private static final Map<String, Map<String, String>> COLUMNS = Map.of(
        "app_users", Map.of("token_version", "INT NOT NULL DEFAULT 0"),
        "stores", Map.of("version", "INT NOT NULL DEFAULT 0"),
        "skus", Map.of("version", "INT NOT NULL DEFAULT 0"),
        "supervision_list", Map.of("version", "INT NOT NULL DEFAULT 0"),
        "price_rules", Map.of("version", "INT NOT NULL DEFAULT 0"),
        "inspections", Map.of("version", "INT NOT NULL DEFAULT 0"),
        "tickets", Map.of("version", "INT NOT NULL DEFAULT 0"));

    private record IndexDef(String name, String table, String columns) {}
    private static final List<IndexDef> INDEXES = List.of(
        new IndexDef("idx_tasks_store_date", "tasks", "store_id,biz_date"),
        new IndexDef("idx_reports_task", "reports", "task_id,version"),
        new IndexDef("idx_tickets_store_status", "tickets", "store_id,status"),
        new IndexDef("idx_login_logs_time", "login_logs", "occurred_at,id"),
        new IndexDef("idx_behavior_events_time", "behavior_events", "occurred_at,id"),
        new IndexDef("idx_revoked_tokens_expiry", "revoked_tokens", "expires_at"));

    public JdbcSchemaRepository(JdbcTemplate jdbc, DataSource dataSource) {
        this.jdbc = jdbc;
        this.dataSource = dataSource;
    }

    @Override public void applySchema() {
        try {
            String schema = new String(new ClassPathResource("schema.sql").getInputStream().readAllBytes(),
                StandardCharsets.UTF_8);
            for (String stmt : schema.split(";")) {
                String s = stmt.trim();
                if (!s.isEmpty()) jdbc.execute(s);
            }
            try (Connection con = dataSource.getConnection()) {
                DatabaseMetaData meta = con.getMetaData();
                for (var table : COLUMNS.entrySet())
                    for (var column : table.getValue().entrySet())
                        if (!hasColumn(meta, table.getKey(), column.getKey()))
                            jdbc.execute("ALTER TABLE " + table.getKey() + " ADD COLUMN "
                                + column.getKey() + " " + column.getValue());
                for (IndexDef index : INDEXES)
                    if (!hasIndex(meta, index) && hasAllColumns(meta, index))
                        jdbc.execute("CREATE INDEX " + index.name() + " ON " + index.table()
                            + "(" + index.columns() + ")");
            }
        } catch (Exception e) {
            throw new IllegalStateException("数据库 schema 初始化失败", e);
        }
    }

    private boolean hasColumn(DatabaseMetaData meta, String table, String column) throws Exception {
        for (String t : new String[] {table, table.toUpperCase()})
            for (String c : new String[] {column, column.toUpperCase()})
                try (ResultSet rs = meta.getColumns(null, null, t, c)) {
                    if (rs.next()) return true;
                }
        return false;
    }

    private boolean hasAllColumns(DatabaseMetaData meta, IndexDef index) throws Exception {
        for (String column : index.columns().split(","))
            if (!hasColumn(meta, index.table(), column.trim())) return false;
        return true;
    }

    private boolean hasIndex(DatabaseMetaData meta, IndexDef index) throws Exception {
        for (String t : new String[] {index.table(), index.table().toUpperCase()})
            try (ResultSet rs = meta.getIndexInfo(null, null, t, false, false)) {
                while (rs.next()) {
                    String name = rs.getString("INDEX_NAME");
                    if (name != null && name.equalsIgnoreCase(index.name())) return true;
                }
            }
        return false;
    }
}
