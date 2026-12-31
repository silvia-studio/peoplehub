package com.silviastudio.peoplehub.contract.controller;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.silviastudio.peoplehub.common.api.ApiResponse;
import com.silviastudio.peoplehub.common.api.PageQuery;
import com.silviastudio.peoplehub.common.api.PageResult;
import com.silviastudio.peoplehub.common.audit.Audit;
import com.silviastudio.peoplehub.common.exception.BizException;
import com.silviastudio.peoplehub.common.security.DataScopeSql;
import com.silviastudio.peoplehub.common.util.OrgLookup;
import com.silviastudio.peoplehub.contract.entity.Contract;
import com.silviastudio.peoplehub.contract.mapper.ContractMapper;
import com.silviastudio.peoplehub.employee.entity.Employee;
import com.silviastudio.peoplehub.employee.mapper.EmployeeMapper;
import com.silviastudio.peoplehub.employee.service.EmployeeService;
import com.silviastudio.peoplehub.system.service.SequenceService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.time.Clock;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/contracts")
public class ContractController {

    private static final Logger log = LoggerFactory.getLogger(ContractController.class);

    private final ContractMapper contractMapper;
    private final EmployeeMapper employeeMapper;
    private final EmployeeService employeeService;
    private final SequenceService sequenceService;
    private final OrgLookup orgLookup;
    private final Clock clock;

    public ContractController(ContractMapper contractMapper, EmployeeMapper employeeMapper,
                              EmployeeService employeeService, SequenceService sequenceService,
                              OrgLookup orgLookup, Clock clock) {
        this.contractMapper = contractMapper;
        this.employeeMapper = employeeMapper;
        this.employeeService = employeeService;
        this.sequenceService = sequenceService;
        this.orgLookup = orgLookup;
        this.clock = clock;
    }

    public record ContractVO(Long id, Long employeeId, String empNo, String employeeName, String deptName,
                             Long companyId, String companyName, String contractNo, String type, String status,
                             LocalDate startDate, LocalDate endDate, LocalDate signDate, Integer signSeq,
                             Long daysToExpire, boolean suggestOpenEnded,
                             LocalDate terminateDate, String terminateReason, String remark, Long previousId) {}
    public record CreateReq(Long employeeId, Long companyId, String contractNo, String type,
                            LocalDate startDate, LocalDate endDate, LocalDate signDate, String remark) {}
    public record UpdateReq(Long companyId, String type, LocalDate startDate, LocalDate endDate,
                            LocalDate signDate, String remark) {}
    public record RenewReq(String type, LocalDate startDate, LocalDate endDate,
                           LocalDate signDate, String contractNo) {}
    public record TerminateReq(LocalDate terminateDate, String reason) {}

    @GetMapping
    @PreAuthorize("hasAuthority('contract:view')")
    public ApiResponse<PageResult<ContractVO>> list(
            PageQuery pq,
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) Long employeeId,
            @RequestParam(required = false) Long companyId,
            @RequestParam(required = false) String type,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) Integer expiringWithinDays) {
        QueryWrapper<Contract> qw = new QueryWrapper<>();
        DataScopeSql.applyToEmployeeIdWrapper(qw);
        if (employeeId != null) qw.eq("employee_id", employeeId);
        if (companyId != null) qw.eq("company_id", companyId);
        if (type != null && !type.isBlank()) qw.eq("type", type.trim());
        if (expiringWithinDays != null) {
            LocalDate today = LocalDate.now(clock);
            qw.eq("status", "ACTIVE")
              .isNotNull("end_date")
              .le("end_date", today.plusDays(expiringWithinDays));
        } else if (status != null && !status.isBlank()) {
            qw.eq("status", status.trim());
        }
        if (keyword != null && !keyword.isBlank()) {
            String k = keyword.trim().replace("'", "");
            qw.and(w -> w.like("contract_no", k)
                    .or().apply("employee_id IN (SELECT id FROM hr_employee WHERE name LIKE '%" + k + "%' OR emp_no LIKE '%" + k + "%')"));
        }
        qw.orderByDesc("id");
        Page<Contract> page = contractMapper.selectPage(pq.toPage(), qw);
        OrgLookup.Snapshot snap = orgLookup.load();
        Map<Long, Employee> empMap = new HashMap<>();
        List<Long> empIds = page.getRecords().stream().map(Contract::getEmployeeId).distinct().toList();
        if (!empIds.isEmpty()) {
            for (Employee e : employeeMapper.selectBatchIds(empIds)) empMap.put(e.getId(), e);
        }
        return ApiResponse.ok(PageResult.of(page, c -> toVO(c, empMap.get(c.getEmployeeId()), snap)));
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAuthority('contract:view')")
    public ApiResponse<ContractVO> get(@PathVariable Long id) {
        Contract c = contractMapper.selectById(id);
        if (c == null) throw BizException.notFound("劳动合同");
        Employee e = employeeService.getAndCheckAccess(c.getEmployeeId());
        return ApiResponse.ok(toVO(c, e, orgLookup.load()));
    }

    @PostMapping
    @Transactional
    @PreAuthorize("hasAuthority('contract:edit')")
    @Audit(module = "contract", action = "createContract")
    public ApiResponse<ContractVO> create(@RequestBody CreateReq req) {
        if (req.employeeId() == null || req.companyId() == null || req.type() == null
                || req.startDate() == null || req.signDate() == null) {
            throw BizException.badRequest("请完整填写合同必填项");
        }
        Employee e = employeeService.getAndCheckAccess(req.employeeId());
        if ("FIXED_TERM".equals(req.type()) && req.endDate() == null) {
            throw BizException.badRequest("固定期限合同必须填写到期日期");
        }
        long active = contractMapper.selectCount(new LambdaQueryWrapper<Contract>()
                .eq(Contract::getEmployeeId, e.getId()).eq(Contract::getStatus, "ACTIVE"));
        if (active > 0) {
            throw BizException.badRequest("该员工已有生效中的合同，请先续签或解除");
        }
        String no = (req.contractNo() == null || req.contractNo().isBlank())
                ? sequenceService.nextContractNo(req.startDate().getYear())
                : req.contractNo().trim();
        Contract c = new Contract();
        c.setEmployeeId(e.getId());
        c.setCompanyId(req.companyId());
        c.setContractNo(no);
        c.setType(req.type());
        c.setStatus("ACTIVE");
        c.setStartDate(req.startDate());
        c.setEndDate("OPEN_ENDED".equals(req.type()) ? null : req.endDate());
        c.setSignDate(req.signDate());
        c.setSignSeq(1);
        c.setRemark(req.remark());
        contractMapper.insert(c);
        return ApiResponse.ok(toVO(c, e, orgLookup.load()));
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasAuthority('contract:edit')")
    @Audit(module = "contract", action = "updateContract")
    public ApiResponse<ContractVO> update(@PathVariable Long id, @RequestBody UpdateReq req) {
        Contract c = contractMapper.selectById(id);
        if (c == null) throw BizException.notFound("劳动合同");
        Employee e = employeeService.getAndCheckAccess(c.getEmployeeId());
        if (!"ACTIVE".equals(c.getStatus())) {
            throw BizException.badRequest("仅生效中的合同可编辑");
        }
        if (req.companyId() != null) c.setCompanyId(req.companyId());
        if (req.type() != null) c.setType(req.type());
        if (req.startDate() != null) c.setStartDate(req.startDate());
        c.setEndDate("OPEN_ENDED".equals(c.getType()) ? null : req.endDate());
        if (req.signDate() != null) c.setSignDate(req.signDate());
        c.setRemark(req.remark());
        contractMapper.updateById(c);
        return ApiResponse.ok(toVO(c, e, orgLookup.load()));
    }

    @PostMapping("/{id}/renew")
    @Transactional
    @PreAuthorize("hasAuthority('contract:edit')")
    @Audit(module = "contract", action = "renewContract")
    public ApiResponse<ContractVO> renew(@PathVariable Long id, @RequestBody RenewReq req) {
        Contract old = contractMapper.selectById(id);
        if (old == null) throw BizException.notFound("劳动合同");
        Employee e = employeeService.getAndCheckAccess(old.getEmployeeId());
        if (!"ACTIVE".equals(old.getStatus()) && !"EXPIRED".equals(old.getStatus())) {
            throw BizException.badRequest("当前合同状态不支持续签");
        }
        if ("FIXED_TERM".equals(req.type()) && req.endDate() == null) {
            throw BizException.badRequest("固定期限合同必须填写到期日期");
        }
        old.setStatus("RENEWED");
        contractMapper.updateById(old);

        Contract nc = new Contract();
        nc.setEmployeeId(old.getEmployeeId());
        nc.setCompanyId(old.getCompanyId());
        nc.setContractNo((req.contractNo() == null || req.contractNo().isBlank())
                ? sequenceService.nextContractNo(req.startDate().getYear()) : req.contractNo().trim());
        nc.setType(req.type());
        nc.setStatus("ACTIVE");
        nc.setStartDate(req.startDate());
        nc.setEndDate("OPEN_ENDED".equals(req.type()) ? null : req.endDate());
        nc.setSignDate(req.signDate());
        nc.setSignSeq((old.getSignSeq() == null ? 1 : old.getSignSeq()) + 1);
        nc.setPreviousId(old.getId());
        contractMapper.insert(nc);
        return ApiResponse.ok(toVO(nc, e, orgLookup.load()));
    }

    @PostMapping("/{id}/terminate")
    @PreAuthorize("hasAuthority('contract:edit')")
    @Audit(module = "contract", action = "terminateContract")
    public ApiResponse<ContractVO> terminate(@PathVariable Long id, @RequestBody TerminateReq req) {
        Contract c = contractMapper.selectById(id);
        if (c == null) throw BizException.notFound("劳动合同");
        Employee e = employeeService.getAndCheckAccess(c.getEmployeeId());
        if (!"ACTIVE".equals(c.getStatus())) {
            throw BizException.badRequest("仅生效中的合同可解除");
        }
        c.setStatus("TERMINATED");
        c.setTerminateDate(req.terminateDate() == null ? LocalDate.now(clock) : req.terminateDate());
        c.setTerminateReason(req.reason());
        contractMapper.updateById(c);
        return ApiResponse.ok(toVO(c, e, orgLookup.load()));
    }

    /** 每天 00:10 将已过期的 ACTIVE 合同置为 EXPIRED。 */
    @Scheduled(cron = "0 10 0 * * ?")
    public int markExpiredContracts() {
        LocalDate today = LocalDate.now(clock);
        List<Contract> expired = contractMapper.selectList(new LambdaQueryWrapper<Contract>()
                .eq(Contract::getStatus, "ACTIVE")
                .isNotNull(Contract::getEndDate)
                .lt(Contract::getEndDate, today));
        for (Contract c : expired) {
            c.setStatus("EXPIRED");
            contractMapper.updateById(c);
        }
        if (!expired.isEmpty()) log.info("Marked {} contracts as EXPIRED", expired.size());
        return expired.size();
    }

    private ContractVO toVO(Contract c, Employee e, OrgLookup.Snapshot snap) {
        Long days = c.getEndDate() == null ? null : ChronoUnit.DAYS.between(LocalDate.now(clock), c.getEndDate());
        // 《劳动合同法》第十四条：已连续订立二次固定期限劳动合同，再次续签时建议订立无固定期限合同
        boolean suggestOpenEnded = false;
        if ("FIXED_TERM".equals(c.getType()) && c.getSignSeq() != null && c.getSignSeq() >= 2) {
            long fixedCount = contractMapper.selectCount(new LambdaQueryWrapper<Contract>()
                    .eq(Contract::getEmployeeId, c.getEmployeeId())
                    .eq(Contract::getType, "FIXED_TERM"));
            suggestOpenEnded = fixedCount >= 2;
        }
        return new ContractVO(
                c.getId(), c.getEmployeeId(),
                e == null ? null : e.getEmpNo(),
                e == null ? null : e.getName(),
                e == null ? null : snap.dept(e.getDeptId()),
                c.getCompanyId(), snap.company(c.getCompanyId()),
                c.getContractNo(), c.getType(), c.getStatus(),
                c.getStartDate(), c.getEndDate(), c.getSignDate(), c.getSignSeq(),
                days, suggestOpenEnded, c.getTerminateDate(), c.getTerminateReason(),
                c.getRemark(), c.getPreviousId());
    }
}
