package cn.supervision.api.controller;

import cn.supervision.domain.exception.BusinessException;
import jakarta.servlet.http.HttpServletRequest;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import org.springframework.core.io.ClassPathResource;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

/** 健康检查与 SPA fallback（非 /api 路径返回前端静态资源）。 */
@RestController
public class SpaController {
    @GetMapping("/api/health")
    public Map<String, Object> health() {
        return Map.of("status", "ok", "version", "1.0.0");
    }

    @GetMapping("/**")
    public ResponseEntity<byte[]> spa(HttpServletRequest req) throws IOException {
        String path = req.getRequestURI();
        if (path.startsWith("/api/")) throw BusinessException.notFound("接口不存在");
        String rel = path.startsWith("/") ? path.substring(1) : path;
        if (!rel.isBlank() && !rel.contains("..")) {
            ClassPathResource res = new ClassPathResource("static/" + rel);
            if (res.exists() && res.isReadable()) {
                String ct = Files.probeContentType(Path.of(rel));
                return ResponseEntity.ok()
                    .contentType(ct == null ? MediaType.APPLICATION_OCTET_STREAM
                        : MediaType.parseMediaType(ct))
                    .body(res.getContentAsByteArray());
            }
        }
        ClassPathResource index = new ClassPathResource("static/index.html");
        if (index.exists()) {
            return ResponseEntity.ok().contentType(MediaType.TEXT_HTML)
                .body(index.getContentAsByteArray());
        }
        return ResponseEntity.ok().contentType(MediaType.TEXT_PLAIN)
            .body("服务区超市商品价格监管系统后端已启动（前端未打包）".getBytes(StandardCharsets.UTF_8));
    }
}
