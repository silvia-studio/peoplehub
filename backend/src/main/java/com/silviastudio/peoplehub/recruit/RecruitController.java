package com.silviastudio.peoplehub.recruit;

import com.silviastudio.peoplehub.common.api.ApiResponse;
import com.silviastudio.peoplehub.common.audit.Audit;
import com.silviastudio.peoplehub.common.exception.BizException;
import com.silviastudio.peoplehub.employee.service.EmployeeService;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/recruit")
public class RecruitController {

    private final JdbcTemplate jdbc;
    private final EmployeeService employeeService;

    public RecruitController(JdbcTemplate jdbc, EmployeeService employeeService) {
        this.jdbc = jdbc;
        this.employeeService = employeeService;
    }

    public record JobVO(Long id, String title, Long deptId, String deptName, int headcount,
                        String salaryRange, String city, String description, String status, long candidateCount) {}
    public record JobReq(String title, Long deptId, Integer headcount, String salaryRange,
                         String city, String description, String status) {}
    public record CandidateVO(Long id, Long jobId, String jobTitle, String name, String mobile,
                              String email, String source, String stage, Integer rating,
                              String interviewTime, String remark, Long employeeId) {}
    public record CandidateReq(Long jobId, String name, String mobile, String email, String source,
                               String stage, Integer rating, String interviewTime, String remark) {}
    public record StageReq(String stage) {}
    public record ConvertReq(Long companyId, Long deptId, String idNumber, LocalDate hireDate, Integer probationMonths) {}

    @GetMapping("/jobs")
    @PreAuthorize("hasAuthority('recruit:view')")
    public ApiResponse<List<JobVO>> jobs() {
        String sql = "SELECT j.*, d.name AS dept_name, " +
                "(SELECT COUNT(1) FROM rec_candidate c WHERE c.job_id = j.id) AS cand_cnt " +
                "FROM rec_job j LEFT JOIN org_department d ON j.dept_id = d.id ORDER BY j.id DESC";
        return ApiResponse.ok(jdbc.query(sql, (rs, i) -> new JobVO(
                rs.getLong("id"), rs.getString("title"),
                rs.getObject("dept_id") == null ? null : rs.getLong("dept_id"),
                rs.getString("dept_name"), rs.getInt("headcount"), rs.getString("salary_range"),
                rs.getString("city"), rs.getString("description"), rs.getString("status"),
                rs.getLong("cand_cnt"))));
    }

    @PostMapping("/jobs")
    @PreAuthorize("hasAuthority('recruit:edit')")
    @Audit(module = "recruit", action = "createJob")
    public ApiResponse<Void> createJob(@RequestBody JobReq req) {
        if (req.title() == null || req.title().isBlank()) throw BizException.badRequest("职位名称不能为空");
        jdbc.update("INSERT INTO rec_job (title, dept_id, headcount, salary_range, city, description, status, created_at) VALUES (?,?,?,?,?,?,?,?)",
                req.title().trim(), req.deptId(), req.headcount() == null ? 1 : req.headcount(),
                req.salaryRange(), req.city(), req.description(),
                req.status() == null ? "OPEN" : req.status(), LocalDateTime.now());
        return ApiResponse.ok();
    }

    @GetMapping("/candidates")
    @PreAuthorize("hasAuthority('recruit:view')")
    public ApiResponse<List<CandidateVO>> candidates(@RequestParam(required = false) Long jobId) {
        String sql = "SELECT c.*, j.title AS job_title FROM rec_candidate c JOIN rec_job j ON c.job_id = j.id " +
                (jobId != null ? "WHERE c.job_id = " + jobId : "") + " ORDER BY c.id DESC";
        return ApiResponse.ok(jdbc.query(sql, (rs, i) -> new CandidateVO(
                rs.getLong("id"), rs.getLong("job_id"), rs.getString("job_title"),
                rs.getString("name"), rs.getString("mobile"), rs.getString("email"),
                rs.getString("source"), rs.getString("stage"),
                rs.getObject("rating") == null ? null : rs.getInt("rating"),
                rs.getString("interview_time"), rs.getString("remark"),
                rs.getObject("employee_id") == null ? null : rs.getLong("employee_id"))));
    }

    @PostMapping("/candidates")
    @PreAuthorize("hasAuthority('recruit:edit')")
    @Audit(module = "recruit", action = "createCandidate")
    public ApiResponse<Void> createCandidate(@RequestBody CandidateReq req) {
        if (req.jobId() == null || req.name() == null || req.name().isBlank()) {
            throw BizException.badRequest("职位和候选人姓名不能为空");
        }
        jdbc.update("INSERT INTO rec_candidate (job_id, name, mobile, email, source, stage, rating, interview_time, remark, created_at) VALUES (?,?,?,?,?,?,?,?,?,?)",
                req.jobId(), req.name().trim(), req.mobile(), req.email(),
                req.source() == null ? "BOSS" : req.source(),
                req.stage() == null ? "APPLIED" : req.stage(),
                req.rating(), req.interviewTime(), req.remark(), LocalDateTime.now());
        return ApiResponse.ok();
    }

    @PutMapping("/candidates/{id}/stage")
    @PreAuthorize("hasAuthority('recruit:edit')")
    @Audit(module = "recruit", action = "moveStage")
    public ApiResponse<Void> moveStage(@PathVariable Long id, @RequestBody StageReq req) {
        jdbc.update("UPDATE rec_candidate SET stage = ?, updated_at = ? WHERE id = ?",
                req.stage(), LocalDateTime.now(), id);
        return ApiResponse.ok();
    }

    /** 一键将 OFFER 候选人转为员工入职记录。 */
    @PostMapping("/candidates/{id}/convert-onboard")
    @PreAuthorize("hasAuthority('recruit:edit')")
    @Transactional
    @Audit(module = "recruit", action = "convertOnboard")
    public ApiResponse<Map<String, Object>> convertOnboard(@PathVariable Long id, @RequestBody ConvertReq req) {
        List<Map<String, Object>> rows = jdbc.queryForList("SELECT * FROM rec_candidate WHERE id = ?", id);
        if (rows.isEmpty()) throw BizException.notFound("候选人");
        Map<String, Object> c = rows.get(0);
        if (c.get("employee_id") != null) throw BizException.badRequest("该候选人已转入职");

        var detail = employeeService.onboard(new EmployeeService.OnboardReq(
                String.valueOf(c.get("name")), null,
                c.get("mobile") == null ? "13999990000" : String.valueOf(c.get("mobile")),
                c.get("email") == null ? null : String.valueOf(c.get("email")),
                "ID_CARD", req.idNumber(), null,
                req.companyId(), req.deptId(), null, null, null,
                "FULL_TIME", req.hireDate() == null ? LocalDate.now() : req.hireDate(),
                req.probationMonths() == null ? 3 : req.probationMonths(),
                "上海", "BACHELOR", "由招聘看板 Offer 一键转入职"
        ));
        jdbc.update("UPDATE rec_candidate SET stage = 'HIRED', employee_id = ?, updated_at = ? WHERE id = ?",
                detail.id(), LocalDateTime.now(), id);
        return ApiResponse.ok(Map.of("employeeId", detail.id(), "empNo", detail.empNo()));
    }
}
