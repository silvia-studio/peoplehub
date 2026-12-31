package com.silviastudio.peoplehub.common.audit;

import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.springframework.stereotype.Component;

import java.util.Arrays;
import java.util.stream.Collectors;

@Aspect
@Component
public class AuditAspect {

    private final AuditLogService auditLogService;

    public AuditAspect(AuditLogService auditLogService) {
        this.auditLogService = auditLogService;
    }

    @Around("@annotation(audit)")
    public Object around(ProceedingJoinPoint pjp, Audit audit) throws Throwable {
        long start = System.currentTimeMillis();
        boolean success = true;
        String error = null;
        try {
            return pjp.proceed();
        } catch (Throwable t) {
            success = false;
            error = t.getMessage();
            throw t;
        } finally {
            String target = Arrays.stream(pjp.getArgs())
                    .filter(a -> a instanceof Long || a instanceof Integer || a instanceof String)
                    .map(String::valueOf)
                    .collect(Collectors.joining(", "));
            auditLogService.record(audit.module(), audit.action(), target, success, error,
                    System.currentTimeMillis() - start);
        }
    }
}
