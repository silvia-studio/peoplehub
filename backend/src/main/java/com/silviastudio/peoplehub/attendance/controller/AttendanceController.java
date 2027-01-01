package com.silviastudio.peoplehub.attendance.controller;

import com.silviastudio.peoplehub.attendance.entity.AttShift;
import com.silviastudio.peoplehub.attendance.service.AttendanceService;
import com.silviastudio.peoplehub.common.api.ApiResponse;
import com.silviastudio.peoplehub.common.audit.Audit;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/attendance")
public class AttendanceController {

    private final AttendanceService service;

    public AttendanceController(AttendanceService service) {
        this.service = service;
    }

    @GetMapping("/shifts")
    @PreAuthorize("hasAuthority('attendance:view')")
    public ApiResponse<List<AttShift>> shifts() {
        return ApiResponse.ok(service.listShifts());
    }

    @GetMapping("/holidays")
    @PreAuthorize("hasAuthority('attendance:view')")
    public ApiResponse<List<AttendanceService.HolidayVO>> holidays(@RequestParam(required = false) Integer year) {
        return ApiResponse.ok(service.listHolidays(year == null ? LocalDate.now().getYear() : year));
    }

    @PostMapping("/holidays")
    @PreAuthorize("hasAuthority('attendance:manage')")
    @Audit(module = "attendance", action = "saveHoliday")
    public ApiResponse<Void> saveHoliday(@RequestBody AttendanceService.HolidayVO req) {
        service.saveHoliday(req);
        return ApiResponse.ok();
    }

    @DeleteMapping("/holidays/{date}")
    @PreAuthorize("hasAuthority('attendance:manage')")
    public ApiResponse<Void> deleteHoliday(@PathVariable @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date) {
        service.deleteHoliday(date);
        return ApiResponse.ok();
    }

    @PostMapping("/punches")
    @PreAuthorize("hasAuthority('attendance:punch')")
    @Audit(module = "attendance", action = "punch")
    public ApiResponse<Void> punch(@RequestBody AttendanceService.PunchReq req) {
        service.punch(req);
        return ApiResponse.ok();
    }

    @GetMapping("/overtimes")
    @PreAuthorize("hasAuthority('attendance:view')")
    public ApiResponse<List<AttendanceService.OvertimeVO>> overtimes(@RequestParam(required = false) String status) {
        return ApiResponse.ok(service.listOvertimes(status));
    }

    @PostMapping("/overtimes")
    @PreAuthorize("hasAuthority('attendance:punch')")
    @Audit(module = "attendance", action = "applyOvertime")
    public ApiResponse<AttendanceService.OvertimeVO> applyOvertime(@RequestBody AttendanceService.OvertimeReq req) {
        return ApiResponse.ok(service.applyOvertime(req));
    }

    @PostMapping("/recalculate")
    @PreAuthorize("hasAuthority('attendance:manage')")
    @Audit(module = "attendance", action = "recalculate")
    public ApiResponse<Map<String, Integer>> recalculate(@RequestParam(required = false) String month) {
        String mk = month == null || month.isBlank() ? YearMonth.now().toString() : month;
        return ApiResponse.ok(Map.of("processed", service.recalculateMonth(mk)));
    }

    @GetMapping("/daily")
    @PreAuthorize("hasAuthority('attendance:view')")
    public ApiResponse<List<AttendanceService.DailyVO>> daily(
            @RequestParam(required = false) String month,
            @RequestParam(required = false) Long employeeId) {
        String mk = month == null || month.isBlank() ? YearMonth.now().toString() : month;
        return ApiResponse.ok(service.listDaily(mk, employeeId));
    }

    @GetMapping("/monthly")
    @PreAuthorize("hasAuthority('attendance:view')")
    public ApiResponse<List<AttendanceService.MonthlyVO>> monthly(@RequestParam(required = false) String month) {
        String mk = month == null || month.isBlank() ? YearMonth.now().toString() : month;
        return ApiResponse.ok(service.listMonthly(mk));
    }

    @PostMapping("/monthly/lock")
    @PreAuthorize("hasAuthority('attendance:manage')")
    @Audit(module = "attendance", action = "lockMonthly")
    public ApiResponse<Void> lock(@RequestParam String month, @RequestParam(defaultValue = "true") boolean locked) {
        service.setMonthlyLock(month, locked);
        return ApiResponse.ok();
    }
}
