package com.silviastudio.peoplehub.tenant;

import com.silviastudio.peoplehub.common.api.ApiResponse;
import com.silviastudio.peoplehub.common.audit.Audit;
import com.silviastudio.peoplehub.common.exception.BizException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

@RestController
@RequestMapping("/api/tenants")
@PreAuthorize("hasAuthority('tenant:manage')")
public class TenantController {

    private final JdbcTemplate jdbc;

    public TenantController(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public record TenantVO(Long id, String code, String name, String planCode, int maxEmployees,
                           long activeEmployees, String contactName, String contactEmail,
                           LocalDate expireDate, int status) {}
    public record TenantReq(String code, String name, String planCode, Integer maxEmployees,
                            String contactName, String contactEmail, LocalDate expireDate, Integer status) {}

    @GetMapping
    public ApiResponse<List<TenantVO>> list() {
        String sql = "SELECT t.*, (SELECT COUNT(1) FROM hr_employee e JOIN org_company c ON e.company_id = c.id " +
                "WHERE c.tenant_id = t.id AND e.status IN ('PENDING','PROBATION','REGULAR')) AS active_cnt " +
                "FROM sys_tenant t ORDER BY t.id ASC";
        List<TenantVO> list = jdbc.query(sql, (rs, i) -> new TenantVO(
                rs.getLong("id"), rs.getString("code"), rs.getString("name"),
                rs.getString("plan_code"), rs.getInt("max_employees"), rs.getLong("active_cnt"),
                rs.getString("contact_name"), rs.getString("contact_email"),
                rs.getDate("expire_date") == null ? null : rs.getDate("expire_date").toLocalDate(),
                rs.getInt("status")));
        return ApiResponse.ok(list);
    }

    @PostMapping
    @Audit(module = "tenant", action = "createTenant")
    public ApiResponse<Void> create(@RequestBody TenantReq req) {
        if (req.code() == null || req.code().isBlank() || req.name() == null || req.name().isBlank()) {
            throw BizException.badRequest("租户编码和名称不能为空");
        }
        String code = req.code().trim().toUpperCase();
        Integer cnt = jdbc.queryForObject("SELECT COUNT(1) FROM sys_tenant WHERE code = ?", Integer.class, code);
        if (cnt != null && cnt > 0) throw BizException.badRequest("租户编码已存在");
        jdbc.update("INSERT INTO sys_tenant (code, name, plan_code, max_employees, contact_name, contact_email, expire_date, status, created_at) VALUES (?,?,?,?,?,?,?,1,?)",
                code, req.name().trim(),
                req.planCode() == null ? "PRO" : req.planCode(),
                req.maxEmployees() == null ? 200 : req.maxEmployees(),
                req.contactName(), req.contactEmail(), req.expireDate(), LocalDateTime.now());
        return ApiResponse.ok();
    }

    @PutMapping("/{id}")
    @Audit(module = "tenant", action = "updateTenant")
    public ApiResponse<Void> update(@PathVariable Long id, @RequestBody TenantReq req) {
        jdbc.update("UPDATE sys_tenant SET name = COALESCE(?, name), plan_code = COALESCE(?, plan_code), " +
                        "max_employees = COALESCE(?, max_employees), contact_name = ?, contact_email = ?, " +
                        "expire_date = ?, status = COALESCE(?, status), updated_at = ? WHERE id = ?",
                req.name(), req.planCode(), req.maxEmployees(), req.contactName(), req.contactEmail(),
                req.expireDate(), req.status(), LocalDateTime.now(), id);
        return ApiResponse.ok();
    }
}
