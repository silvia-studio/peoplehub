package com.silviastudio.peoplehub.payroll.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.silviastudio.peoplehub.common.audit.AuditLogService;
import com.silviastudio.peoplehub.common.exception.BizException;
import com.silviastudio.peoplehub.common.security.DataScopeSql;
import com.silviastudio.peoplehub.common.security.LoginUser;
import com.silviastudio.peoplehub.common.security.SecurityUtils;
import com.silviastudio.peoplehub.common.util.OrgLookup;
import com.silviastudio.peoplehub.employee.entity.Employee;
import com.silviastudio.peoplehub.employee.mapper.EmployeeMapper;
import com.silviastudio.peoplehub.payroll.entity.PayBatch;
import com.silviastudio.peoplehub.payroll.entity.PaySalaryProfile;
import com.silviastudio.peoplehub.payroll.entity.PaySiScheme;
import com.silviastudio.peoplehub.payroll.entity.PaySlip;
import com.silviastudio.peoplehub.payroll.mapper.PayBatchMapper;
import com.silviastudio.peoplehub.payroll.mapper.PaySalaryProfileMapper;
import com.silviastudio.peoplehub.payroll.mapper.PaySiSchemeMapper;
import com.silviastudio.peoplehub.payroll.mapper.PaySlipMapper;
import com.silviastudio.peoplehub.system.entity.SysUser;
import com.silviastudio.peoplehub.system.mapper.SysUserMapper;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.util.*;

@Service
public class PayrollService {

    private final PaySiSchemeMapper schemeMapper;
    private final PaySalaryProfileMapper profileMapper;
    private final PayBatchMapper batchMapper;
    private final PaySlipMapper slipMapper;
    private final EmployeeMapper employeeMapper;
    private final SysUserMapper userMapper;
    private final PasswordEncoder passwordEncoder;
    private final AuditLogService auditLogService;
    private final OrgLookup orgLookup;
    private final JdbcTemplate jdbc;
    private final Clock clock;

    public PayrollService(PaySiSchemeMapper schemeMapper, PaySalaryProfileMapper profileMapper,
                          PayBatchMapper batchMapper, PaySlipMapper slipMapper,
                          EmployeeMapper employeeMapper, SysUserMapper userMapper,
                          PasswordEncoder passwordEncoder, AuditLogService auditLogService,
                          OrgLookup orgLookup, JdbcTemplate jdbc, Clock clock) {
        this.schemeMapper = schemeMapper;
        this.profileMapper = profileMapper;
        this.batchMapper = batchMapper;
        this.slipMapper = slipMapper;
        this.employeeMapper = employeeMapper;
        this.userMapper = userMapper;
        this.passwordEncoder = passwordEncoder;
        this.auditLogService = auditLogService;
        this.orgLookup = orgLookup;
        this.jdbc = jdbc;
        this.clock = clock;
    }

    public record ProfileVO(Long id, Long employeeId, String empNo, String employeeName, String deptName,
                            Long schemeId, String city, BigDecimal baseSalary, BigDecimal postAllowance,
                            BigDecimal mealAllowance, BigDecimal siBase, BigDecimal hfBase,
                            BigDecimal specialDeduction, LocalDate effectiveFrom, String remark) {}

    public record SlipVO(Long id, Long batchId, String monthKey, Long employeeId, String empNo,
                         String employeeName, String deptName,
                         BigDecimal baseSalary, BigDecimal postAllowance, BigDecimal mealAllowance,
                         BigDecimal overtimePay, BigDecimal attendanceDeduction, BigDecimal grossPay,
                         BigDecimal pensionEmp, BigDecimal medicalEmp, BigDecimal unempEmp,
                         BigDecimal siEmpTotal, BigDecimal hfEmp, BigDecimal siCorpTotal, BigDecimal hfCorp,
                         BigDecimal specialDeduction, BigDecimal cumIncome, BigDecimal cumStdDeduction,
                         BigDecimal cumSiHf, BigDecimal cumSpecialDeduction, BigDecimal cumTaxable,
                         BigDecimal cumTax, BigDecimal taxThisMonth, BigDecimal netPay) {}

    public List<PaySiScheme> listSchemes() {
        return schemeMapper.selectList(new LambdaQueryWrapper<PaySiScheme>().orderByAsc(PaySiScheme::getId));
    }

    public PaySiScheme saveScheme(PaySiScheme s) {
        if (s.getId() == null) {
            if (s.getStatus() == null) s.setStatus(1);
            schemeMapper.insert(s);
        } else {
            schemeMapper.updateById(s);
        }
        return s;
    }

    public List<ProfileVO> listProfiles() {
        String scope = DataScopeSql.employeePredicate(SecurityUtils.currentUser().dataScope(), "e", null);
        String sql = "SELECT p.*, e.emp_no, e.name AS emp_name, d.name AS dept_name, s.city " +
                "FROM pay_salary_profile p JOIN hr_employee e ON p.employee_id = e.id " +
                "LEFT JOIN org_department d ON e.dept_id = d.id " +
                "LEFT JOIN pay_si_scheme s ON p.scheme_id = s.id " +
                "WHERE " + scope + " ORDER BY e.emp_no ASC";
        return jdbc.query(sql, (rs, i) -> new ProfileVO(
                rs.getLong("id"), rs.getLong("employee_id"), rs.getString("emp_no"),
                rs.getString("emp_name"), rs.getString("dept_name"),
                rs.getLong("scheme_id"), rs.getString("city"),
                rs.getBigDecimal("base_salary"), rs.getBigDecimal("post_allowance"),
                rs.getBigDecimal("meal_allowance"), rs.getBigDecimal("si_base"),
                rs.getBigDecimal("hf_base"), rs.getBigDecimal("special_deduction"),
                rs.getDate("effective_from").toLocalDate(), rs.getString("remark")));
    }

    public PaySalaryProfile saveProfile(PaySalaryProfile req) {
        if (req.getEmployeeId() == null || req.getSchemeId() == null) {
            throw BizException.badRequest("员工和社保方案不能为空");
        }
        PaySalaryProfile existing = profileMapper.selectOne(new LambdaQueryWrapper<PaySalaryProfile>()
                .eq(PaySalaryProfile::getEmployeeId, req.getEmployeeId()));
        if (req.getEffectiveFrom() == null) req.setEffectiveFrom(LocalDate.now(clock));
        if (existing == null) {
            profileMapper.insert(req);
            return req;
        }
        existing.setSchemeId(req.getSchemeId());
        existing.setBaseSalary(req.getBaseSalary());
        existing.setPostAllowance(req.getPostAllowance());
        existing.setMealAllowance(req.getMealAllowance());
        existing.setSiBase(req.getSiBase());
        existing.setHfBase(req.getHfBase());
        existing.setSpecialDeduction(req.getSpecialDeduction());
        existing.setEffectiveFrom(req.getEffectiveFrom());
        existing.setRemark(req.getRemark());
        profileMapper.updateById(existing);
        return existing;
    }

    public List<PayBatch> listBatches() {
        return batchMapper.selectList(new LambdaQueryWrapper<PayBatch>().orderByDesc(PayBatch::getMonthKey));
    }

    /**
     * 按月执行算薪（试算）：
     * - 支持重复试算（仅 DRAFT 状态可重算；LOCKED / PAID 拒绝）
     * - 联动考勤月报缺勤扣款（若有）与已批准的计薪加班（PAY，按日薪/8 × 1.5 倍）
     * - 执行中国大陆个人所得税「年度累计预扣法」
     */
    @Transactional
    public PayBatch runBatch(String monthKey) {
        YearMonth ym = YearMonth.parse(monthKey);
        int year = ym.getYear();
        int month = ym.getMonthValue();

        PayBatch batch = batchMapper.selectOne(new LambdaQueryWrapper<PayBatch>().eq(PayBatch::getMonthKey, monthKey));
        if (batch != null && !"DRAFT".equals(batch.getStatus())) {
            throw BizException.badRequest(monthKey + " 薪资批次已" + ("PAID".equals(batch.getStatus()) ? "发放" : "锁定") + "，无法重算");
        }
        if (batch == null) {
            batch = new PayBatch();
            batch.setMonthKey(monthKey);
            batch.setTaxYear(year);
            batch.setTaxMonth(month);
            batch.setStatus("DRAFT");
            batchMapper.insert(batch);
        } else {
            jdbc.update("DELETE FROM pay_slip WHERE batch_id = ?", batch.getId());
        }

        Map<Long, PaySiScheme> schemes = new HashMap<>();
        for (PaySiScheme s : schemeMapper.selectList(null)) schemes.put(s.getId(), s);

        List<PaySalaryProfile> profiles = profileMapper.selectList(null);
        BigDecimal totalGross = BigDecimal.ZERO, totalTax = BigDecimal.ZERO,
                totalSi = BigDecimal.ZERO, totalHf = BigDecimal.ZERO, totalNet = BigDecimal.ZERO;
        int count = 0;

        String yearPrefix = String.format("%04d-", year);
        for (PaySalaryProfile p : profiles) {
            Employee e = employeeMapper.selectById(p.getEmployeeId());
            if (e == null || "RESIGNED".equals(e.getStatus()) || "PENDING".equals(e.getStatus())) continue;
            PaySiScheme s = schemes.get(p.getSchemeId());
            if (s == null) continue;

            BigDecimal base = PayrollCalculator.money(p.getBaseSalary());
            BigDecimal post = PayrollCalculator.money(p.getPostAllowance());
            BigDecimal meal = PayrollCalculator.money(p.getMealAllowance());
            BigDecimal special = PayrollCalculator.money(p.getSpecialDeduction());

            // 联动考勤：计薪加班（PAY）按 1.5 倍时薪；缺勤天数按日薪（月薪 / 21.75）扣减
            BigDecimal dailyWage = base.divide(new BigDecimal("21.75"), 4, RoundingMode.HALF_UP);
            BigDecimal hourlyWage = dailyWage.divide(BigDecimal.valueOf(8), 4, RoundingMode.HALF_UP);
            BigDecimal payOtHours = jdbc.queryForObject(
                    "SELECT COALESCE(SUM(hours), 0) FROM att_overtime WHERE employee_id = ? AND status = 'APPROVED' " +
                    "AND comp_type = 'PAY' AND work_date >= ? AND work_date <= ?",
                    BigDecimal.class, e.getId(), ym.atDay(1), ym.atEndOfMonth());
            BigDecimal overtimePay = PayrollCalculator.money(
                    (payOtHours == null ? BigDecimal.ZERO : payOtHours).multiply(hourlyWage).multiply(new BigDecimal("1.5")));

            List<BigDecimal> absentList = jdbc.queryForList(
                    "SELECT absent_days FROM att_monthly WHERE month_key = ? AND employee_id = ?",
                    BigDecimal.class, monthKey, e.getId());
            BigDecimal absentDays = absentList.isEmpty() ? BigDecimal.ZERO : absentList.get(0);
            BigDecimal attDeduct = PayrollCalculator.money(absentDays.multiply(dailyWage));

            BigDecimal gross = PayrollCalculator.money(base.add(post).add(meal).add(overtimePay).subtract(attDeduct)).max(BigDecimal.ZERO);

            // 五险一金基数上下限封顶保底
            BigDecimal siBase = PayrollCalculator.clamp(p.getSiBase(), s.getSiBaseMin(), s.getSiBaseMax());
            BigDecimal hfBase = PayrollCalculator.clamp(p.getHfBase(), s.getHfBaseMin(), s.getHfBaseMax());

            BigDecimal pensionEmp = PayrollCalculator.money(siBase.multiply(s.getPensionEmpRate()));
            BigDecimal medicalEmp = PayrollCalculator.money(siBase.multiply(s.getMedicalEmpRate()).add(s.getMedicalEmpFixed()));
            BigDecimal unempEmp = PayrollCalculator.money(siBase.multiply(s.getUnempEmpRate()));
            BigDecimal siEmp = pensionEmp.add(medicalEmp).add(unempEmp);
            BigDecimal hfEmp = PayrollCalculator.money(hfBase.multiply(s.getHfEmpRate()));

            BigDecimal siCorp = PayrollCalculator.money(siBase.multiply(
                    s.getPensionCorpRate().add(s.getMedicalCorpRate()).add(s.getUnempCorpRate()).add(s.getInjuryCorpRate())));
            BigDecimal hfCorp = PayrollCalculator.money(hfBase.multiply(s.getHfCorpRate()));

            // 读取本年度前序月份累计数据（累计预扣法核心）
            List<PaySlip> prevSlips = slipMapper.selectList(new LambdaQueryWrapper<PaySlip>()
                    .eq(PaySlip::getEmployeeId, e.getId())
                    .likeRight(PaySlip::getMonthKey, yearPrefix)
                    .lt(PaySlip::getMonthKey, monthKey)
                    .orderByDesc(PaySlip::getMonthKey)
                    .last("LIMIT 1"));
            BigDecimal prevIncome = BigDecimal.ZERO, prevStd = BigDecimal.ZERO,
                    prevSiHf = BigDecimal.ZERO, prevSpecial = BigDecimal.ZERO, prevTax = BigDecimal.ZERO;
            if (!prevSlips.isEmpty()) {
                PaySlip last = prevSlips.get(0);
                prevIncome = last.getCumIncome();
                prevStd = last.getCumStdDeduction();
                prevSiHf = last.getCumSiHf();
                prevSpecial = last.getCumSpecialDeduction();
                prevTax = last.getCumTax();
            }

            BigDecimal cumIncome = prevIncome.add(gross);
            BigDecimal cumStd = prevStd.add(PayrollCalculator.STD_DEDUCTION_PER_MONTH);
            BigDecimal cumSiHf = prevSiHf.add(siEmp).add(hfEmp);
            BigDecimal cumSpecial = prevSpecial.add(special);
            BigDecimal cumTaxable = cumIncome.subtract(cumStd).subtract(cumSiHf).subtract(cumSpecial).max(BigDecimal.ZERO);
            BigDecimal cumTax = PayrollCalculator.calcCumulativeTax(cumTaxable);
            BigDecimal taxThisMonth = PayrollCalculator.calcMonthWithholdingTax(cumTax, prevTax);

            BigDecimal net = PayrollCalculator.money(gross.subtract(siEmp).subtract(hfEmp).subtract(taxThisMonth)).max(BigDecimal.ZERO);

            PaySlip slip = new PaySlip();
            slip.setBatchId(batch.getId());
            slip.setMonthKey(monthKey);
            slip.setEmployeeId(e.getId());
            slip.setBaseSalary(base);
            slip.setPostAllowance(post);
            slip.setMealAllowance(meal);
            slip.setOvertimePay(overtimePay);
            slip.setAttendanceDeduction(attDeduct);
            slip.setGrossPay(gross);
            slip.setPensionEmp(pensionEmp);
            slip.setMedicalEmp(medicalEmp);
            slip.setUnempEmp(unempEmp);
            slip.setSiEmpTotal(siEmp);
            slip.setHfEmp(hfEmp);
            slip.setSiCorpTotal(siCorp);
            slip.setHfCorp(hfCorp);
            slip.setSpecialDeduction(special);
            slip.setCumIncome(cumIncome);
            slip.setCumStdDeduction(cumStd);
            slip.setCumSiHf(cumSiHf);
            slip.setCumSpecialDeduction(cumSpecial);
            slip.setCumTaxable(cumTaxable);
            slip.setCumTax(cumTax);
            slip.setTaxThisMonth(taxThisMonth);
            slip.setNetPay(net);
            slip.setCreatedAt(LocalDateTime.now(clock));
            slipMapper.insert(slip);

            totalGross = totalGross.add(gross);
            totalTax = totalTax.add(taxThisMonth);
            totalSi = totalSi.add(siEmp);
            totalHf = totalHf.add(hfEmp);
            totalNet = totalNet.add(net);
            count++;
        }

        batch.setEmpCount(count);
        batch.setTotalGross(totalGross);
        batch.setTotalTax(totalTax);
        batch.setTotalSiEmp(totalSi);
        batch.setTotalHfEmp(totalHf);
        batch.setTotalNet(totalNet);
        batchMapper.updateById(batch);
        return batch;
    }

    public PayBatch lockBatch(Long id) {
        PayBatch b = batchMapper.selectById(id);
        if (b == null) throw BizException.notFound("薪资批次");
        if (!"DRAFT".equals(b.getStatus())) throw BizException.badRequest("仅试算中的批次可锁定");
        b.setStatus("LOCKED");
        b.setLockedAt(LocalDateTime.now(clock));
        batchMapper.updateById(b);
        return b;
    }

    public PayBatch payBatch(Long id) {
        PayBatch b = batchMapper.selectById(id);
        if (b == null) throw BizException.notFound("薪资批次");
        if (!"LOCKED".equals(b.getStatus())) throw BizException.badRequest("请先锁定薪资批次再发放");
        b.setStatus("PAID");
        b.setPaidAt(LocalDateTime.now(clock));
        batchMapper.updateById(b);
        return b;
    }

    public List<SlipVO> listSlipsByBatch(Long batchId) {
        List<PaySlip> slips = slipMapper.selectList(new LambdaQueryWrapper<PaySlip>()
                .eq(PaySlip::getBatchId, batchId).orderByAsc(PaySlip::getEmployeeId));
        return toSlipVOs(slips);
    }

    /** 员工自助查看本人已发放工资条（强制二次密码校验 + 审计留痕）。 */
    public List<SlipVO> myPaidSlips(String password) {
        LoginUser me = SecurityUtils.currentUser();
        SysUser u = userMapper.selectById(me.userId());
        if (u == null || password == null || !passwordEncoder.matches(password, u.getPasswordHash())) {
            auditLogService.record("payroll", "viewMySlips", me.username(), false, "二次密码校验失败", 0);
            throw BizException.badRequest("登录密码校验失败");
        }
        if (me.employeeId() == null) {
            return List.of();
        }
        List<PaySlip> slips = slipMapper.selectList(new LambdaQueryWrapper<PaySlip>()
                .eq(PaySlip::getEmployeeId, me.employeeId())
                .apply("batch_id IN (SELECT id FROM pay_batch WHERE status = 'PAID')")
                .orderByDesc(PaySlip::getMonthKey));
        auditLogService.record("payroll", "viewMySlips", "empId=" + me.employeeId(), true, null, 0);
        return toSlipVOs(slips);
    }

    private List<SlipVO> toSlipVOs(List<PaySlip> slips) {
        OrgLookup.Snapshot snap = orgLookup.load();
        Map<Long, Employee> emps = new HashMap<>();
        for (Employee e : employeeMapper.selectList(null)) emps.put(e.getId(), e);
        return slips.stream().map(s -> {
            Employee e = emps.get(s.getEmployeeId());
            return new SlipVO(s.getId(), s.getBatchId(), s.getMonthKey(), s.getEmployeeId(),
                    e == null ? null : e.getEmpNo(), e == null ? null : e.getName(),
                    e == null ? null : snap.dept(e.getDeptId()),
                    s.getBaseSalary(), s.getPostAllowance(), s.getMealAllowance(),
                    s.getOvertimePay(), s.getAttendanceDeduction(), s.getGrossPay(),
                    s.getPensionEmp(), s.getMedicalEmp(), s.getUnempEmp(),
                    s.getSiEmpTotal(), s.getHfEmp(), s.getSiCorpTotal(), s.getHfCorp(),
                    s.getSpecialDeduction(), s.getCumIncome(), s.getCumStdDeduction(),
                    s.getCumSiHf(), s.getCumSpecialDeduction(), s.getCumTaxable(),
                    s.getCumTax(), s.getTaxThisMonth(), s.getNetPay());
        }).toList();
    }
}
