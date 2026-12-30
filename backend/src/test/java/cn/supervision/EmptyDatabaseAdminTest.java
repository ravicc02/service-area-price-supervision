package cn.supervision;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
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

/** 空库产品模式：只建管理员（INITIAL_PASSWORD，强制改密），无演示账号/数据。 */
@SpringBootTest(properties = {
    "app.seed-demo=false",
    "app.initial-password=Init@12345",
    "app.db.host=",
    "app.db.h2-url=jdbc:h2:mem:supervision-empty;MODE=MySQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1",
    "app.jwt.secret=test-only-jwt-secret-at-least-32-bytes-long"
})
@AutoConfigureMockMvc
class EmptyDatabaseAdminTest {
    @Autowired MockMvc mvc;
    @Autowired JdbcTemplate jdbc;
    final ObjectMapper json = new ObjectMapper();

    @Test void emptyDatabaseCreatesOnlyAdmin() throws Exception {
        assertEquals(1L, jdbc.queryForObject("SELECT COUNT(*) FROM app_users", Long.class));
        assertEquals(0L, jdbc.queryForObject("SELECT COUNT(*) FROM regions", Long.class));
        assertEquals(0L, jdbc.queryForObject("SELECT COUNT(*) FROM skus", Long.class));
        // 演示账号不存在
        mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
            .content("{\"username\":\"regulator\",\"password\":\"Demo@123\"}"))
            .andExpect(status().isUnauthorized());
        MvcResult login = mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
            .content("{\"username\":\"admin\",\"password\":\"Init@12345\"}"))
            .andExpect(status().isOk()).andReturn();
        JsonNode body = json.readTree(login.getResponse().getContentAsString());
        String token = body.get("token").asText();
        assertTrue(body.get("user").get("mustChangePassword").asBoolean());
        // 首次登录强制改密：业务接口 403
        mvc.perform(get("/api/tasks").header("Authorization", "Bearer " + token))
            .andExpect(status().isForbidden());
        mvc.perform(post("/api/auth/change-password").header("Authorization", "Bearer " + token)
            .contentType(MediaType.APPLICATION_JSON)
            .content("{\"oldPassword\":\"Init@12345\",\"newPassword\":\"NewPass@123\"}"))
            .andExpect(status().isOk());
        // 改密后旧 token 失效
        mvc.perform(get("/api/me").header("Authorization", "Bearer " + token))
            .andExpect(status().isUnauthorized());
        MvcResult relogin = mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
            .content("{\"username\":\"admin\",\"password\":\"NewPass@123\"}"))
            .andExpect(status().isOk()).andReturn();
        String token2 = json.readTree(relogin.getResponse().getContentAsString()).get("token").asText();
        MvcResult tree = mvc.perform(get("/api/org/tree").header("Authorization", "Bearer " + token2))
            .andExpect(status().isOk()).andReturn();
        assertEquals(0, json.readTree(tree.getResponse().getContentAsString()).size());
        mvc.perform(get("/api/observability/logins?limit=5")
            .header("Authorization", "Bearer " + token2)).andExpect(status().isOk());
    }
}
