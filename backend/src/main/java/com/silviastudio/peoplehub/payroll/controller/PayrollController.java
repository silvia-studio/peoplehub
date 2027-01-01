package com.silviastudio.peoplehub.payroll.controller;

import com.silviastudio.peoplehub.common.api.ApiResponse;
import com.silviastudio.peoplehub.common.audit.Audit;
import com.silviastudio.peoplehub.payroll.entity.PayBatch;
import com.silviastudio.peoplehub.payroll.entity.PaySalaryProfile;
import com.silviastudio.peoplehub.payroll.entity.PaySiScheme;
import com.silviastudio.peoplehub.payroll.service.PayrollService;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.time.YearMonth;
import java.util.List;

@RestController
@RequestMapping("/api/payroll")
public class PayrollController {

    private final PayrollService service;

    public PayrollController(PayrollService service) {
        this.service = service;
    }

    public record MySlipsReq(String password) {}

    @GetMapping("/schemes")
    @PreAuthorize("hasAuthority('payroll:view')")
    public ApiResponse<List<PaySiScheme>> schemes() {
        return ApiResponse.ok(service.listSchemes());
    }

    @PostMapping("/schemes")
    @PreAuthorize("hasAuthority('payroll:config')")
    @Audit(module = "payroll", action = "saveScheme")
    public ApiResponse<PaySiScheme> saveScheme(@RequestBody PaySiScheme s) {
        return ApiResponse.ok(service.saveScheme(s));
    }

    @GetMapping("/profiles")
    @PreAuthorize("hasAuthority('payroll:view')")
    public ApiResponse<List<PayrollService.ProfileVO>> profiles() {
        return ApiResponse.ok(service.listProfiles());
    }

    @PostMapping("/profiles")
    @PreAuthorize("hasAuthority('payroll:config')")
    @Audit(module = "payroll", action = "saveProfile")
    public ApiResponse<PaySalaryProfile> saveProfile(@RequestBody PaySalaryProfile req) {
        return ApiResponse.ok(service.saveProfile(req));
    }

    @GetMapping("/batches")
    @PreAuthorize("hasAuthority('payroll:view')")
    public ApiResponse<List<PayBatch>> batches() {
        return ApiResponse.ok(service.listBatches());
    }

    @PostMapping("/batches/run")
    @PreAuthorize("hasAuthority('payroll:run')")
    @Audit(module = "payroll", action = "runBatch")
    public ApiResponse<PayBatch> run(@RequestParam(required = false) String month) {
        String mk = month == null || month.isBlank() ? YearMonth.now().toString() : month;
        return ApiResponse.ok(service.runBatch(mk));
    }

    @PostMapping("/batches/{id}/lock")
    @PreAuthorize("hasAuthority('payroll:lock')")
    @Audit(module = "payroll", action = "lockBatch")
    public ApiResponse<PayBatch> lock(@PathVariable Long id) {
        return ApiResponse.ok(service.lockBatch(id));
    }

    @PostMapping("/batches/{id}/pay")
    @PreAuthorize("hasAuthority('payroll:lock')")
    @Audit(module = "payroll", action = "payBatch")
    public ApiResponse<PayBatch> pay(@PathVariable Long id) {
        return ApiResponse.ok(service.payBatch(id));
    }

    @GetMapping("/batches/{id}/slips")
    @PreAuthorize("hasAuthority('payroll:view')")
    public ApiResponse<List<PayrollService.SlipVO>> slips(@PathVariable Long id) {
        return ApiResponse.ok(service.listSlipsByBatch(id));
    }

    /** 员工自助：二次密码验证后查看本人已发放工资条。 */
    @PostMapping("/my-slips")
    public ApiResponse<List<PayrollService.SlipVO>> mySlips(@RequestBody MySlipsReq req) {
        return ApiResponse.ok(service.myPaidSlips(req.password()));
    }
}
