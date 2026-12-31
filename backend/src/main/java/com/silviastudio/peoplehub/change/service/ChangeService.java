package com.silviastudio.peoplehub.change.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.silviastudio.peoplehub.change.entity.EmployeeChange;
import com.silviastudio.peoplehub.change.mapper.EmployeeChangeMapper;
import com.silviastudio.peoplehub.common.api.PageQuery;
import com.silviastudio.peoplehub.common.api.PageResult;
import com.silviastudio.peoplehub.common.exception.BizException;
import com.silviastudio.peoplehub.common.security.DataScopeSql;
import com.silviastudio.peoplehub.common.util.JsonUtil;
import com.silviastudio.peoplehub.common.util.OrgLookup;
import com.silviastudio.peoplehub.contract.entity.Contract;
import com.silviastudio.peoplehub.contract.mapper.ContractMapper;
import com.silviastudio.peoplehub.employee.entity.Employee;
import com.silviastudio.peoplehub.employee.entity.JobAssignment;
import com.silviastudio.peoplehub.employee.mapper.EmployeeMapper;
import com.silviastudio.peoplehub.employee.mapper.JobAssignmentMapper;
import com.silviastudio.peoplehub.employee.service.EmployeeService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;

@Service
public class ChangeService {

    private static final Logger log = LoggerFactory.getLogger(ChangeService.class);

    private final EmployeeChangeMapper changeMapper;
    private final EmployeeMapper employeeMapper;
    private final EmployeeService employeeService;
    private final JobAssignmentMapper assignmentMapper;
    private final ContractMapper contractMapper;
    private final OrgLookup orgLookup;
    private final Clock clock;

    public ChangeService(EmployeeChangeMapper changeMapper, EmployeeMapper employeeMapper,
                         EmployeeService employeeService, JobAssignmentMapper assignmentMapper,
                         ContractMapper contractMapper, OrgLookup orgLookup, Clock clock) {
        this.changeMapper = changeMapper;
        this.employeeMapper = employeeMapper;
        this.employeeService = employeeService;
        this.assignmentMapper = assignmentMapper;
        this.contractMapper = contractMapper;
        this.orgLookup = orgLookup;
        this.clock = clock;
    }

    public record ChangeVO(Long id, Long employeeId, String empNo, String employeeName, String deptName,
                           String type, String status, LocalDate effectiveDate, String reason,
                           String summary, Map<String, Object> before, Map<String, Object> after,
                           String createdByName, LocalDateTime createdAt, LocalDateTime effectiveAt,
                           LocalDateTime cancelledAt) {}
    public record CreateChangeReq(Long employeeId, String type, LocalDate effectiveDate,
                                  String reason, Map<String, Object> payload) {}
    public record CancelReq(String reason) {}

    public PageResult<ChangeVO> page(PageQuery pq, String keyword, Long employeeId,
                                     String type, String status,
                                     LocalDate effectiveFrom, LocalDate effectiveTo) {
        QueryWrapper<EmployeeChange> qw = new QueryWrapper<>();
        DataScopeSql.applyToEmployeeIdWrapper(qw);
        if (employeeId != null) qw.eq("employee_id", employeeId);
        if (type != null && !type.isBlank()) qw.eq("type", type.trim());
        if (status != null && !status.isBlank()) qw.eq("status", status.trim());
        if (effectiveFrom != null) qw.ge("effective_date", effectiveFrom);
        if (effectiveTo != null) qw.le("effective_date", effectiveTo);
        if (keyword != null && !keyword.isBlank()) {
            String k = keyword.trim().replace("'", "");
            qw.apply("employee_id IN (SELECT id FROM hr_employee WHERE name LIKE '%" + k + "%' OR emp_no LIKE '%" + k + "%')");
        }
        qw.orderByDesc("id");
        Page<EmployeeChange> page = changeMapper.selectPage(pq.toPage(), qw);
        OrgLookup.Snapshot snap = orgLookup.load();
        Map<Long, Employee> empMap = new HashMap<>();
        List<Long> empIds = page.getRecords().stream().map(EmployeeChange::getEmployeeId).distinct().toList();
        if (!empIds.isEmpty()) {
            for (Employee e : employeeMapper.selectBatchIds(empIds)) empMap.put(e.getId(), e);
        }
        return PageResult.of(page, c -> toVO(c, empMap.get(c.getEmployeeId()), snap));
    }

    public ChangeVO get(Long id) {
        EmployeeChange c = changeMapper.selectById(id);
        if (c == null) throw BizException.notFound("异动记录");
        Employee e = employeeService.getAndCheckAccess(c.getEmployeeId());
        return toVO(c, e, orgLookup.load());
    }

    @Transactional
    public ChangeVO create(CreateChangeReq req) {
        if (req.employeeId() == null || req.type() == null || req.effectiveDate() == null) {
            throw BizException.badRequest("员工、异动类型和生效日期不能为空");
        }
        Employee e = employeeService.getAndCheckAccess(req.employeeId());
        String type = req.type().trim().toUpperCase();
        Map<String, Object> payload = req.payload() == null ? new HashMap<>() : req.payload();

        // 同一员工同时只能有一条待生效异动
        long pending = changeMapper.selectCount(new LambdaQueryWrapper<EmployeeChange>()
                .eq(EmployeeChange::getEmployeeId, e.getId())
                .eq(EmployeeChange::getStatus, "PENDING"));
        if (pending > 0) {
            throw BizException.badRequest("该员工已有待生效的异动记录，请先撤销或等待生效");
        }

        validateStatusForType(type, e.getStatus());

        OrgLookup.Snapshot snap = orgLookup.load();
        Map<String, Object> before = snapshotEmployee(e, snap);
        Map<String, Object> after = buildAfterPreview(type, e, payload, snap);
        String summary = buildSummary(type, before, after);

        EmployeeChange ch = new EmployeeChange();
        ch.setEmployeeId(e.getId());
        ch.setType(type);
        ch.setStatus("PENDING");
        ch.setEffectiveDate(req.effectiveDate());
        ch.setReason(req.reason());
        ch.setPayload(JsonUtil.toJson(payload));
        ch.setBeforeJson(JsonUtil.toJson(before));
        ch.setAfterJson(JsonUtil.toJson(after));
        ch.setSummary(summary);
        changeMapper.insert(ch);

        if (!req.effectiveDate().isAfter(LocalDate.now(clock))) {
            applyChange(ch, e);
        }
        return toVO(changeMapper.selectById(ch.getId()), employeeMapper.selectById(e.getId()), orgLookup.load());
    }

    @Transactional
    public ChangeVO cancel(Long id, CancelReq req) {
        EmployeeChange ch = changeMapper.selectById(id);
        if (ch == null) throw BizException.notFound("异动记录");
        Employee e = employeeService.getAndCheckAccess(ch.getEmployeeId());
        if (!"PENDING".equals(ch.getStatus())) {
            throw BizException.badRequest("仅待生效的异动可以撤销");
        }
        ch.setStatus("CANCELLED");
        ch.setCancelledAt(LocalDateTime.now(clock));
        ch.setCancelReason(req == null ? null : req.reason());
        changeMapper.updateById(ch);
        return toVO(ch, e, orgLookup.load());
    }

    /** 每天 00:05 执行所有到期未生效的异动（幂等）。 */
    @Scheduled(cron = "0 5 0 * * ?")
    @Transactional
    public int executeDueChanges() {
        LocalDate today = LocalDate.now(clock);
        List<EmployeeChange> due = changeMapper.selectList(new LambdaQueryWrapper<EmployeeChange>()
                .eq(EmployeeChange::getStatus, "PENDING")
                .le(EmployeeChange::getEffectiveDate, today)
                .orderByAsc(EmployeeChange::getEffectiveDate, EmployeeChange::getId));
        int count = 0;
        for (EmployeeChange ch : due) {
            Employee e = employeeMapper.selectById(ch.getEmployeeId());
            if (e != null) {
                applyChange(ch, e);
                count++;
            }
        }
        if (count > 0) log.info("Executed {} due employee changes", count);
        return count;
    }

    private void applyChange(EmployeeChange ch, Employee e) {
        if (!"PENDING".equals(ch.getStatus())) return;
        Map<String, Object> payload = JsonUtil.toMap(ch.getPayload());
        if (payload == null) payload = Map.of();
        LocalDate eff = ch.getEffectiveDate();
        boolean createAssignment = false;

        switch (ch.getType()) {
            case "ONBOARD" -> {
                int prob = e.getProbationMonths() == null ? 0 : e.getProbationMonths();
                e.setStatus(prob > 0 ? "PROBATION" : "REGULAR");
                if (prob == 0) e.setRegularDate(eff);
            }
            case "REGULARIZE" -> {
                e.setStatus("REGULAR");
                e.setRegularDate(eff);
            }
            case "TRANSFER" -> {
                Long compId = toLong(payload.get("companyId"));
                Long deptId = toLong(payload.get("deptId"));
                Long posId = toLong(payload.get("positionId"));
                if (compId != null) e.setCompanyId(compId);
                if (deptId != null) e.setDeptId(deptId);
                if (posId != null) e.setPositionId(posId);
                if (payload.containsKey("gradeId") && payload.get("gradeId") != null) {
                    e.setGradeId(toLong(payload.get("gradeId")));
                }
                if (payload.containsKey("managerId")) {
                    e.setManagerId(toLong(payload.get("managerId")));
                }
                if (payload.get("workLocation") instanceof String wl) e.setWorkLocation(wl);
                createAssignment = true;
            }
            case "PROMOTE" -> {
                Long gradeId = toLong(payload.get("gradeId"));
                if (gradeId != null) e.setGradeId(gradeId);
                Long posId = toLong(payload.get("positionId"));
                if (posId != null) e.setPositionId(posId);
                createAssignment = true;
            }
            case "RESIGN" -> {
                e.setStatus("RESIGNED");
                e.setResignDate(eff);
                e.setResignType(str(payload.get("resignType")));
                e.setResignReason(str(payload.get("resignReason")));
                // 关闭当前任职记录
                closeActiveAssignment(e.getId(), eff);
                // 关闭生效中的合同
                List<Contract> actives = contractMapper.selectList(new LambdaQueryWrapper<Contract>()
                        .eq(Contract::getEmployeeId, e.getId())
                        .eq(Contract::getStatus, "ACTIVE"));
                for (Contract c : actives) {
                    c.setStatus("TERMINATED");
                    c.setTerminateDate(eff);
                    c.setTerminateReason("员工离职");
                    contractMapper.updateById(c);
                }
            }
            case "REHIRE" -> {
                Long compId = toLong(payload.get("companyId"));
                Long deptId = toLong(payload.get("deptId"));
                Long posId = toLong(payload.get("positionId"));
                if (compId != null) e.setCompanyId(compId);
                if (deptId != null) e.setDeptId(deptId);
                if (posId != null) e.setPositionId(posId);
                e.setGradeId(toLong(payload.get("gradeId")));
                e.setManagerId(toLong(payload.get("managerId")));
                String empType = str(payload.get("employmentType"));
                if (empType != null) e.setEmploymentType(empType);
                int prob = payload.get("probationMonths") instanceof Number n ? n.intValue() : 0;
                e.setHireDate(eff);
                e.setProbationMonths(prob);
                e.setProbationEndDate(prob > 0 ? eff.plusMonths(prob) : null);
                e.setRegularDate(prob > 0 ? null : eff);
                e.setResignDate(null);
                e.setResignType(null);
                e.setResignReason(null);
                e.setStatus(prob > 0 ? "PROBATION" : "REGULAR");
                createAssignment = true;
            }
        }
        employeeMapper.updateById(e);

        if (createAssignment) {
            closeActiveAssignment(e.getId(), eff.minusDays(1));
            JobAssignment ja = new JobAssignment();
            ja.setEmployeeId(e.getId());
            ja.setCompanyId(e.getCompanyId());
            ja.setDeptId(e.getDeptId());
            ja.setPositionId(e.getPositionId());
            ja.setGradeId(e.getGradeId());
            ja.setManagerId(e.getManagerId());
            ja.setEmploymentType(e.getEmploymentType());
            ja.setWorkLocation(e.getWorkLocation());
            ja.setEffectiveFrom(eff);
            ja.setChangeId(ch.getId());
            ja.setChangeType(ch.getType());
            ja.setCreatedAt(LocalDateTime.now(clock));
            assignmentMapper.insert(ja);
        }

        ch.setStatus("EFFECTIVE");
        ch.setEffectiveAt(LocalDateTime.now(clock));
        changeMapper.updateById(ch);
    }

    private void closeActiveAssignment(Long empId, LocalDate endDate) {
        List<JobAssignment> actives = assignmentMapper.selectList(new LambdaQueryWrapper<JobAssignment>()
                .eq(JobAssignment::getEmployeeId, empId)
                .isNull(JobAssignment::getEffectiveTo));
        for (JobAssignment ja : actives) {
            ja.setEffectiveTo(endDate.isBefore(ja.getEffectiveFrom()) ? ja.getEffectiveFrom() : endDate);
            assignmentMapper.updateById(ja);
        }
    }

    private void validateStatusForType(String type, String status) {
        switch (type) {
            case "REGULARIZE" -> {
                if (!"PROBATION".equals(status)) throw BizException.badRequest("仅试用期员工可办理转正");
            }
            case "TRANSFER", "PROMOTE" -> {
                if (!"PROBATION".equals(status) && !"REGULAR".equals(status))
                    throw BizException.badRequest("仅在职员工可办理调岗或晋升");
            }
            case "RESIGN" -> {
                if ("RESIGNED".equals(status)) throw BizException.badRequest("该员工已离职");
            }
            case "REHIRE" -> {
                if (!"RESIGNED".equals(status)) throw BizException.badRequest("仅已离职员工可办理再入职");
            }
            default -> throw BizException.badRequest("不支持的异动类型: " + type);
        }
    }

    private Map<String, Object> snapshotEmployee(Employee e, OrgLookup.Snapshot snap) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("companyName", snap.company(e.getCompanyId()));
        m.put("deptName", snap.dept(e.getDeptId()));
        m.put("positionName", snap.position(e.getPositionId()));
        m.put("gradeName", snap.grade(e.getGradeId()));
        m.put("managerName", snap.empName(e.getManagerId()));
        m.put("status", e.getStatus());
        m.put("workLocation", e.getWorkLocation());
        return m;
    }

    private Map<String, Object> buildAfterPreview(String type, Employee e, Map<String, Object> p, OrgLookup.Snapshot snap) {
        Map<String, Object> after = new LinkedHashMap<>(snapshotEmployee(e, snap));
        switch (type) {
            case "REGULARIZE" -> after.put("status", "REGULAR");
            case "TRANSFER", "REHIRE" -> {
                Long cid = toLong(p.get("companyId"));
                Long did = toLong(p.get("deptId"));
                Long pid = toLong(p.get("positionId"));
                Long gid = toLong(p.get("gradeId"));
                Long mid = toLong(p.get("managerId"));
                if (cid != null) after.put("companyName", snap.company(cid));
                if (did != null) after.put("deptName", snap.dept(did));
                if (pid != null) after.put("positionName", snap.position(pid));
                if (gid != null) after.put("gradeName", snap.grade(gid));
                if (mid != null) after.put("managerName", snap.empName(mid));
                if (p.get("workLocation") instanceof String wl) after.put("workLocation", wl);
                if ("REHIRE".equals(type)) after.put("status", "REGULAR");
            }
            case "PROMOTE" -> {
                Long gid = toLong(p.get("gradeId"));
                Long pid = toLong(p.get("positionId"));
                if (gid != null) after.put("gradeName", snap.grade(gid));
                if (pid != null) after.put("positionName", snap.position(pid));
            }
            case "RESIGN" -> after.put("status", "RESIGNED");
        }
        return after;
    }

    private String buildSummary(String type, Map<String, Object> before, Map<String, Object> after) {
        return switch (type) {
            case "REGULARIZE" -> "试用期 → 正式";
            case "RESIGN" -> str(before.get("deptName")) + " · 办理离职";
            case "PROMOTE" -> empty(before.get("gradeName")) + " → " + empty(after.get("gradeName"));
            case "TRANSFER" -> empty(before.get("deptName")) + "/" + empty(before.get("positionName"))
                    + " → " + empty(after.get("deptName")) + "/" + empty(after.get("positionName"));
            case "REHIRE" -> "再入职 → " + empty(after.get("deptName")) + "/" + empty(after.get("positionName"));
            default -> type;
        };
    }

    private ChangeVO toVO(EmployeeChange c, Employee e, OrgLookup.Snapshot snap) {
        return new ChangeVO(
                c.getId(), c.getEmployeeId(),
                e == null ? null : e.getEmpNo(),
                e == null ? null : e.getName(),
                e == null ? null : snap.dept(e.getDeptId()),
                c.getType(), c.getStatus(), c.getEffectiveDate(), c.getReason(), c.getSummary(),
                JsonUtil.toMap(c.getBeforeJson()), JsonUtil.toMap(c.getAfterJson()),
                snap.user(c.getCreatedBy()), c.getCreatedAt(), c.getEffectiveAt(), c.getCancelledAt());
    }

    private static Long toLong(Object o) {
        if (o == null) return null;
        if (o instanceof Number n) return n.longValue();
        try { return Long.parseLong(o.toString()); } catch (NumberFormatException e) { return null; }
    }

    private static String str(Object o) { return o == null ? null : o.toString(); }
    private static String empty(Object o) { return o == null ? "-" : o.toString(); }
}
