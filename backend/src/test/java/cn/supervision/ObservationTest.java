package cn.supervision;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
class ObservationTest {
    @Autowired MockMvc mvc;
    @Autowired JdbcTemplate jdbc;
    final ObjectMapper json = new ObjectMapper();
    static final String UA = "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 "
        + "(KHTML, like Gecko) Chrome/120.0 Safari/537.36";

    String login(String u, String p) throws Exception {
        MvcResult r = mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
            .content("{\"username\":\"" + u + "\",\"password\":\"" + p + "\"}"))
            .andExpect(status().isOk()).andReturn();
        return json.readTree(r.getResponse().getContentAsString()).get("token").asText();
    }
    JsonNode getJson(String token, String url) throws Exception {
        MvcResult r = mvc.perform(get(url).header("Authorization", "Bearer " + token))
            .andExpect(status().isOk()).andReturn();
        return json.readTree(r.getResponse().getContentAsString());
    }
    JsonNode postJson(String token, String url, String body, int expect) throws Exception {
        MvcResult r = mvc.perform(post(url).header("Authorization", "Bearer " + token)
            .contentType(MediaType.APPLICATION_JSON).content(body))
            .andExpect(status().is(expect)).andReturn();
        String s = r.getResponse().getContentAsString();
        return s.isBlank() ? json.createObjectNode() : json.readTree(s);
    }

    long behaviorCount(String event, String actor, boolean succeeded) {
        Long n = jdbc.queryForObject(
            "SELECT COUNT(*) FROM behavior_events WHERE event_name=? AND actor_login=? AND succeeded=?",
            Long.class, event, actor, succeeded);
        return n == null ? 0 : n;
    }

    @Test void loginAndLogoutRecordedWithMaskedSession() throws Exception {
        MvcResult ok = mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
            .header("User-Agent", UA)
            .content("{\"username\":\"regulator\",\"password\":\"Demo@123\"}"))
            .andExpect(status().isOk()).andReturn();
        String token = json.readTree(ok.getResponse().getContentAsString()).get("token").asText();
        mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
            .header("User-Agent", UA)
            .content("{\"username\":\"regulator\",\"password\":\"wrong\"}"))
            .andExpect(status().isUnauthorized());
        mvc.perform(post("/api/auth/logout").header("Authorization", "Bearer " + token)
            .header("User-Agent", UA)).andExpect(status().isOk());

        List<Map<String, Object>> rows = jdbc.queryForList(
            "SELECT * FROM login_logs WHERE username='regulator' ORDER BY id DESC LIMIT 3");
        assertEquals(3, rows.size());
        Map<String, Object> logout = rows.get(0);
        assertEquals("logout", logout.get("action"));
        assertEquals(Boolean.TRUE, logout.get("success"));
        Map<String, Object> failed = rows.get(1);
        assertEquals("login", failed.get("action"));
        assertEquals(Boolean.FALSE, failed.get("success"));
        assertNotNull(failed.get("fail_reason"));
        Map<String, Object> login = rows.get(2);
        assertEquals("login", login.get("action"));
        assertEquals(Boolean.TRUE, login.get("success"));
        assertEquals("PC", login.get("device_type"));
        assertEquals("Windows", login.get("os"));
        assertEquals("Chrome", login.get("browser"));
        assertNotNull(login.get("ip"));
        assertNotNull(login.get("request_id"));
        assertNotNull(login.get("occurred_at"));
        String sessionId = (String) login.get("session_id");
        assertNotNull(sessionId);
        assertTrue(sessionId.contains("…"), "会话标识应脱敏: " + sessionId);
        assertFalse(token.contains(sessionId.replace("…", "")) && sessionId.length() >= 36);
    }

    @Test void behaviorEventsForKeyUseCasesWhitelisted() throws Exception {
        String store = login("store_south", "Demo@123");
        String reg = login("regulator", "Demo@123");
        long beforeOk = behaviorCount("REPORT_SUBMIT", "store_south", true);
        long beforeFail = behaviorCount("REPORT_SUBMIT", "store_south", false);
        JsonNode tasks = getJson(store, "/api/tasks?date=" + LocalDate.now() + "&size=100");
        long taskId = tasks.get("items").get(0).get("id").asLong();
        String now = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss"));
        postJson(store, "/api/reports",
            "{\"taskId\":" + taskId + ",\"requestId\":\"" + UUID.randomUUID()
                + "\",\"reportType\":\"NORMAL\",\"price\":2.20,\"collectedAt\":\"" + now
                + "\",\"attachmentIds\":[]}", 200);
        // 业务失败也埋点（独立事务，不随业务回滚消失）
        postJson(store, "/api/reports",
            "{\"taskId\":" + taskId + ",\"requestId\":\"" + UUID.randomUUID()
                + "\",\"reportType\":\"NORMAL\",\"price\":-1,\"collectedAt\":\"" + now
                + "\",\"attachmentIds\":[]}", 422);
        assertEquals(beforeOk + 1, behaviorCount("REPORT_SUBMIT", "store_south", true));
        assertEquals(beforeFail + 1, behaviorCount("REPORT_SUBMIT", "store_south", false));
        Map<String, Object> failed = jdbc.queryForMap(
            "SELECT * FROM behavior_events WHERE event_name='REPORT_SUBMIT' "
                + "AND actor_login='store_south' AND succeeded=FALSE ORDER BY id DESC LIMIT 1");
        assertEquals("HTTP_422", failed.get("error_code"));
        Map<String, Object> succeeded = jdbc.queryForMap(
            "SELECT * FROM behavior_events WHERE event_name='REPORT_SUBMIT' "
                + "AND actor_login='store_south' AND succeeded=TRUE ORDER BY id DESC LIMIT 1");
        String properties = (String) succeeded.get("properties");
        assertTrue(properties.contains("judgement"), properties);
        assertFalse(properties.contains("Demo@123"));
        assertFalse(properties.contains(store.substring(0, 20)));

        // 参考价发布埋点：新建 SKU 后发布规则
        String suffix = String.valueOf(System.nanoTime() % 100000);
        JsonNode sku = postJson(reg, "/api/skus",
            "{\"code\":\"OBS-" + suffix + "\",\"name\":\"观察商品\",\"spec\":\"100g\","
                + "\"unit\":\"包\",\"barcode\":\"699" + suffix + "\"}", 200);
        long regionId = getJson(reg, "/api/me").get("regionId").asLong();
        long beforeRule = behaviorCount("RULE_PUBLISH", "regulator", true);
        postJson(reg, "/api/rules",
            "{\"regionId\":" + regionId + ",\"skuId\":" + sku.get("id").asLong()
                + ",\"referencePrice\":5.00,\"upliftRatio\":0.20,\"source\":\"采价\","
                + "\"validFrom\":\"" + LocalDate.now() + "T00:00:00\",\"attachmentIds\":[]}", 200);
        assertEquals(beforeRule + 1, behaviorCount("RULE_PUBLISH", "regulator", true));
    }

    @Test void observabilityEndpointsAdminOnlyWithLimit() throws Exception {
        String admin = login("admin", "Admin@123");
        String reg = login("regulator", "Demo@123");
        JsonNode logins = getJson(admin, "/api/observability/logins?limit=5");
        assertTrue(logins.isArray());
        assertTrue(logins.size() <= 5);
        JsonNode behaviors = getJson(admin, "/api/observability/behaviors?limit=5");
        assertTrue(behaviors.isArray());
        mvc.perform(get("/api/observability/logins").header("Authorization", "Bearer " + reg))
            .andExpect(status().isForbidden());
        mvc.perform(get("/api/observability/behaviors").header("Authorization", "Bearer " + reg))
            .andExpect(status().isForbidden());
        mvc.perform(get("/api/observability/logins?limit=0")
            .header("Authorization", "Bearer " + admin)).andExpect(status().isBadRequest());
        mvc.perform(get("/api/observability/logins?limit=201")
            .header("Authorization", "Bearer " + admin)).andExpect(status().isBadRequest());
        // 安全响应头
        mvc.perform(get("/api/me").header("Authorization", "Bearer " + admin))
            .andExpect(header().string("X-Content-Type-Options", "nosniff"))
            .andExpect(header().string("X-Frame-Options", "DENY"))
            .andExpect(header().string("Cache-Control", "no-store"));
    }
}
