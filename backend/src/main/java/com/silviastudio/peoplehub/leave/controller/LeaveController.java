package com.silviastudio.peoplehub.leave.controller;

import com.silviastudio.peoplehub.common.api.ApiResponse;
import com.silviastudio.peoplehub.common.audit.Audit;
import com.silviastudio.peoplehub.leave.entity.LvType;
import com.silviastudio.peoplehub.leave.service.LeaveService;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/leave")
public class LeaveController {

    private final LeaveService leaveService;

    public LeaveController(LeaveService leaveService) {
        this.leaveService = leaveService;
    }

    public record AdjustReq(Long employeeId, String leaveTypeCode, int year, BigDecimal delta, String reason) {}

    @GetMapping("/types")
    @PreAuthorize("hasAnyAuthority('leave:view','leave:apply')")
    public ApiResponse<List<LvType>> types() {
        return ApiResponse.ok(leaveService.listTypes());
    }

    @GetMapping("/balances")
    @PreAuthorize("hasAuthority('leave:view')")
    public ApiResponse<List<LeaveService.BalanceVO>> balances(
            @RequestParam(required = false) Integer year,
            @RequestParam(required = false) Long employeeId,
            @RequestParam(required = false) String leaveTypeCode) {
        int y = year == null ? LocalDate.now().getYear() : year;
        return ApiResponse.ok(leaveService.listBalances(y, employeeId, leaveTypeCode));
    }

    @PostMapping("/balances/grant-annual")
    @PreAuthorize("hasAuthority('leave:manage')")
    @Audit(module = "leave", action = "grantAnnual")
    public ApiResponse<Map<String, Integer>> grantAnnual(@RequestParam(required = false) Integer year) {
        int y = year == null ? LocalDate.now().getYear() : year;
        return ApiResponse.ok(Map.of("granted", leaveService.grantAnnualLeave(y)));
    }

    @PostMapping("/balances/adjust")
    @PreAuthorize("hasAuthority('leave:manage')")
    @Audit(module = "leave", action = "adjustBalance")
    public ApiResponse<Void> adjust(@RequestBody AdjustReq req) {
        leaveService.adjustBalance(req.employeeId(), req.leaveTypeCode(), req.year(), req.delta(), req.reason());
        return ApiResponse.ok();
    }

    @GetMapping("/requests")
    @PreAuthorize("hasAuthority('leave:view')")
    public ApiResponse<List<LeaveService.RequestVO>> requests(
            @RequestParam(required = false) String status,
            @RequestParam(required = false) Long employeeId) {
        return ApiResponse.ok(leaveService.listRequests(status, employeeId));
    }

    @PostMapping("/requests")
    @PreAuthorize("hasAuthority('leave:apply')")
    @Audit(module = "leave", action = "applyLeave")
    public ApiResponse<LeaveService.RequestVO> apply(@RequestBody LeaveService.ApplyReq req) {
        return ApiResponse.ok(leaveService.apply(req));
    }
}
