package com.silviastudio.peoplehub.integration;

import com.silviastudio.peoplehub.common.api.ApiResponse;
import com.silviastudio.peoplehub.common.audit.Audit;
import com.silviastudio.peoplehub.common.exception.BizException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.Base64;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/integrations")
@PreAuthorize("hasAuthority('integration:manage')")
public class IntegrationController {

    private final JdbcTemplate jdbc;

    public IntegrationController(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public record ConfigVO(Long id, String provider, String name, String webhookUrl,
                           String events, boolean enabled, boolean hasSecret) {}
    public record ConfigReq(String provider, String name, String webhookUrl,
                            String secret, String events, Boolean enabled) {}
    public record LogVO(Long id, String provider, String eventType, String title,
                        boolean success, String responseMessage, LocalDateTime createdAt) {}

    @GetMapping
    public ApiResponse<List<ConfigVO>> list() {
        return ApiResponse.ok(jdbc.query("SELECT * FROM int_webhook_config ORDER BY id ASC",
                (rs, i) -> new ConfigVO(
                        rs.getLong("id"), rs.getString("provider"), rs.getString("name"),
                        rs.getString("webhook_url"), rs.getString("events"),
                        rs.getInt("enabled") == 1,
                        rs.getString("secret") != null && !rs.getString("secret").isBlank())));
    }

    @PostMapping
    @Audit(module = "integration", action = "createWebhook")
    public ApiResponse<Void> create(@RequestBody ConfigReq req) {
        if (req.provider() == null || req.name() == null || req.webhookUrl() == null) {
            throw BizException.badRequest("平台、名称和 Webhook 地址不能为空");
        }
        jdbc.update("INSERT INTO int_webhook_config (provider, name, webhook_url, secret, events, enabled, created_at) VALUES (?,?,?,?,?,?,?)",
                req.provider().toUpperCase(), req.name().trim(), req.webhookUrl().trim(),
                req.secret(), req.events() == null ? "ONBOARD,LEAVE,PAYROLL,CONTRACT" : req.events(),
                Boolean.FALSE.equals(req.enabled()) ? 0 : 1, LocalDateTime.now());
        return ApiResponse.ok();
    }

    @DeleteMapping("/{id}")
    public ApiResponse<Void> delete(@PathVariable Long id) {
        jdbc.update("DELETE FROM int_webhook_config WHERE id = ?", id);
        return ApiResponse.ok();
    }

    /** 发送测试通知（支持 mock:// 地址演练签名与消息格式，不产生外部网络调用）。 */
    @PostMapping("/{id}/test")
    @Audit(module = "integration", action = "testWebhook")
    public ApiResponse<Map<String, Object>> test(@PathVariable Long id) {
        List<Map<String, Object>> rows = jdbc.queryForList("SELECT * FROM int_webhook_config WHERE id = ?", id);
        if (rows.isEmpty()) throw BizException.notFound("集成配置");
        Map<String, Object> cfg = rows.get(0);
        String provider = String.valueOf(cfg.get("provider"));
        String url = String.valueOf(cfg.get("webhook_url"));
        String secret = cfg.get("secret") == null ? "" : String.valueOf(cfg.get("secret"));

        String sig = secret.isBlank() ? "unsigned" : signHmac(System.currentTimeMillis() / 1000 + "\n" + secret, secret);
        String title = "PeopleHub 测试消息（" + provider + "）";
        String msg = url.startsWith("mock://")
                ? "演练模式已投递（签名=" + sig.substring(0, Math.min(12, sig.length())) + "...）"
                : "已生成签名载荷（请在生产环境配置外网出口推送到 " + provider + "）";

        jdbc.update("INSERT INTO int_delivery_log (config_id, provider, event_type, title, payload, success, response_message, created_at) VALUES (?,?,?,?,?,1,?,?)",
                id, provider, "TEST", title, "{\"msg_type\":\"text\",\"text\":\"" + title + "\"}", msg, LocalDateTime.now());
        return ApiResponse.ok(Map.of("success", true, "message", msg));
    }

    @GetMapping("/logs")
    public ApiResponse<List<LogVO>> logs() {
        return ApiResponse.ok(jdbc.query("SELECT * FROM int_delivery_log ORDER BY id DESC LIMIT 100",
                (rs, i) -> new LogVO(
                        rs.getLong("id"), rs.getString("provider"), rs.getString("event_type"),
                        rs.getString("title"), rs.getInt("success") == 1,
                        rs.getString("response_message"), rs.getTimestamp("created_at").toLocalDateTime())));
    }

    private String signHmac(String content, String secret) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
            return Base64.getEncoder().encodeToString(mac.doFinal(content.getBytes(StandardCharsets.UTF_8)));
        } catch (Exception e) {
            return "sign_error";
        }
    }
}
