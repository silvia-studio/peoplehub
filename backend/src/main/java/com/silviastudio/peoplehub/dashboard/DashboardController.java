package com.silviastudio.peoplehub.dashboard;

import com.silviastudio.peoplehub.common.api.ApiResponse;
import com.silviastudio.peoplehub.common.security.DataScopeSql;
import com.silviastudio.peoplehub.common.security.SecurityUtils;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/dashboard")
@PreAuthorize("hasAuthority('dashboard:view')")
public class DashboardController {

    private final JdbcTemplate jdbc;
    private final Clock clock;

    public DashboardController(JdbcTemplate jdbc, Clock clock) {
        this.jdbc = jdbc;
        this.clock = clock;
    }

    public record NameCount(String name, long count) {}
    public record TrendItem(String month, long onboard, long resign, long headcount) {}
    public record SummaryVO(long activeCount, long probationCount, long pendingOnboardCount,
                            long monthOnboard, long monthResign, double monthTurnoverRate,
                            List<NameCount> byCompany, List<NameCount> byDept,
                            List<NameCount> byEmploymentType, List<TrendItem> trend) {}

    public record TodoItem(Long employeeId, Long contractId, Long changeId,
                           String name, String deptName, String type, String date, long days) {}
    public record TodosVO(List<TodoItem> probationDue, List<TodoItem> contractExpiring,
                          List<TodoItem> pendingChanges, List<TodoItem> pendingOnboard) {}

    @GetMapping("/summary")
    public ApiResponse<SummaryVO> summary() {
        String scope = DataScopeSql.employeePredicate(SecurityUtils.currentUser().dataScope(), "e", null);
        LocalDate today = LocalDate.now(clock);
        YearMonth ym = YearMonth.from(today);
        LocalDate monthStart = ym.atDay(1);
        LocalDate monthEnd = ym.atEndOfMonth();

        long active = queryCount("SELECT COUNT(1) FROM hr_employee e WHERE " + scope + " AND e.status IN ('PROBATION','REGULAR')");
        long probation = queryCount("SELECT COUNT(1) FROM hr_employee e WHERE " + scope + " AND e.status = 'PROBATION'");
        long pending = queryCount("SELECT COUNT(1) FROM hr_employee e WHERE " + scope + " AND e.status = 'PENDING'");
        long monthOnboard = queryCount("SELECT COUNT(1) FROM hr_employee e WHERE " + scope
                + " AND e.hire_date >= ? AND e.hire_date <= ? AND e.status <> 'PENDING'", monthStart, monthEnd);
        long monthResign = queryCount("SELECT COUNT(1) FROM hr_employee e WHERE " + scope
                + " AND e.resign_date >= ? AND e.resign_date <= ?", monthStart, monthEnd);

        long startHeadcount = queryCount("SELECT COUNT(1) FROM hr_employee e WHERE " + scope
                + " AND e.hire_date < ? AND (e.resign_date IS NULL OR e.resign_date >= ?)", monthStart, monthStart);
        double avg = (startHeadcount + active) / 2.0;
        double turnover = avg <= 0 ? 0.0 : BigDecimal.valueOf(monthResign / avg * 100.0)
                .setScale(2, RoundingMode.HALF_UP).doubleValue();

        List<NameCount> byCompany = jdbc.query(
                "SELECT c.name, COUNT(1) AS cnt FROM hr_employee e JOIN org_company c ON e.company_id = c.id " +
                "WHERE " + scope + " AND e.status IN ('PROBATION','REGULAR') GROUP BY c.id, c.name ORDER BY cnt DESC",
                (rs, i) -> new NameCount(rs.getString("name"), rs.getLong("cnt")));

        List<NameCount> byDept = jdbc.query(
                "SELECT d.name, COUNT(1) AS cnt FROM hr_employee e JOIN org_department d ON e.dept_id = d.id " +
                "WHERE " + scope + " AND e.status IN ('PROBATION','REGULAR') GROUP BY d.id, d.name ORDER BY cnt DESC",
                (rs, i) -> new NameCount(rs.getString("name"), rs.getLong("cnt")));

        List<NameCount> byType = jdbc.query(
                "SELECT e.employment_type AS name, COUNT(1) AS cnt FROM hr_employee e " +
                "WHERE " + scope + " AND e.status IN ('PROBATION','REGULAR') GROUP BY e.employment_type ORDER BY cnt DESC",
                (rs, i) -> new NameCount(rs.getString("name"), rs.getLong("cnt")));

        List<TrendItem> trend = new ArrayList<>();
        for (int i = 11; i >= 0; i--) {
            YearMonth m = ym.minusMonths(i);
            LocalDate ms = m.atDay(1);
            LocalDate me = m.atEndOfMonth();
            long ob = queryCount("SELECT COUNT(1) FROM hr_employee e WHERE " + scope
                    + " AND e.hire_date >= ? AND e.hire_date <= ? AND e.hire_date <= ?", ms, me, today);
            long rs = queryCount("SELECT COUNT(1) FROM hr_employee e WHERE " + scope
                    + " AND e.resign_date >= ? AND e.resign_date <= ? AND e.resign_date <= ?", ms, me, today);
            long hc = queryCount("SELECT COUNT(1) FROM hr_employee e WHERE " + scope
                    + " AND e.hire_date <= ? AND (e.resign_date IS NULL OR e.resign_date > ?) AND e.hire_date <= ?", me, me, today);
            trend.add(new TrendItem(m.toString(), ob, rs, hc));
        }

        return ApiResponse.ok(new SummaryVO(active, probation, pending, monthOnboard, monthResign, turnover,
                byCompany, byDept, byType, trend));
    }

    @GetMapping("/todos")
    public ApiResponse<TodosVO> todos() {
        String scope = DataScopeSql.employeePredicate(SecurityUtils.currentUser().dataScope(), "e", null);
        LocalDate today = LocalDate.now(clock);

        List<TodoItem> probationDue = jdbc.query(
                "SELECT e.id, e.name, d.name AS dept_name, e.probation_end_date AS dt FROM hr_employee e " +
                "LEFT JOIN org_department d ON e.dept_id = d.id " +
                "WHERE " + scope + " AND e.status = 'PROBATION' AND e.probation_end_date IS NOT NULL " +
                "AND e.probation_end_date <= ? ORDER BY e.probation_end_date ASC LIMIT 20",
                (rs, i) -> {
                    LocalDate dt = rs.getDate("dt").toLocalDate();
                    return new TodoItem(rs.getLong("id"), null, null, rs.getString("name"),
                            rs.getString("dept_name"), null, dt.toString(), ChronoUnit.DAYS.between(today, dt));
                }, today.plusDays(30));

        List<TodoItem> contractExpiring = jdbc.query(
                "SELECT c.id AS cid, e.id AS eid, e.name, d.name AS dept_name, c.end_date AS dt FROM hr_contract c " +
                "JOIN hr_employee e ON c.employee_id = e.id LEFT JOIN org_department d ON e.dept_id = d.id " +
                "WHERE " + scope + " AND c.status = 'ACTIVE' AND c.end_date IS NOT NULL " +
                "AND c.end_date <= ? ORDER BY c.end_date ASC LIMIT 20",
                (rs, i) -> {
                    LocalDate dt = rs.getDate("dt").toLocalDate();
                    return new TodoItem(rs.getLong("eid"), rs.getLong("cid"), null, rs.getString("name"),
                            rs.getString("dept_name"), null, dt.toString(), ChronoUnit.DAYS.between(today, dt));
                }, today.plusDays(60));

        List<TodoItem> pendingChanges = jdbc.query(
                "SELECT ch.id AS chid, e.id AS eid, e.name, d.name AS dept_name, ch.type, ch.effective_date AS dt " +
                "FROM hr_employee_change ch JOIN hr_employee e ON ch.employee_id = e.id " +
                "LEFT JOIN org_department d ON e.dept_id = d.id " +
                "WHERE " + scope + " AND ch.status = 'PENDING' AND ch.effective_date <= ? " +
                "ORDER BY ch.effective_date ASC LIMIT 20",
                (rs, i) -> {
                    LocalDate dt = rs.getDate("dt").toLocalDate();
                    return new TodoItem(rs.getLong("eid"), null, rs.getLong("chid"), rs.getString("name"),
                            rs.getString("dept_name"), rs.getString("type"), dt.toString(),
                            ChronoUnit.DAYS.between(today, dt));
                }, today.plusDays(30));

        List<TodoItem> pendingOnboard = jdbc.query(
                "SELECT e.id, e.name, d.name AS dept_name, e.hire_date AS dt FROM hr_employee e " +
                "LEFT JOIN org_department d ON e.dept_id = d.id " +
                "WHERE " + scope + " AND e.status = 'PENDING' ORDER BY e.hire_date ASC LIMIT 20",
                (rs, i) -> {
                    LocalDate dt = rs.getDate("dt").toLocalDate();
                    return new TodoItem(rs.getLong("id"), null, null, rs.getString("name"),
                            rs.getString("dept_name"), null, dt.toString(), ChronoUnit.DAYS.between(today, dt));
                });

        return ApiResponse.ok(new TodosVO(probationDue, contractExpiring, pendingChanges, pendingOnboard));
    }

    private long queryCount(String sql, Object... args) {
        Long val = jdbc.queryForObject(sql, Long.class, args);
        return val == null ? 0L : val;
    }
}
