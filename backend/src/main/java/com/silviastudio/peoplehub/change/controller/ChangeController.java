package com.silviastudio.peoplehub.change.controller;

import com.silviastudio.peoplehub.change.service.ChangeService;
import com.silviastudio.peoplehub.common.api.ApiResponse;
import com.silviastudio.peoplehub.common.api.PageQuery;
import com.silviastudio.peoplehub.common.api.PageResult;
import com.silviastudio.peoplehub.common.audit.Audit;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;

@RestController
@RequestMapping("/api/changes")
public class ChangeController {

    private final ChangeService service;

    public ChangeController(ChangeService service) {
        this.service = service;
    }

    @GetMapping
    @PreAuthorize("hasAuthority('change:view')")
    public ApiResponse<PageResult<ChangeService.ChangeVO>> list(
            PageQuery pq,
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) Long employeeId,
            @RequestParam(required = false) String type,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate effectiveFrom,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate effectiveTo) {
        return ApiResponse.ok(service.page(pq, keyword, employeeId, type, status, effectiveFrom, effectiveTo));
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAuthority('change:view')")
    public ApiResponse<ChangeService.ChangeVO> get(@PathVariable Long id) {
        return ApiResponse.ok(service.get(id));
    }

    @PostMapping
    @PreAuthorize("hasAuthority('change:create')")
    @Audit(module = "change", action = "createChange")
    public ApiResponse<ChangeService.ChangeVO> create(@RequestBody ChangeService.CreateChangeReq req) {
        return ApiResponse.ok(service.create(req));
    }

    @PostMapping("/{id}/cancel")
    @PreAuthorize("hasAuthority('change:cancel')")
    @Audit(module = "change", action = "cancelChange")
    public ApiResponse<ChangeService.ChangeVO> cancel(@PathVariable Long id,
                                                      @RequestBody(required = false) ChangeService.CancelReq req) {
        return ApiResponse.ok(service.cancel(id, req));
    }
}
