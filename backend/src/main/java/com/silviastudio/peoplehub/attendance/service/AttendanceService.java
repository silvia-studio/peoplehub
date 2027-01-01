package com.silviastudio.peoplehub.attendance.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.silviastudio.peoplehub.attendance.entity.AttOvertime;
import com.silviastudio.peoplehub.attendance.entity.AttShift;
import com.silviastudio.peoplehub.attendance.mapper.AttOvertimeMapper;
import com.silviastudio.peoplehub.attendance.mapper.AttShiftMapper;
import com.silviastudio.peoplehub.common.exception.BizException;
import com.silviastudio.peoplehub.common.security.DataScopeSql;
import com.silviastudio.peoplehub.common.security.SecurityUtils;
import com.silviastudio.peoplehub.common.util.OrgLookup;
import com.silviastudio.peoplehub.employee.entity.Employee;
import com.silviastudio.peoplehub.employee.mapper.EmployeeMapper;
import com.silviastudio.peoplehub.leave.service.LeaveService;
import com.silviastudio.peoplehub.workflow.entity.WfInstance;
import com.silviastudio.peoplehub.workflow.service.WorkflowCompletedEvent;
import com.silviastudio.peoplehub.workflow.service.WorkflowService;
import org.springframework.context.event.EventListener;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.*;
import java.time.temporal.ChronoUnit;
import java.util.*;

@Service
public class AttendanceService {

    private final AttShiftMapper shiftMapper;
    private final AttOvertimeMapper otMapper;
    private final EmployeeMapper employeeMapper;
    private final WorkflowService workflowService;
    private final LeaveService leaveService;
    private final OrgLookup orgLookup;
    private final JdbcTemplate jdbc;
    private final Clock clock;

    public AttendanceService(AttShiftMapper shiftMapper, AttOvertimeMapper otMapper,
                             EmployeeMapper employeeMapper, WorkflowService workflowService,
                             LeaveService leaveService, OrgLookup orgLookup,
                             JdbcTemplate jdbc, Clock clock) {
        this.shiftMapper = shiftMapper;
        this.otMapper = otMapper;
        this.employeeMapper = employeeMapper;
        this.workflowService = workflowService;
        this.leaveService = leaveService;
        this.orgLookup = orgLookup;
        this.jdbc = jdbc;
        this.clock = clock;
    }

    public record HolidayVO(LocalDate holidayDate, String name, String type, int calYear) {}
    public record PunchReq(Long employeeId, LocalDateTime punchTime, String punchType, String remark) {}
    public record OvertimeReq(Long employeeId, LocalDate workDate, String startTime, String endTime,
                              BigDecimal hours, String compType, String reason) {}
    public record OvertimeVO(Long id, Long employeeId, String empNo, String employeeName, String deptName,
                             LocalDate workDate, String startTime, String endTime, BigDecimal hours,
                             String compType, String reason, String status, Long workflowInstanceId) {}
    public record DailyVO(Long employeeId, String empNo, String employeeName, String deptName,
                          LocalDate workDate, String firstIn, String lastOut, String status,
                          int lateMinutes, int earlyMinutes, BigDecimal overtimeHours, String leaveTypeCode) {}
    public record MonthlyVO(String monthKey, Long employeeId, String empNo, String employeeName, String deptName,
                            BigDecimal shouldDays, BigDecimal actualDays, int lateCount, int lateMinutes,
                            int earlyCount, int earlyMinutes, BigDecimal absentDays, BigDecimal leaveDays,
                            BigDecimal overtimeHours, boolean locked) {}

    public List<AttShift> listShifts() {
        return shiftMapper.selectList(new LambdaQueryWrapper<AttShift>().orderByDesc(AttShift::getIsDefault).orderByAsc(AttShift::getId));
    }

    public List<HolidayVO> listHolidays(int year) {
        return jdbc.query("SELECT * FROM att_holiday WHERE cal_year = ? ORDER BY holiday_date ASC",
                (rs, i) -> new HolidayVO(rs.getDate("holiday_date").toLocalDate(),
                        rs.getString("name"), rs.getString("type"), rs.getInt("cal_year")), year);
    }

    public void saveHoliday(HolidayVO req) {
        jdbc.update("DELETE FROM att_holiday WHERE holiday_date = ?", req.holidayDate());
        jdbc.update("INSERT INTO att_holiday (holiday_date, name, type, cal_year) VALUES (?,?,?,?)",
                req.holidayDate(), req.name(), req.type(), req.holidayDate().getYear());
    }

    public void deleteHoliday(LocalDate date) {
        jdbc.update("DELETE FROM att_holiday WHERE holiday_date = ?", date);
    }

    public void punch(PunchReq req) {
        Long empId = req.employeeId() != null ? req.employeeId() : SecurityUtils.currentUser().employeeId();
        if (empId == null) throw BizException.badRequest("请先选择员工或为当前账号绑定员工");
        LocalDateTime time = req.punchTime() == null ? LocalDateTime.now(clock) : req.punchTime();
        String type = req.punchType() == null || req.punchType().isBlank() ? "AUTO" : req.punchType().toUpperCase();
        jdbc.update("INSERT INTO att_punch (employee_id, punch_time, punch_type, source, remark, created_at) VALUES (?,?,?,?,?,?)",
                empId, time, type, "WEB", req.remark(), LocalDateTime.now(clock));
    }

    @Transactional
    public OvertimeVO applyOvertime(OvertimeReq req) {
        Long empId = req.employeeId() != null ? req.employeeId() : SecurityUtils.currentUser().employeeId();
        if (empId == null) throw BizException.badRequest("请先选择员工或为当前账号绑定员工");
        Employee e = employeeMapper.selectById(empId);
        if (e == null) throw BizException.notFound("员工");
        if (req.workDate() == null || req.hours() == null || req.hours().compareTo(BigDecimal.ZERO) <= 0) {
            throw BizException.badRequest("请填写有效的加班日期和时长");
        }
        String compType = req.compType() == null ? "COMP_OFF" : req.compType().toUpperCase();
        AttOvertime ot = new AttOvertime();
        ot.setEmployeeId(empId);
        ot.setWorkDate(req.workDate());
        ot.setStartTime(req.startTime() == null ? "18:30" : req.startTime());
        ot.setEndTime(req.endTime() == null ? "21:30" : req.endTime());
        ot.setHours(req.hours());
        ot.setCompType(compType);
        ot.setReason(req.reason());
        ot.setStatus("PENDING");
        otMapper.insert(ot);

        String title = e.getName() + " 申请加班 " + req.hours() + "小时（" + req.workDate() + "）";
        WfInstance inst = workflowService.startProcess("OVERTIME", "OVERTIME", ot.getId(), title, empId,
                Map.of("employeeName", e.getName(), "workDate", req.workDate().toString(), "hours", req.hours()),
                req.hours().doubleValue());
        ot.setWorkflowInstanceId(inst.getId());
        otMapper.updateById(ot);

        OrgLookup.Snapshot snap = orgLookup.load();
        return new OvertimeVO(ot.getId(), empId, e.getEmpNo(), e.getName(), snap.dept(e.getDeptId()),
                ot.getWorkDate(), ot.getStartTime(), ot.getEndTime(), ot.getHours(),
                ot.getCompType(), ot.getReason(), ot.getStatus(), ot.getWorkflowInstanceId());
    }

    @EventListener
    @Transactional
    public void onWorkflowCompleted(WorkflowCompletedEvent ev) {
        if (!"OVERTIME".equals(ev.bizType()) || ev.bizId() == null) return;
        AttOvertime ot = otMapper.selectById(ev.bizId());
        if (ot == null || !"PENDING".equals(ot.getStatus())) return;
        ot.setStatus(ev.status());
        otMapper.updateById(ot);
        if ("APPROVED".equals(ev.status()) && "COMP_OFF".equals(ot.getCompType())) {
            // 审批通过的调休加班自动折算为调休余额（8 小时 = 1 天）
            BigDecimal days = ot.getHours().divide(BigDecimal.valueOf(8), 2, RoundingMode.HALF_UP);
            leaveService.adjustBalance(ot.getEmployeeId(), "COMP_OFF", ot.getWorkDate().getYear(),
                    days, "加班转调休（" + ot.getWorkDate() + "）");
        }
    }

    public List<OvertimeVO> listOvertimes(String status) {
        String scope = DataScopeSql.employeePredicate(SecurityUtils.currentUser().dataScope(), "e", null);
        String sql = "SELECT ot.*, e.emp_no, e.name AS emp_name, d.name AS dept_name FROM att_overtime ot " +
                "JOIN hr_employee e ON ot.employee_id = e.id LEFT JOIN org_department d ON e.dept_id = d.id " +
                "WHERE " + scope + (status != null && !status.isBlank() ? " AND ot.status = '" + status.replace("'", "") + "'" : "") +
                " ORDER BY ot.id DESC";
        return jdbc.query(sql, (rs, i) -> new OvertimeVO(
                rs.getLong("id"), rs.getLong("employee_id"), rs.getString("emp_no"),
                rs.getString("emp_name"), rs.getString("dept_name"),
                rs.getDate("work_date").toLocalDate(), rs.getString("start_time"), rs.getString("end_time"),
                rs.getBigDecimal("hours"), rs.getString("comp_type"), rs.getString("reason"),
                rs.getString("status"), rs.getObject("workflow_instance_id") == null ? null : rs.getLong("workflow_instance_id")));
    }

    @Transactional
    public int recalculateMonth(String monthKey) {
        YearMonth ym = YearMonth.parse(monthKey);
        Integer lockedCnt = jdbc.queryForObject(
                "SELECT COUNT(1) FROM att_monthly WHERE month_key = ? AND locked = 1", Integer.class, monthKey);
        if (lockedCnt != null && lockedCnt > 0) {
            throw BizException.badRequest(monthKey + " 考勤月报已锁定，请先解锁后再重算");
        }

        AttShift shift = shiftMapper.selectOne(new LambdaQueryWrapper<AttShift>()
                .eq(AttShift::getIsDefault, 1).last("LIMIT 1"));
        LocalTime workStart = LocalTime.parse(shift == null ? "09:00" : shift.getWorkStart());
        LocalTime workEnd = LocalTime.parse(shift == null ? "18:00" : shift.getWorkEnd());
        int lateGrace = shift == null ? 5 : shift.getLateGraceMinutes();
        int earlyGrace = shift == null ? 0 : shift.getEarlyGraceMinutes();

        LocalDate ms = ym.atDay(1);
        LocalDate me = ym.atEndOfMonth();
        LocalDate today = LocalDate.now(clock);
        LocalDate calcEnd = me.isAfter(today) ? today : me;

        Map<LocalDate, String> holidays = new HashMap<>();
        jdbc.query("SELECT holiday_date, type FROM att_holiday WHERE holiday_date >= ? AND holiday_date <= ?",
                rs -> { holidays.put(rs.getDate("holiday_date").toLocalDate(), rs.getString("type")); }, ms, me);

        List<Employee> emps = employeeMapper.selectList(new LambdaQueryWrapper<Employee>()
                .in(Employee::getStatus, List.of("PROBATION", "REGULAR")));

        int processed = 0;
        for (Employee e : emps) {
            jdbc.update("DELETE FROM att_daily WHERE employee_id = ? AND work_date >= ? AND work_date <= ?",
                    e.getId(), ms, me);

            BigDecimal shouldDays = BigDecimal.ZERO;
            BigDecimal actualDays = BigDecimal.ZERO;
            BigDecimal absentDays = BigDecimal.ZERO;
            BigDecimal leaveDays = BigDecimal.ZERO;
            BigDecimal otHours = BigDecimal.ZERO;
            int lateCount = 0, lateMins = 0, earlyCount = 0, earlyMins = 0;

            for (LocalDate d = ms; !d.isAfter(calcEnd); d = d.plusDays(1)) {
                if (e.getHireDate() != null && d.isBefore(e.getHireDate())) continue;
                String hType = holidays.get(d);
                boolean isWeekend = d.getDayOfWeek() == DayOfWeek.SATURDAY || d.getDayOfWeek() == DayOfWeek.SUNDAY;
                boolean isHoliday = "HOLIDAY".equals(hType);
                boolean isWorkday = "WORKDAY".equals(hType) || (!isWeekend && !isHoliday);

                // 当日已批准请假
                List<String> leaves = jdbc.queryForList(
                        "SELECT leave_type_code FROM lv_request WHERE employee_id = ? AND status = 'APPROVED' " +
                        "AND start_date <= ? AND end_date >= ? LIMIT 1", String.class, e.getId(), d, d);
                // 当日已批准加班
                BigDecimal dayOt = jdbc.queryForObject(
                        "SELECT COALESCE(SUM(hours), 0) FROM att_overtime WHERE employee_id = ? AND status = 'APPROVED' AND work_date = ?",
                        BigDecimal.class, e.getId(), d);
                if (dayOt == null) dayOt = BigDecimal.ZERO;
                otHours = otHours.add(dayOt);

                // 打卡记录
                List<LocalDateTime> punches = jdbc.query(
                        "SELECT punch_time FROM att_punch WHERE employee_id = ? AND punch_time >= ? AND punch_time < ? ORDER BY punch_time ASC",
                        (rs, i) -> rs.getTimestamp("punch_time").toLocalDateTime(),
                        e.getId(), d.atStartOfDay(), d.plusDays(1).atStartOfDay());
                LocalDateTime firstIn = punches.isEmpty() ? null : punches.get(0);
                LocalDateTime lastOut = punches.size() >= 2 ? punches.get(punches.size() - 1) : null;

                String status;
                int lm = 0, em = 0;
                String leaveCode = null;
                if (isHoliday) {
                    status = "HOLIDAY";
                } else if (!isWorkday) {
                    status = "REST";
                } else {
                    shouldDays = shouldDays.add(BigDecimal.ONE);
                    if (!leaves.isEmpty()) {
                        status = "LEAVE";
                        leaveCode = leaves.get(0);
                        leaveDays = leaveDays.add(BigDecimal.ONE);
                    } else if (firstIn == null) {
                        status = "ABSENT";
                        absentDays = absentDays.add(BigDecimal.ONE);
                    } else {
                        actualDays = actualDays.add(BigDecimal.ONE);
                        long lateDiff = ChronoUnit.MINUTES.between(workStart, firstIn.toLocalTime());
                        if (lateDiff > lateGrace) lm = (int) lateDiff;
                        if (lastOut != null) {
                            long earlyDiff = ChronoUnit.MINUTES.between(lastOut.toLocalTime(), workEnd);
                            if (earlyDiff > earlyGrace) em = (int) earlyDiff;
                        }
                        if (lm > 0) {
                            status = "LATE";
                            lateCount++;
                            lateMins += lm;
                        } else if (em > 0) {
                            status = "EARLY";
                            earlyCount++;
                            earlyMins += em;
                        } else {
                            status = "NORMAL";
                        }
                    }
                }
                jdbc.update("INSERT INTO att_daily (employee_id, work_date, shift_id, first_in, last_out, status, late_minutes, early_minutes, overtime_hours, leave_type_code) VALUES (?,?,?,?,?,?,?,?,?,?)",
                        e.getId(), d, shift == null ? null : shift.getId(), firstIn, lastOut, status, lm, em, dayOt, leaveCode);
            }

            jdbc.update("DELETE FROM att_monthly WHERE month_key = ? AND employee_id = ?", monthKey, e.getId());
            jdbc.update("INSERT INTO att_monthly (month_key, employee_id, dept_id, should_days, actual_days, late_count, late_minutes, early_count, early_minutes, absent_days, leave_days, overtime_hours, locked) VALUES (?,?,?,?,?,?,?,?,?,?,?,?,0)",
                    monthKey, e.getId(), e.getDeptId(), shouldDays, actualDays, lateCount, lateMins, earlyCount, earlyMins, absentDays, leaveDays, otHours);
            processed++;
        }
        return processed;
    }

    public List<DailyVO> listDaily(String monthKey, Long employeeId) {
        YearMonth ym = YearMonth.parse(monthKey);
        String scope = DataScopeSql.employeePredicate(SecurityUtils.currentUser().dataScope(), "e", null);
        String sql = "SELECT d.*, e.emp_no, e.name AS emp_name, dept.name AS dept_name FROM att_daily d " +
                "JOIN hr_employee e ON d.employee_id = e.id LEFT JOIN org_department dept ON e.dept_id = dept.id " +
                "WHERE " + scope + " AND d.work_date >= ? AND d.work_date <= ?" +
                (employeeId != null ? " AND d.employee_id = " + employeeId : "") +
                " ORDER BY d.work_date DESC, e.emp_no ASC LIMIT 500";
        return jdbc.query(sql, (rs, i) -> new DailyVO(
                rs.getLong("employee_id"), rs.getString("emp_no"), rs.getString("emp_name"), rs.getString("dept_name"),
                rs.getDate("work_date").toLocalDate(),
                rs.getTimestamp("first_in") == null ? null : rs.getTimestamp("first_in").toLocalDateTime().toLocalTime().toString().substring(0, 5),
                rs.getTimestamp("last_out") == null ? null : rs.getTimestamp("last_out").toLocalDateTime().toLocalTime().toString().substring(0, 5),
                rs.getString("status"), rs.getInt("late_minutes"), rs.getInt("early_minutes"),
                rs.getBigDecimal("overtime_hours"), rs.getString("leave_type_code")),
                ym.atDay(1), ym.atEndOfMonth());
    }

    public List<MonthlyVO> listMonthly(String monthKey) {
        String scope = DataScopeSql.employeePredicate(SecurityUtils.currentUser().dataScope(), "e", null);
        String sql = "SELECT m.*, e.emp_no, e.name AS emp_name, d.name AS dept_name FROM att_monthly m " +
                "JOIN hr_employee e ON m.employee_id = e.id LEFT JOIN org_department d ON m.dept_id = d.id " +
                "WHERE " + scope + " AND m.month_key = ? ORDER BY e.emp_no ASC";
        return jdbc.query(sql, (rs, i) -> new MonthlyVO(
                rs.getString("month_key"), rs.getLong("employee_id"), rs.getString("emp_no"),
                rs.getString("emp_name"), rs.getString("dept_name"),
                rs.getBigDecimal("should_days"), rs.getBigDecimal("actual_days"),
                rs.getInt("late_count"), rs.getInt("late_minutes"),
                rs.getInt("early_count"), rs.getInt("early_minutes"),
                rs.getBigDecimal("absent_days"), rs.getBigDecimal("leave_days"),
                rs.getBigDecimal("overtime_hours"), rs.getInt("locked") == 1), monthKey);
    }

    public void setMonthlyLock(String monthKey, boolean locked) {
        jdbc.update("UPDATE att_monthly SET locked = ?, locked_at = ?, locked_by = ? WHERE month_key = ?",
                locked ? 1 : 0, locked ? LocalDateTime.now(clock) : null,
                locked ? SecurityUtils.currentUserIdOrNull() : null, monthKey);
    }
}
