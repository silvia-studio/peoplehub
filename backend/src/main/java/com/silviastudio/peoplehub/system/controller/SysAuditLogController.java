package com.silviastudio.peoplehub.system.controller;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.silviastudio.peoplehub.common.api.ApiResponse;
import com.silviastudio.peoplehub.common.api.PageQuery;
import com.silviastudio.peoplehub.common.api.PageResult;
import com.silviastudio.peoplehub.system.entity.SysAuditLog;
import com.silviastudio.peoplehub.system.mapper.SysAuditLogMapper;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;

@RestController
@RequestMapping("/api/system/audit-logs")
@PreAuthorize("hasAuthority('system:audit')")
public class SysAuditLogController {

    private final SysAuditLogMapper mapper;

    public SysAuditLogController(SysAuditLogMapper mapper) {
        this.mapper = mapper;
    }

    @GetMapping
    public ApiResponse<PageResult<SysAuditLog>> list(
            PageQuery pq,
            @RequestParam(required = false) String username,
            @RequestParam(required = false) String module,
            @RequestParam(required = false) String action,
            @RequestParam(required = false) Integer success,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        LambdaQueryWrapper<SysAuditLog> qw = new LambdaQueryWrapper<>();
        if (username != null && !username.isBlank()) qw.like(SysAuditLog::getUsername, username.trim());
        if (module != null && !module.isBlank()) qw.eq(SysAuditLog::getModule, module.trim());
        if (action != null && !action.isBlank()) qw.like(SysAuditLog::getAction, action.trim());
        if (success != null) qw.eq(SysAuditLog::getSuccess, success);
        if (from != null) qw.ge(SysAuditLog::getCreatedAt, from.atStartOfDay());
        if (to != null) qw.lt(SysAuditLog::getCreatedAt, to.plusDays(1).atStartOfDay());
        qw.orderByDesc(SysAuditLog::getId);
        Page<SysAuditLog> page = mapper.selectPage(pq.toPage(), qw);
        return ApiResponse.ok(PageResult.of(page));
    }
}
