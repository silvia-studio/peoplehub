package com.silviastudio.peoplehub.perf;

import com.silviastudio.peoplehub.common.api.ApiResponse;
import com.silviastudio.peoplehub.common.audit.Audit;
import com.silviastudio.peoplehub.common.exception.BizException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

@RestController
@RequestMapping("/api/perf")
public class PerfController {

    private final JdbcTemplate jdbc;

    public PerfController(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public record CycleVO(Long id, String name, String period, LocalDate startDate,
                          LocalDate endDate, String status, long reviewCount) {}
    public record CycleReq(String name, String period, LocalDate startDate, LocalDate endDate, String status) {}
    public record ReviewVO(Long id, Long cycleId, String cycleName, Long employeeId, String empNo,
                           String employeeName, String deptName, String selfSummary, BigDecimal selfScore,
                           String managerComment, BigDecimal managerScore, String finalGrade, String status) {}
    public record EvalReq(String selfSummary, BigDecimal selfScore, String managerComment,
                          BigDecimal managerScore, String finalGrade) {}

    @GetMapping("/cycles")
    @PreAuthorize("hasAuthority('perf:view')")
    public ApiResponse<List<CycleVO>> cycles() {
        String sql = "SELECT c.*, (SELECT COUNT(1) FROM perf_review r WHERE r.cycle_id = c.id) AS cnt " +
                "FROM perf_cycle c ORDER BY c.id DESC";
        return ApiResponse.ok(jdbc.query(sql, (rs, i) -> new CycleVO(
                rs.getLong("id"), rs.getString("name"), rs.getString("period"),
                rs.getDate("start_date") == null ? null : rs.getDate("start_date").toLocalDate(),
                rs.getDate("end_date") == null ? null : rs.getDate("end_date").toLocalDate(),
                rs.getString("status"), rs.getLong("cnt"))));
    }

    @PostMapping("/cycles")
    @PreAuthorize("hasAuthority('perf:manage')")
    @Transactional
    @Audit(module = "perf", action = "createCycle")
    public ApiResponse<Void> createCycle(@RequestBody CycleReq req) {
        if (req.name() == null || req.name().isBlank()) throw BizException.badRequest("考核周期名称不能为空");
        jdbc.update("INSERT INTO perf_cycle (name, period, start_date, end_date, status, created_at) VALUES (?,?,?,?, 'OPEN', ?)",
                req.name().trim(), req.period() == null ? "季度" : req.period(),
                req.startDate(), req.endDate(), LocalDateTime.now());
        Long cycleId = jdbc.queryForObject("SELECT MAX(id) FROM perf_cycle", Long.class);
        // 自动为所有在职员工生成绩效考核单
        List<Long> empIds = jdbc.queryForList(
                "SELECT id FROM hr_employee WHERE status IN ('PROBATION','REGULAR')", Long.class);
        for (Long empId : empIds) {
            jdbc.update("INSERT INTO perf_review (cycle_id, employee_id, status, created_at) VALUES (?, ?, 'SELF_EVAL', ?)",
                    cycleId, empId, LocalDateTime.now());
        }
        return ApiResponse.ok();
    }

    @GetMapping("/reviews")
    @PreAuthorize("hasAuthority('perf:view')")
    public ApiResponse<List<ReviewVO>> reviews(@RequestParam(required = false) Long cycleId) {
        String sql = "SELECT r.*, c.name AS cycle_name, e.emp_no, e.name AS emp_name, d.name AS dept_name " +
                "FROM perf_review r JOIN perf_cycle c ON r.cycle_id = c.id " +
                "JOIN hr_employee e ON r.employee_id = e.id LEFT JOIN org_department d ON e.dept_id = d.id " +
                (cycleId != null ? "WHERE r.cycle_id = " + cycleId : "") + " ORDER BY r.id DESC";
        return ApiResponse.ok(jdbc.query(sql, (rs, i) -> new ReviewVO(
                rs.getLong("id"), rs.getLong("cycle_id"), rs.getString("cycle_name"),
                rs.getLong("employee_id"), rs.getString("emp_no"), rs.getString("emp_name"),
                rs.getString("dept_name"), rs.getString("self_summary"), rs.getBigDecimal("self_score"),
                rs.getString("manager_comment"), rs.getBigDecimal("manager_score"),
                rs.getString("final_grade"), rs.getString("status"))));
    }

    @PutMapping("/reviews/{id}/self")
    @PreAuthorize("hasAuthority('perf:view')")
    @Audit(module = "perf", action = "selfEval")
    public ApiResponse<Void> selfEval(@PathVariable Long id, @RequestBody EvalReq req) {
        jdbc.update("UPDATE perf_review SET self_summary = ?, self_score = ?, status = 'MANAGER_EVAL', updated_at = ? WHERE id = ?",
                req.selfSummary(), req.selfScore(), LocalDateTime.now(), id);
        return ApiResponse.ok();
    }

    @PutMapping("/reviews/{id}/manager")
    @PreAuthorize("hasAuthority('perf:manage')")
    @Audit(module = "perf", action = "managerEval")
    public ApiResponse<Void> managerEval(@PathVariable Long id, @RequestBody EvalReq req) {
        jdbc.update("UPDATE perf_review SET manager_comment = ?, manager_score = ?, final_grade = ?, status = 'DONE', updated_at = ? WHERE id = ?",
                req.managerComment(), req.managerScore(), req.finalGrade(), LocalDateTime.now(), id);
        return ApiResponse.ok();
    }
}
