package com.silviastudio.peoplehub.common.audit;

import com.silviastudio.peoplehub.common.security.LoginUser;
import com.silviastudio.peoplehub.common.security.SecurityUtils;
import com.silviastudio.peoplehub.system.entity.SysAuditLog;
import com.silviastudio.peoplehub.system.mapper.SysAuditLogMapper;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.stereotype.Service;
import org.springframework.web.context.request.RequestAttributes;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import java.time.Clock;
import java.time.LocalDateTime;

@Service
public class AuditLogService {

    private final SysAuditLogMapper mapper;
    private final Clock clock;

    public AuditLogService(SysAuditLogMapper mapper, Clock clock) {
        this.mapper = mapper;
        this.clock = clock;
    }

    public void record(String module, String action, String target, boolean success, String errorMessage, long durationMs) {
        LoginUser u = SecurityUtils.currentUserOrNull();
        recordFor(u == null ? null : u.userId(), u == null ? null : u.username(),
                module, action, target, success, errorMessage, durationMs);
    }

    public void recordFor(Long userId, String username, String module, String action, String target,
                          boolean success, String errorMessage, long durationMs) {
        SysAuditLog log = new SysAuditLog();
        log.setUserId(userId);
        log.setUsername(username);
        log.setModule(module);
        log.setAction(action);
        log.setTarget(truncate(target, 255));
        log.setSuccess(success ? 1 : 0);
        log.setErrorMessage(truncate(errorMessage, 500));
        log.setDurationMs(durationMs);
        log.setCreatedAt(LocalDateTime.now(clock));

        RequestAttributes attrs = RequestContextHolder.getRequestAttributes();
        if (attrs instanceof ServletRequestAttributes sra) {
            HttpServletRequest req = sra.getRequest();
            log.setMethod(req.getMethod());
            log.setUri(truncate(req.getRequestURI(), 255));
            log.setIp(extractIp(req));
            log.setUserAgent(truncate(req.getHeader("User-Agent"), 255));
        }
        mapper.insert(log);
    }

    private String extractIp(HttpServletRequest req) {
        String xff = req.getHeader("X-Forwarded-For");
        if (xff != null && !xff.isBlank()) {
            return xff.split(",")[0].trim();
        }
        return req.getRemoteAddr();
    }

    private String truncate(String s, int max) {
        if (s == null) return null;
        return s.length() <= max ? s : s.substring(0, max);
    }
}
