package com.silviastudio.peoplehub.notification;

import com.silviastudio.peoplehub.common.sse.SseService;
import com.silviastudio.peoplehub.workflow.service.WorkflowCompletedEvent;
import org.springframework.context.event.EventListener;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;
import org.springframework.stereotype.Service;

import java.sql.PreparedStatement;
import java.sql.Statement;
import java.sql.Timestamp;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

@Service
public class NotificationService {

    private final JdbcTemplate jdbc;
    private final SseService sseService;
    private final Clock clock;

    public NotificationService(JdbcTemplate jdbc, SseService sseService, Clock clock) {
        this.jdbc = jdbc;
        this.sseService = sseService;
        this.clock = clock;
    }

    public record NotificationVO(Long id, Long userId, String category, String title, String content,
                                 String linkUrl, boolean read, LocalDateTime readAt, LocalDateTime createdAt) {}

    public NotificationVO send(Long userId, String category, String title, String content, String linkUrl) {
        LocalDateTime now = LocalDateTime.now(clock);
        KeyHolder kh = new GeneratedKeyHolder();
        jdbc.update(con -> {
            PreparedStatement ps = con.prepareStatement(
                    "INSERT INTO sys_notification (user_id, category, title, content, link_url, is_read, created_at) VALUES (?,?,?,?,?,0,?)",
                    Statement.RETURN_GENERATED_KEYS);
            ps.setLong(1, userId);
            ps.setString(2, category);
            ps.setString(3, title);
            ps.setString(4, content);
            ps.setString(5, linkUrl);
            ps.setTimestamp(6, Timestamp.valueOf(now));
            return ps;
        }, kh);
        Long id = kh.getKey() == null ? null : kh.getKey().longValue();
        NotificationVO vo = new NotificationVO(id, userId, category, title, content, linkUrl, false, null, now);
        sseService.emit(userId, "notification", vo);
        return vo;
    }

    public List<NotificationVO> listForUser(Long userId, boolean unreadOnly, int limit) {
        String sql = "SELECT * FROM sys_notification WHERE user_id = ?" +
                (unreadOnly ? " AND is_read = 0" : "") +
                " ORDER BY id DESC LIMIT " + Math.min(Math.max(limit, 1), 100);
        return jdbc.query(sql, (rs, i) -> new NotificationVO(
                rs.getLong("id"), rs.getLong("user_id"), rs.getString("category"),
                rs.getString("title"), rs.getString("content"), rs.getString("link_url"),
                rs.getInt("is_read") == 1,
                rs.getTimestamp("read_at") == null ? null : rs.getTimestamp("read_at").toLocalDateTime(),
                rs.getTimestamp("created_at").toLocalDateTime()), userId);
    }

    public long unreadCount(Long userId) {
        Long cnt = jdbc.queryForObject(
                "SELECT COUNT(1) FROM sys_notification WHERE user_id = ? AND is_read = 0", Long.class, userId);
        return cnt == null ? 0L : cnt;
    }

    public void markRead(Long userId, Long id) {
        jdbc.update("UPDATE sys_notification SET is_read = 1, read_at = ? WHERE id = ? AND user_id = ?",
                LocalDateTime.now(clock), id, userId);
    }

    public void markAllRead(Long userId) {
        jdbc.update("UPDATE sys_notification SET is_read = 1, read_at = ? WHERE user_id = ? AND is_read = 0",
                LocalDateTime.now(clock), userId);
    }

    /** 审批单进入终态时自动通知发起人。 */
    @EventListener
    public void onWorkflowCompleted(WorkflowCompletedEvent ev) {
        List<Map<String, Object>> rows = jdbc.queryForList(
                "SELECT applicant_user_id, title FROM wf_instance WHERE id = ?", ev.instanceId());
        if (rows.isEmpty()) return;
        Long applicantUid = ((Number) rows.get(0).get("applicant_user_id")).longValue();
        String title = String.valueOf(rows.get(0).get("title"));
        String statusText = switch (ev.status()) {
            case "APPROVED" -> "已通过";
            case "REJECTED" -> "已驳回";
            case "WITHDRAWN" -> "已撤回";
            default -> ev.status();
        };
        send(applicantUid, "WORKFLOW", "审批" + statusText + "：" + title,
                "你的申请「" + title + "」" + statusText + "。", "/workflow");
    }
}
