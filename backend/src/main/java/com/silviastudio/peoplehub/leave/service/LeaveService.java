package com.silviastudio.peoplehub.leave.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.silviastudio.peoplehub.common.exception.BizException;
import com.silviastudio.peoplehub.common.security.DataScopeSql;
import com.silviastudio.peoplehub.common.security.SecurityUtils;
import com.silviastudio.peoplehub.common.util.OrgLookup;
import com.silviastudio.peoplehub.employee.entity.Employee;
import com.silviastudio.peoplehub.employee.mapper.EmployeeMapper;
import com.silviastudio.peoplehub.leave.entity.LvBalance;
import com.silviastudio.peoplehub.leave.entity.LvRequest;
import com.silviastudio.peoplehub.leave.entity.LvType;
import com.silviastudio.peoplehub.leave.mapper.LvBalanceMapper;
import com.silviastudio.peoplehub.leave.mapper.LvRequestMapper;
import com.silviastudio.peoplehub.leave.mapper.LvTypeMapper;
import com.silviastudio.peoplehub.workflow.entity.WfInstance;
import com.silviastudio.peoplehub.workflow.service.WorkflowCompletedEvent;
import com.silviastudio.peoplehub.workflow.service.WorkflowService;
import org.springframework.context.event.EventListener;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.*;
import java.util.*;

@Service
public class LeaveService {

    private final LvTypeMapper typeMapper;
    private final LvBalanceMapper balanceMapper;
    private final LvRequestMapper requestMapper;
    private final EmployeeMapper employeeMapper;
    private final WorkflowService workflowService;
    private final OrgLookup orgLookup;
    private final JdbcTemplate jdbc;
    private final Clock clock;

    public LeaveService(LvTypeMapper typeMapper, LvBalanceMapper balanceMapper,
                        LvRequestMapper requestMapper, EmployeeMapper employeeMapper,
                        WorkflowService workflowService, OrgLookup orgLookup,
                        JdbcTemplate jdbc, Clock clock) {
        this.typeMapper = typeMapper;
        this.balanceMapper = balanceMapper;
        this.requestMapper = requestMapper;
        this.employeeMapper = employeeMapper;
        this.workflowService = workflowService;
        this.orgLookup = orgLookup;
        this.jdbc = jdbc;
        this.clock = clock;
    }

    public record BalanceVO(Long id, Long employeeId, String empNo, String employeeName, String deptName,
                            String leaveTypeCode, String leaveTypeName, Integer year,
                            BigDecimal totalDays, BigDecimal usedDays, BigDecimal frozenDays, BigDecimal availableDays) {}
    public record RequestVO(Long id, Long employeeId, String empNo, String employeeName, String deptName,
                            String leaveTypeCode, String leaveTypeName, LocalDate startDate, LocalDate endDate,
                            String startHalf, String endHalf, BigDecimal days, String reason,
                            String status, Long workflowInstanceId, LocalDateTime createdAt) {}
    public record ApplyReq(Long employeeId, String leaveTypeCode, LocalDate startDate, LocalDate endDate,
                           String startHalf, String endHalf, String reason) {}

    /** 按《职工带薪年休假条例》计算法定年假天数。 */
    public static int legalAnnualDays(LocalDate workStart, LocalDate asOf) {
        if (workStart == null || workStart.isAfter(asOf)) return 0;
        int years = Period.between(workStart, asOf).getYears();
        if (years >= 20) return 15;
        if (years >= 10) return 10;
        if (years >= 1) return 5;
        return 0;
    }

    public BigDecimal calculateWorkingDays(LocalDate start, LocalDate end, String startHalf, String endHalf) {
        if (end.isBefore(start)) throw BizException.badRequest("结束日期不能早于开始日期");
        Map<LocalDate, String> holidays = new HashMap<>();
        jdbc.query("SELECT holiday_date, type FROM att_holiday WHERE holiday_date >= ? AND holiday_date <= ?",
                rs -> { holidays.put(rs.getDate("holiday_date").toLocalDate(), rs.getString("type")); },
                start, end);
        BigDecimal total = BigDecimal.ZERO;
        for (LocalDate d = start; !d.isAfter(end); d = d.plusDays(1)) {
            if (!isWorkday(d, holidays)) continue;
            BigDecimal day = BigDecimal.ONE;
            if (d.equals(start) && "PM".equalsIgnoreCase(startHalf)) day = day.subtract(new BigDecimal("0.5"));
            if (d.equals(end) && "AM".equalsIgnoreCase(endHalf)) day = day.subtract(new BigDecimal("0.5"));
            if (day.compareTo(BigDecimal.ZERO) > 0) total = total.add(day);
        }
        return total;
    }

    private boolean isWorkday(LocalDate d, Map<LocalDate, String> holidays) {
        String h = holidays.get(d);
        if ("HOLIDAY".equals(h)) return false;
        if ("WORKDAY".equals(h)) return true;
        DayOfWeek dow = d.getDayOfWeek();
        return dow != DayOfWeek.SATURDAY && dow != DayOfWeek.SUNDAY;
    }

    public List<LvType> listTypes() {
        return typeMapper.selectList(new LambdaQueryWrapper<LvType>().orderByAsc(LvType::getSort, LvType::getId));
    }

    public List<BalanceVO> listBalances(int year, Long employeeId, String leaveTypeCode) {
        QueryWrapper<LvBalance> qw = new QueryWrapper<>();
        DataScopeSql.applyToEmployeeIdWrapper(qw);
        qw.eq("leave_year", year);
        if (employeeId != null) qw.eq("employee_id", employeeId);
        if (leaveTypeCode != null && !leaveTypeCode.isBlank()) qw.eq("leave_type_code", leaveTypeCode);
        qw.orderByAsc("employee_id", "leave_type_code");
        OrgLookup.Snapshot snap = orgLookup.load();
        Map<String, String> typeNames = new HashMap<>();
        for (LvType t : typeMapper.selectList(null)) typeNames.put(t.getCode(), t.getName());
        Map<Long, Employee> emps = new HashMap<>();
        for (Employee e : employeeMapper.selectList(null)) emps.put(e.getId(), e);
        return balanceMapper.selectList(qw).stream().map(b -> {
            Employee e = emps.get(b.getEmployeeId());
            BigDecimal avail = b.getTotalDays().subtract(b.getUsedDays()).subtract(b.getFrozenDays());
            return new BalanceVO(b.getId(), b.getEmployeeId(),
                    e == null ? null : e.getEmpNo(), e == null ? null : e.getName(),
                    e == null ? null : snap.dept(e.getDeptId()),
                    b.getLeaveTypeCode(), typeNames.getOrDefault(b.getLeaveTypeCode(), b.getLeaveTypeCode()),
                    b.getLeaveYear(), b.getTotalDays(), b.getUsedDays(), b.getFrozenDays(), avail);
        }).toList();
    }

    @Transactional
    public int grantAnnualLeave(int year) {
        List<Employee> active = employeeMapper.selectList(new LambdaQueryWrapper<Employee>()
                .in(Employee::getStatus, List.of("PROBATION", "REGULAR")));
        LocalDate asOf = LocalDate.of(year, 1, 1);
        int granted = 0;
        for (Employee e : active) {
            LocalDate start = e.getFirstWorkDate() != null ? e.getFirstWorkDate() : e.getHireDate();
            int days = legalAnnualDays(start, asOf);
            if (days <= 0) continue;
            LvBalance existing = balanceMapper.selectOne(new LambdaQueryWrapper<LvBalance>()
                    .eq(LvBalance::getEmployeeId, e.getId())
                    .eq(LvBalance::getLeaveTypeCode, "ANNUAL")
                    .eq(LvBalance::getLeaveYear, year));
            if (existing == null) {
                LvBalance b = new LvBalance();
                b.setEmployeeId(e.getId());
                b.setLeaveTypeCode("ANNUAL");
                b.setLeaveYear(year);
                b.setTotalDays(BigDecimal.valueOf(days));
                b.setUsedDays(BigDecimal.ZERO);
                b.setFrozenDays(BigDecimal.ZERO);
                b.setUpdatedAt(LocalDateTime.now(clock));
                balanceMapper.insert(b);
                writeLog(e.getId(), "ANNUAL", year, BigDecimal.valueOf(days), "GRANT", null, year + "年法定年假自动发放");
                granted++;
            }
        }
        return granted;
    }

    @Transactional
    public void adjustBalance(Long employeeId, String leaveTypeCode, int year, BigDecimal delta, String reason) {
        LvBalance b = getOrCreateBalance(employeeId, leaveTypeCode, year);
        BigDecimal next = b.getTotalDays().add(delta);
        if (next.compareTo(BigDecimal.ZERO) < 0) throw BizException.badRequest("调整后总额度不能小于 0");
        b.setTotalDays(next);
        b.setUpdatedAt(LocalDateTime.now(clock));
        balanceMapper.updateById(b);
        writeLog(employeeId, leaveTypeCode, year, delta, "ADJUST", null, reason);
    }

    @Transactional
    public RequestVO apply(ApplyReq req) {
        Long empId = req.employeeId() != null ? req.employeeId() : SecurityUtils.currentUser().employeeId();
        if (empId == null) throw BizException.badRequest("请先选择请假员工（或为当前账号绑定员工）");
        Employee e = employeeMapper.selectById(empId);
        if (e == null) throw BizException.notFound("员工");
        LvType type = typeMapper.selectOne(new LambdaQueryWrapper<LvType>()
                .eq(LvType::getCode, req.leaveTypeCode()).eq(LvType::getStatus, 1));
        if (type == null) throw BizException.badRequest("假期类型不存在或已停用");

        String sh = req.startHalf() == null ? "AM" : req.startHalf().toUpperCase();
        String eh = req.endHalf() == null ? "PM" : req.endHalf().toUpperCase();
        BigDecimal days = calculateWorkingDays(req.startDate(), req.endDate(), sh, eh);
        if (days.compareTo(BigDecimal.ZERO) <= 0) {
            throw BizException.badRequest("所选日期范围不含工作日");
        }

        int year = req.startDate().getYear();
        if (Integer.valueOf(1).equals(type.getDeductBalance())) {
            LvBalance b = getOrCreateBalance(empId, type.getCode(), year);
            BigDecimal avail = b.getTotalDays().subtract(b.getUsedDays()).subtract(b.getFrozenDays());
            if (avail.compareTo(days) < 0) {
                throw BizException.badRequest(type.getName() + "余额不足（可用 " + avail + " 天，申请 " + days + " 天）");
            }
            b.setFrozenDays(b.getFrozenDays().add(days));
            b.setUpdatedAt(LocalDateTime.now(clock));
            balanceMapper.updateById(b);
            writeLog(empId, type.getCode(), year, days.negate(), "FREEZE", null, "请假申请冻结");
        }

        LvRequest r = new LvRequest();
        r.setEmployeeId(empId);
        r.setLeaveTypeCode(type.getCode());
        r.setStartDate(req.startDate());
        r.setEndDate(req.endDate());
        r.setStartHalf(sh);
        r.setEndHalf(eh);
        r.setDays(days);
        r.setReason(req.reason());
        r.setStatus("PENDING");
        requestMapper.insert(r);

        String title = e.getName() + " 申请" + type.getName() + " " + days + "天（" + req.startDate() + "）";
        Map<String, Object> payload = Map.of(
                "employeeName", e.getName(),
                "leaveType", type.getName(),
                "startDate", req.startDate().toString(),
                "endDate", req.endDate().toString(),
                "days", days
        );
        WfInstance inst = workflowService.startProcess("LEAVE", "LEAVE", r.getId(), title, empId, payload, days.doubleValue());
        r.setWorkflowInstanceId(inst.getId());
        requestMapper.updateById(r);
        return toRequestVO(r, orgLookup.load(), Map.of(type.getCode(), type.getName()), Map.of(e.getId(), e));
    }

    @EventListener
    @Transactional
    public void onWorkflowCompleted(WorkflowCompletedEvent ev) {
        if (!"LEAVE".equals(ev.bizType()) || ev.bizId() == null) return;
        LvRequest r = requestMapper.selectById(ev.bizId());
        if (r == null || !"PENDING".equals(r.getStatus())) return;
        r.setStatus(ev.status());
        requestMapper.updateById(r);

        LvType type = typeMapper.selectOne(new LambdaQueryWrapper<LvType>().eq(LvType::getCode, r.getLeaveTypeCode()));
        if (type != null && Integer.valueOf(1).equals(type.getDeductBalance())) {
            int year = r.getStartDate().getYear();
            LvBalance b = getOrCreateBalance(r.getEmployeeId(), r.getLeaveTypeCode(), year);
            b.setFrozenDays(b.getFrozenDays().subtract(r.getDays()).max(BigDecimal.ZERO));
            if ("APPROVED".equals(ev.status())) {
                b.setUsedDays(b.getUsedDays().add(r.getDays()));
                writeLog(r.getEmployeeId(), r.getLeaveTypeCode(), year, BigDecimal.ZERO, "CONSUME", r.getId(), "审批通过扣减");
            } else {
                writeLog(r.getEmployeeId(), r.getLeaveTypeCode(), year, r.getDays(), "UNFREEZE", r.getId(), "审批未通过解冻");
            }
            b.setUpdatedAt(LocalDateTime.now(clock));
            balanceMapper.updateById(b);
        }
    }

    public List<RequestVO> listRequests(String status, Long employeeId) {
        QueryWrapper<LvRequest> qw = new QueryWrapper<>();
        DataScopeSql.applyToEmployeeIdWrapper(qw);
        if (status != null && !status.isBlank()) qw.eq("status", status);
        if (employeeId != null) qw.eq("employee_id", employeeId);
        qw.orderByDesc("id");
        OrgLookup.Snapshot snap = orgLookup.load();
        Map<String, String> typeNames = new HashMap<>();
        for (LvType t : typeMapper.selectList(null)) typeNames.put(t.getCode(), t.getName());
        Map<Long, Employee> emps = new HashMap<>();
        for (Employee e : employeeMapper.selectList(null)) emps.put(e.getId(), e);
        return requestMapper.selectList(qw).stream().map(r -> toRequestVO(r, snap, typeNames, emps)).toList();
    }

    private LvBalance getOrCreateBalance(Long empId, String code, int year) {
        LvBalance b = balanceMapper.selectOne(new LambdaQueryWrapper<LvBalance>()
                .eq(LvBalance::getEmployeeId, empId)
                .eq(LvBalance::getLeaveTypeCode, code)
                .eq(LvBalance::getLeaveYear, year));
        if (b == null) {
            b = new LvBalance();
            b.setEmployeeId(empId);
            b.setLeaveTypeCode(code);
            b.setLeaveYear(year);
            b.setTotalDays(BigDecimal.ZERO);
            b.setUsedDays(BigDecimal.ZERO);
            b.setFrozenDays(BigDecimal.ZERO);
            b.setUpdatedAt(LocalDateTime.now(clock));
            balanceMapper.insert(b);
        }
        return b;
    }

    private void writeLog(Long empId, String code, int year, BigDecimal delta, String bizType, Long bizId, String reason) {
        jdbc.update("INSERT INTO lv_balance_log (employee_id, leave_type_code, leave_year, delta_days, biz_type, biz_id, reason, created_by, created_at) VALUES (?,?,?,?,?,?,?,?,?)",
                empId, code, year, delta, bizType, bizId, reason, SecurityUtils.currentUserIdOrNull(), LocalDateTime.now(clock));
    }

    private RequestVO toRequestVO(LvRequest r, OrgLookup.Snapshot snap, Map<String, String> typeNames, Map<Long, Employee> emps) {
        Employee e = emps.get(r.getEmployeeId());
        return new RequestVO(r.getId(), r.getEmployeeId(),
                e == null ? null : e.getEmpNo(), e == null ? null : e.getName(),
                e == null ? null : snap.dept(e.getDeptId()),
                r.getLeaveTypeCode(), typeNames.getOrDefault(r.getLeaveTypeCode(), r.getLeaveTypeCode()),
                r.getStartDate(), r.getEndDate(), r.getStartHalf(), r.getEndHalf(),
                r.getDays(), r.getReason(), r.getStatus(), r.getWorkflowInstanceId(), r.getCreatedAt());
    }
}
