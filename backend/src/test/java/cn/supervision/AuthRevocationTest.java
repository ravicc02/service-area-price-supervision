package cn.supervision;

import cn.supervision.api.security.JwtTokenService;
import cn.supervision.application.port.in.TokenRevocationUseCase;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.Instant;
import java.util.Base64;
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
class AuthRevocationTest {
    @Autowired MockMvc mvc;
    @Autowired JdbcTemplate jdbc;
    final ObjectMapper json = new ObjectMapper();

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

    @Test void logoutRevokesOnlyCurrentTokenAndIsIdempotent() throws Exception {
        String first = login("store_south", "Demo@123");
        String second = login("store_south", "Demo@123");
        assertNotEquals(first, second);
        postJson(first, "/api/auth/logout", "{}", 200);
        mvc.perform(get("/api/me").header("Authorization", "Bearer " + first))
            .andExpect(status().isUnauthorized());
        // 其他设备 token 不受影响
        mvc.perform(get("/api/me").header("Authorization", "Bearer " + second))
            .andExpect(status().isOk());
        // 重复退出成功
        postJson(first, "/api/auth/logout", "{}", 200);
        postJson(second, "/api/auth/logout", "{}", 200);
        mvc.perform(get("/api/me").header("Authorization", "Bearer " + second))
            .andExpect(status().isUnauthorized());
        Long revoked = jdbc.queryForObject("SELECT COUNT(*) FROM revoked_tokens", Long.class);
        assertTrue(revoked != null && revoked >= 2);
    }

    @Test void jwtCarriesJtiAndTokenVersion() throws Exception {
        String token = login("regulator", "Demo@123");
        String payload = new String(Base64.getUrlDecoder().decode(token.split("\\.")[1]));
        JsonNode claims = json.readTree(payload);
        assertTrue(claims.hasNonNull("jti"));
        assertTrue(claims.hasNonNull("tv"));
        assertEquals("regulator", claims.get("username").asText());
    }

    @Test void changePasswordDisableEnableInvalidateOldTokens() throws Exception {
        String admin = login("admin", "Admin@123");
        String username = "auth_user_" + (System.nanoTime() % 100000);
        JsonNode created = postJson(admin, "/api/users",
            "{\"username\":\"" + username + "\",\"displayName\":\"认证测试\","
                + "\"password\":\"Demo@123\",\"role\":\"ADMIN\"}", 200);
        long userId = created.get("id").asLong();
        String token = login(username, "Demo@123");
        postJson(token, "/api/auth/change-password",
            "{\"oldPassword\":\"Demo@123\",\"newPassword\":\"Demo@456\"}", 200);
        mvc.perform(get("/api/me").header("Authorization", "Bearer " + token))
            .andExpect(status().isUnauthorized());
        token = login(username, "Demo@456");
        mvc.perform(get("/api/me").header("Authorization", "Bearer " + token))
            .andExpect(status().isOk());
        postJson(admin, "/api/users/" + userId + "/disable", "{}", 200);
        mvc.perform(get("/api/me").header("Authorization", "Bearer " + token))
            .andExpect(status().isForbidden());
        // 停用账号正确密码登录返回 403
        mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
            .content("{\"username\":\"" + username + "\",\"password\":\"Demo@456\"}"))
            .andExpect(status().isForbidden());
        postJson(admin, "/api/users/" + userId + "/enable", "{}", 200);
        // 启用递增 token_version，停用前 token 仍失效
        mvc.perform(get("/api/me").header("Authorization", "Bearer " + token))
            .andExpect(status().isUnauthorized());
        token = login(username, "Demo@456");
        mvc.perform(get("/api/me").header("Authorization", "Bearer " + token))
            .andExpect(status().isOk());
    }

    @Test void ticketOptimisticLockConflict409() throws Exception {
        String store = login("store_north", "Demo@123");
        String reg = login("regulator", "Demo@123");
        JsonNode tasks = getJson(store, "/api/tasks?date=" + java.time.LocalDate.now() + "&size=100");
        long taskId = -1;
        for (JsonNode t : tasks.get("items"))
            if ("COLA-330".equals(t.get("skuCode").asText())) taskId = t.get("id").asLong();
        assertTrue(taskId > 0);
        String now = java.time.LocalDateTime.now()
            .format(java.time.format.DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss"));
        JsonNode report = postJson(store, "/api/reports",
            "{\"taskId\":" + taskId + ",\"requestId\":\"" + UUID.randomUUID()
                + "\",\"reportType\":\"NORMAL\",\"price\":9.99,\"collectedAt\":\"" + now
                + "\",\"attachmentIds\":[]}", 200);
        long ticketId = report.get("ticketId").asLong();
        JsonNode detail = getJson(reg, "/api/tickets/" + ticketId);
        int version = detail.get("version").asInt();
        String due = java.time.LocalDateTime.now().plusDays(3)
            .format(java.time.format.DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss"));
        // 过期 version 冲突 409
        postJson(reg, "/api/tickets/" + ticketId + "/actions",
            "{\"action\":\"EXTEND\",\"requestId\":\"" + UUID.randomUUID()
                + "\",\"dueAt\":\"" + due + "\",\"version\":" + (version + 99) + "}", 409);
        // 当前 version 成功且 version 递增
        postJson(reg, "/api/tickets/" + ticketId + "/actions",
            "{\"action\":\"EXTEND\",\"requestId\":\"" + UUID.randomUUID()
                + "\",\"dueAt\":\"" + due + "\",\"version\":" + version + "}", 200);
        assertEquals(version + 1, getJson(reg, "/api/tickets/" + ticketId).get("version").asInt());
    }

    @Test void jwtSecretValidationByMode() {
        TokenRevocationUseCase stub = new TokenRevocationUseCase() {
            public void revoke(String tokenId, Long userId, Instant expiresAt) {}
            public boolean isRevoked(String tokenId) { return false; }
        };
        // 产品模式缺密钥或密钥过短都拒绝启动
        assertThrows(IllegalStateException.class,
            () -> new JwtTokenService("", 12, false, stub));
        assertThrows(IllegalStateException.class,
            () -> new JwtTokenService("short", 12, false, stub));
        // 演示模式提供了短密钥同样拒绝
        assertThrows(IllegalStateException.class,
            () -> new JwtTokenService("short", 12, true, stub));
        // 仅演示模式未提供时用内置演示密钥可签发校验
        JwtTokenService demo = new JwtTokenService("", 12, true, stub);
        String token = demo.issue(1, "admin", "ADMIN", 0);
        assertEquals(1, demo.parse(token).userId());
        assertNotNull(demo.parse(token).tokenId());
        // 产品模式 32 字节密钥可用
        JwtTokenService product = new JwtTokenService("x".repeat(32), 12, false, stub);
        assertEquals(2, product.parse(product.issue(2, "u", "STORE", 3)).userId());
        assertEquals(3, product.parse(product.issue(2, "u", "STORE", 3)).tokenVersion());
    }
}
