package cn.supervision.infrastructure.persistence;

import java.math.BigDecimal;
import java.sql.Date;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Timestamp;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.stream.Collectors;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;

/** 仓储共用 JDBC 辅助：参数化 SQL、生成键、行字段转换。仅基础设施层使用。 */
final class JdbcSupport {
    private JdbcSupport() {}

    static long insert(JdbcTemplate jdbc, String sql, Object... args) {
        KeyHolder kh = new GeneratedKeyHolder();
        jdbc.update(con -> {
            PreparedStatement ps = con.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS);
            for (int i = 0; i < args.length; i++) ps.setObject(i + 1, args[i]);
            return ps;
        }, kh);
        return kh.getKey().longValue();
    }

    static Timestamp ts(LocalDateTime t) { return t == null ? null : Timestamp.valueOf(t); }
    static Date dt(LocalDate d) { return d == null ? null : Date.valueOf(d); }

    static String inClause(Collection<Long> ids) {
        return ids.stream().map(x -> "?").collect(Collectors.joining(","));
    }

    static String csvIds(List<Long> ids) {
        if (ids == null || ids.isEmpty()) return null;
        return ids.stream().map(String::valueOf).collect(Collectors.joining(","));
    }

    static List<Long> parseIds(String s) {
        List<Long> out = new ArrayList<>();
        if (s == null || s.isBlank()) return out;
        for (String part : s.split(",")) if (!part.isBlank()) out.add(Long.parseLong(part.trim()));
        return out;
    }

    static Long lng(ResultSet rs, String col) throws SQLException {
        long v = rs.getLong(col);
        return rs.wasNull() ? null : v;
    }
    static Integer integer(ResultSet rs, String col) throws SQLException {
        int v = rs.getInt(col);
        return rs.wasNull() ? null : v;
    }
    static boolean bool(ResultSet rs, String col) throws SQLException { return rs.getBoolean(col); }
    static LocalDateTime ldt(ResultSet rs, String col) throws SQLException {
        Timestamp t = rs.getTimestamp(col);
        return t == null ? null : t.toLocalDateTime();
    }
    static LocalDate ld(ResultSet rs, String col) throws SQLException {
        Date d = rs.getDate(col);
        return d == null ? null : d.toLocalDate();
    }
    static BigDecimal bd(ResultSet rs, String col) throws SQLException { return rs.getBigDecimal(col); }
}
