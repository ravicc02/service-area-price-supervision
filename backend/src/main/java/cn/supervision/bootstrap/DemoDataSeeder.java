package cn.supervision.bootstrap;

import cn.supervision.application.command.TaskCommands;
import cn.supervision.application.port.in.TaskReportUseCase;
import cn.supervision.domain.model.PriceRule;
import cn.supervision.domain.port.AccountRepository;
import cn.supervision.domain.port.CatalogRepository;
import cn.supervision.domain.port.OrgRepository;
import cn.supervision.domain.port.PasswordHasher;
import cn.supervision.domain.port.TaskRepository;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Component;

/**
 * 演示种子（仅 SEED_DEMO=true 时由 DatabaseInitializer 调用，幂等）。
 * 组织/档案/账号经仓储端口写入，当日任务与预置报送/巡检经用例端口走真实判定。
 */
@Component
public class DemoDataSeeder {
    private final OrgRepository org;
    private final CatalogRepository catalog;
    private final AccountRepository accounts;
    private final TaskRepository tasks;
    private final PasswordHasher hasher;
    private final TaskReportUseCase taskReports;

    public DemoDataSeeder(OrgRepository org, CatalogRepository catalog, AccountRepository accounts,
                          TaskRepository tasks, PasswordHasher hasher,
                          TaskReportUseCase taskReports) {
        this.org = org;
        this.catalog = catalog;
        this.accounts = accounts;
        this.tasks = tasks;
        this.hasher = hasher;
        this.taskReports = taskReports;
    }

    public void seed() {
        long huadong = region("华东片区"), huanan = region("华南片区");
        long linjiang = area(huadong, "临江服务区"), wanghai = area(huanan, "望海服务区");
        long north = store(linjiang, "LJ-N", "临江北向店", "NORTH", "张经理");
        long south = store(linjiang, "LJ-S", "临江南向店", "SOUTH", "李经理");
        long whNorth = store(wanghai, "WH-N", "望海北向店", "NORTH", "王经理");
        long whSouth = store(wanghai, "WH-S", "望海南向店", "SOUTH", "赵经理");

        // code,name,brand,spec,packQty,unit,category,barcode
        String[][] skuData = {
            {"WATER-550", "饮用水", "清泉", "550mL", "1", "瓶", "饮料", "6901001005501"},
            {"WATER-1500", "饮用水", "清泉", "1.5L", "1", "瓶", "饮料", "6901001015002"},
            {"WATER-550-6", "饮用水", "清泉", "550mL六瓶装", "6", "提", "饮料", "6901001005506"},
            {"COLA-330", "可乐", "乐爽", "330mL", "1", "罐", "饮料", "6901002003303"},
            {"TEA-500", "冰红茶", "茶语", "500mL", "1", "瓶", "饮料", "6901003005004"},
            {"NOODLE-100", "方便面", "劲面", "100g", "1", "桶", "食品", "6901004001005"},
            {"BISCUIT-200", "饼干", "麦香", "200g", "1", "包", "食品", "6901005002006"},
            {"BREAD-120", "面包", "烘焙坊", "120g", "1", "个", "食品", "6901006001207"},
            {"MILK-250", "纯牛奶", "牧场", "250mL", "1", "盒", "乳品", "6901007002508"},
            {"COFFEE-240", "咖啡饮料", "醇香", "240mL", "1", "罐", "饮料", "6901008002409"},
            {"TISSUE-10", "纸巾", "柔洁", "10包", "10", "提", "日用品", "6901009001010"},
            {"GUM-40", "口香糖", "清新", "40g", "1", "瓶", "食品", "6901010004011"},
            {"CHOC-60", "巧克力", "可可屋", "60g", "1", "块", "食品", "6901011006012"},
            {"SAUSAGE-60", "火腿肠", "肉香", "60g", "1", "根", "食品", "6901012006013"},
        };
        Map<String, Long> skus = new LinkedHashMap<>();
        for (String[] s : skuData) skus.put(s[0], sku(s));

        LocalDate from = LocalDate.now().minusDays(30);
        List<String> all = new ArrayList<>(skus.keySet());
        listFor(north, all, skus, from);
        listFor(south, all.subList(0, 10), skus, from);
        listFor(whNorth, all.subList(0, 10), skus, from);
        listFor(whSouth, all.subList(0, 8), skus, from);

        // 参考价：华东 550mL 饮用水 2.00 上浮 20%（契约种子）；巧克力华东故意不设，演示待补基准
        rule(huadong, skus.get("WATER-550"), "2.00");
        rule(huadong, skus.get("WATER-1500"), "3.50");
        rule(huadong, skus.get("WATER-550-6"), "9.00");
        rule(huadong, skus.get("COLA-330"), "3.00");
        rule(huadong, skus.get("TEA-500"), "3.00");
        rule(huadong, skus.get("NOODLE-100"), "4.50");
        rule(huadong, skus.get("BISCUIT-200"), "6.00");
        rule(huadong, skus.get("BREAD-120"), "5.00");
        rule(huadong, skus.get("MILK-250"), "3.50");
        rule(huadong, skus.get("COFFEE-240"), "5.00");
        rule(huadong, skus.get("TISSUE-10"), "12.00");
        rule(huadong, skus.get("GUM-40"), "8.00");
        rule(huadong, skus.get("SAUSAGE-60"), "2.00");
        rule(huanan, skus.get("WATER-550"), "2.00");
        rule(huanan, skus.get("COLA-330"), "3.00");
        rule(huanan, skus.get("NOODLE-100"), "4.50");

        long adminId = user("admin", "Admin@123", "系统管理员", "ADMIN", null, null, List.of());
        user("regulator", "Demo@123", "华东监管员", "REGULATOR", huadong, null, List.of());
        user("regulator2", "Demo@123", "华南监管员", "REGULATOR", huanan, null, List.of());
        long storeNorthId = user("store_north", "Demo@123", "临江北向店经办人", "STORE", null, north, List.of());
        long storeSouthId = user("store_south", "Demo@123", "临江南向店经办人", "STORE", null, south, List.of());
        long inspectorId = user("inspector", "Demo@123", "巡检员", "INSPECTOR", null, null,
            List.of(north, south));

        taskReports.generateTasks(adminId, new TaskCommands.GenerateTasks(LocalDate.now()));

        // 预置 R1：北向店饮用水 550mL 报送 2.50（参考价 2.00 上浮 20%，偏离 25%）
        LocalDate today = LocalDate.now();
        LocalDateTime now = LocalDateTime.now();
        LocalDateTime submitted = today.atTime(9, 0).isBefore(now) ? today.atTime(9, 0) : now;
        LocalDateTime collected = submitted.minusMinutes(10);
        if (!collected.toLocalDate().equals(today)) collected = today.atStartOfDay().plusMinutes(5);
        seedReport(storeNorthId, north, skus.get("WATER-550"), today,
            "seed-report-" + today, "NORMAL", "2.50", null, null, collected, submitted);
        // 预置当日正常报送与缺货，让工作台/台账/统计有真实分布
        Object[][] seedReports = {
            {storeNorthId, north, "COLA-330", "NORMAL", "3.00"},
            {storeNorthId, north, "TEA-500", "NORMAL", "3.20"},
            {storeNorthId, north, "NOODLE-100", "NORMAL", "4.50"},
            {storeNorthId, north, "MILK-250", "NORMAL", "3.50"},
            {storeNorthId, north, "BREAD-120", "OUT_OF_STOCK", null},
            {storeSouthId, south, "WATER-550", "NORMAL", "2.20"},
            {storeSouthId, south, "COLA-330", "NORMAL", "3.00"},
            {storeSouthId, south, "TEA-500", "PROMO", "3.00"},
        };
        for (Object[] sr : seedReports) {
            String type = (String) sr[3];
            seedReport((Long) sr[0], (Long) sr[1], skus.get((String) sr[2]), today,
                "seed-report-" + today + "-" + sr[2] + "-" + sr[1], type, (String) sr[4],
                "PROMO".equals(type) ? "2.50" : null,
                "OUT_OF_STOCK".equals(type) ? "配送未到，预计明日补货" : null,
                collected, submitted);
        }
        // 预置 R2：价签 2.50 / 小票 2.80
        taskReports.submitInspection(inspectorId, new TaskCommands.SubmitInspection(
            "seed-inspection-" + today, north, skus.get("WATER-550"),
            collected.plusMinutes(20).isAfter(now) ? now : collected.plusMinutes(20),
            new BigDecimal("2.50"), "NORMAL", null, false, new BigDecimal("2.80"), 1,
            collected.plusMinutes(15).isAfter(now) ? now : collected.plusMinutes(15), List.of()));
    }

    private void seedReport(long userId, long storeId, long skuId, LocalDate today, String requestId,
                            String type, String price, String promoPrice, String stockReason,
                            LocalDateTime collected, LocalDateTime submitted) {
        var task = tasks.taskByStoreSkuDate(storeId, skuId, today).orElse(null);
        if (task == null) return;
        taskReports.submitReport(userId, new TaskCommands.SubmitReport(task.id(), requestId, type,
            price == null ? null : new BigDecimal(price),
            promoPrice == null ? null : new BigDecimal(promoPrice),
            promoPrice == null ? null : "会员价",
            promoPrice == null ? null : today.plusDays(7),
            stockReason, collected, List.of(), null, submitted));
    }

    private long region(String name) {
        return org.regionByName(name).map(r -> r.id()).orElseGet(() -> org.insertRegion(name));
    }
    private long area(long regionId, String name) {
        return org.areaByRegionAndName(regionId, name).map(a -> a.id())
            .orElseGet(() -> org.insertArea(regionId, name));
    }
    private long store(long areaId, String code, String name, String direction, String manager) {
        return org.storeByCode(code).map(s -> s.id())
            .orElseGet(() -> org.insertStore(areaId, code, name, direction, manager));
    }
    private long sku(String[] s) {
        return catalog.skuByCode(s[0]).map(k -> k.id()).orElseGet(() -> catalog.insertSku(
            s[0], s[1], s[2], s[3], Integer.parseInt(s[4]), s[5], s[6], s[7], "ACTIVE"));
    }
    private void listFor(long storeId, List<String> codes, Map<String, Long> skus, LocalDate from) {
        for (String code : codes) {
            long skuId = skus.get(code);
            if (!catalog.hasOpenSupervision(storeId, skuId))
                catalog.insertSupervision(storeId, skuId, from, null);
        }
    }
    private void rule(long regionId, long skuId, String price) {
        if (!catalog.publishedRules(regionId, skuId).isEmpty()) return;
        catalog.insertRule(new PriceRule(0, regionId, skuId, new BigDecimal(price),
            new BigDecimal("0.20"), "模拟对照超市采价", LocalDate.now().minusDays(1),
            LocalDate.now().minusDays(30).atStartOfDay(),
            LocalDate.now().plusDays(365).atStartOfDay(), "PUBLISHED", null, List.of(),
            LocalDateTime.now(), 0));
    }
    private long user(String username, String password, String displayName, String role,
                      Long regionId, Long storeId, List<Long> storeIds) {
        long id = accounts.findByUsername(username).map(a -> a.id()).orElseGet(() -> accounts.insert(
            username, hasher.hash(password), displayName, role, regionId, storeId, false));
        for (Long sid : storeIds) accounts.addUserStore(id, sid);
        return id;
    }
}
