package cn.supervision.application.command;

import cn.supervision.domain.exception.BusinessException;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;

/** 请求体字段的宽容解析（与原接口一致：空字符串视为未填，数字可传字符串）。 */
public final class Inputs {
    private Inputs() {}
    public static String str(Map<String, Object> m, String k) {
        Object v = m == null ? null : m.get(k);
        return v == null ? null : v.toString().trim();
    }
    public static String reqStr(Map<String, Object> m, String k) {
        String v = str(m, k);
        if (v == null || v.isBlank()) throw BusinessException.bad(k + " 不能为空");
        return v;
    }
    public static Long lng(Map<String, Object> m, String k) {
        Object v = m == null ? null : m.get(k);
        if (v == null || v.toString().isBlank()) return null;
        try { return new BigDecimal(v.toString()).longValue(); }
        catch (Exception e) { throw BusinessException.bad(k + " 格式错误"); }
    }
    public static Long reqLng(Map<String, Object> m, String k) {
        Long v = lng(m, k);
        if (v == null) throw BusinessException.bad(k + " 不能为空");
        return v;
    }
    public static Integer intg(Map<String, Object> m, String k) {
        Long v = lng(m, k);
        return v == null ? null : v.intValue();
    }
    public static BigDecimal bd(Map<String, Object> m, String k) {
        Object v = m == null ? null : m.get(k);
        if (v == null || v.toString().isBlank()) return null;
        try { return new BigDecimal(v.toString()); }
        catch (Exception e) { throw BusinessException.bad(k + " 格式错误"); }
    }
    public static Boolean bool(Map<String, Object> m, String k) {
        Object v = m == null ? null : m.get(k);
        if (v == null) return null;
        if (v instanceof Boolean b) return b;
        return Boolean.parseBoolean(v.toString());
    }
    public static List<Long> longList(Map<String, Object> m, String k) {
        Object v = m == null ? null : m.get(k);
        List<Long> out = new ArrayList<>();
        if (v instanceof Collection<?> c) {
            for (Object o : c) if (o != null) out.add(new BigDecimal(o.toString()).longValue());
        } else if (v != null && !v.toString().isBlank()) {
            out.add(new BigDecimal(v.toString()).longValue());
        }
        return out;
    }
    public static LocalDateTime parseDateTime(String s) {
        if (s == null || s.isBlank()) return null;
        s = s.trim().replace(' ', 'T');
        try {
            if (s.length() == 10) return LocalDate.parse(s).atStartOfDay();
            if (s.length() == 16) s = s + ":00";
            return LocalDateTime.parse(s.substring(0, 19));
        } catch (DateTimeParseException | IndexOutOfBoundsException e) {
            throw BusinessException.bad("时间格式错误");
        }
    }
    public static LocalDate parseDate(String s) {
        if (s == null || s.isBlank()) return null;
        try { return LocalDate.parse(s.trim().substring(0, 10)); }
        catch (RuntimeException e) { throw BusinessException.bad("日期格式错误"); }
    }
}
