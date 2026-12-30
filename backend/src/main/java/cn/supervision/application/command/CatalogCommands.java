package cn.supervision.application.command;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/** 商品档案、监管清单、参考价命令。 */
public final class CatalogCommands {
    private CatalogCommands() {}

    public record CreateSku(String code, String name, String brand, String spec, Integer packQty,
                            String unit, String category, String barcode, String status) {
        public static CreateSku from(Map<String, Object> b) {
            return new CreateSku(Inputs.reqStr(b, "code"), Inputs.reqStr(b, "name"),
                Inputs.str(b, "brand"), Inputs.str(b, "spec"), Inputs.intg(b, "packQty"),
                Inputs.str(b, "unit"), Inputs.str(b, "category"), Inputs.str(b, "barcode"),
                Inputs.str(b, "status"));
        }
    }

    /** brand/category/barcode 的 present 标记区分未传与传空清空。 */
    public record UpdateSku(String name, String brand, boolean brandPresent, String spec,
                            Integer packQty, String unit, String category, boolean categoryPresent,
                            String barcode, boolean barcodePresent, String status, Integer expectedVersion) {
        public static UpdateSku from(Map<String, Object> b) {
            return new UpdateSku(Inputs.str(b, "name"), Inputs.str(b, "brand"),
                b != null && b.containsKey("brand"), Inputs.str(b, "spec"), Inputs.intg(b, "packQty"),
                Inputs.str(b, "unit"), Inputs.str(b, "category"),
                b != null && b.containsKey("category"), Inputs.str(b, "barcode"),
                b != null && b.containsKey("barcode"), Inputs.str(b, "status"), Inputs.intg(b, "version"));
        }
    }

    public record CreateSupervision(long storeId, long skuId, LocalDate validFrom, LocalDate validTo) {
        public static CreateSupervision from(Map<String, Object> b) {
            return new CreateSupervision(Inputs.reqLng(b, "storeId"), Inputs.reqLng(b, "skuId"),
                Inputs.parseDate(Inputs.str(b, "validFrom")), Inputs.parseDate(Inputs.str(b, "validTo")));
        }
    }

    public record StopSupervision(LocalDate stopDate, Integer expectedVersion) {
        public static StopSupervision from(Map<String, Object> b) {
            if (b == null) return new StopSupervision(null, null);
            return new StopSupervision(Inputs.parseDate(Inputs.str(b, "stopDate")), Inputs.intg(b, "version"));
        }
    }

    public record PublishRule(long regionId, long skuId, BigDecimal referencePrice, BigDecimal upliftRatio,
                              String source, LocalDate sampledOn, LocalDateTime validFrom,
                              LocalDateTime validTo, List<Long> attachmentIds) {
        public static PublishRule from(Map<String, Object> b) {
            return new PublishRule(Inputs.reqLng(b, "regionId"), Inputs.reqLng(b, "skuId"),
                Inputs.bd(b, "referencePrice"), Inputs.bd(b, "upliftRatio"), Inputs.str(b, "source"),
                Inputs.parseDate(Inputs.str(b, "sampledOn")),
                parseRuleTime(Inputs.str(b, "validFrom"), false),
                parseRuleTime(Inputs.str(b, "validTo"), true),
                Inputs.longList(b, "attachmentIds"));
        }
        /** 日期型 validTo 按含当日处理，转为次日 00:00（结束时刻不含）。 */
        private static LocalDateTime parseRuleTime(String s, boolean isEnd) {
            if (s == null || s.isBlank()) return null;
            s = s.trim();
            if (s.length() == 10) {
                LocalDate d = Inputs.parseDate(s);
                return isEnd ? d.plusDays(1).atStartOfDay() : d.atStartOfDay();
            }
            return Inputs.parseDateTime(s);
        }
    }
}
