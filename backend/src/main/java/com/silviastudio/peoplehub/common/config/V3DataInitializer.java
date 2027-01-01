package com.silviastudio.peoplehub.common.config;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.silviastudio.peoplehub.employee.entity.Employee;
import com.silviastudio.peoplehub.employee.mapper.EmployeeMapper;
import com.silviastudio.peoplehub.payroll.entity.PaySalaryProfile;
import com.silviastudio.peoplehub.payroll.entity.PaySiScheme;
import com.silviastudio.peoplehub.payroll.mapper.PaySalaryProfileMapper;
import com.silviastudio.peoplehub.payroll.mapper.PaySiSchemeMapper;
import com.silviastudio.peoplehub.system.entity.SysRole;
import com.silviastudio.peoplehub.system.mapper.SysRoleMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.CommandLineRunner;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/** V3 初始数据：上海/北京社保公积金方案、演示员工薪资档案与 HR_MANAGER 算薪权限。 */
@Component
@Order(30)
public class V3DataInitializer implements CommandLineRunner {

    private static final Logger log = LoggerFactory.getLogger(V3DataInitializer.class);

    private final PaySiSchemeMapper schemeMapper;
    private final PaySalaryProfileMapper profileMapper;
    private final EmployeeMapper employeeMapper;
    private final SysRoleMapper roleMapper;

    public V3DataInitializer(PaySiSchemeMapper schemeMapper, PaySalaryProfileMapper profileMapper,
                             EmployeeMapper employeeMapper, SysRoleMapper roleMapper) {
        this.schemeMapper = schemeMapper;
        this.profileMapper = profileMapper;
        this.employeeMapper = employeeMapper;
        this.roleMapper = roleMapper;
    }

    @Override
    @Transactional
    public void run(String... args) {
        PaySiScheme sh = ensureScheme("上海", "上海五险一金（2026 参考）", "7384", "36921", "2690", "36921", "0.0950", "0.0000", "0.0700");
        PaySiScheme bj = ensureScheme("北京", "北京五险一金（2026 参考）", "6821", "35283", "2420", "35283", "0.0980", "3.00", "0.1200");

        if (profileMapper.selectCount(null) == 0) {
            List<Employee> emps = employeeMapper.selectList(new LambdaQueryWrapper<Employee>()
                    .in(Employee::getStatus, List.of("PROBATION", "REGULAR")));
            for (Employee e : emps) {
                PaySiScheme s = "北京".equals(e.getWorkLocation()) ? bj : sh;
                BigDecimal base = switch (e.getName()) {
                    case "林致远" -> new BigDecimal("42000");
                    case "陆景行" -> new BigDecimal("30000");
                    case "周明轩", "沈星河" -> new BigDecimal("25000");
                    case "苏婉清" -> new BigDecimal("18000");
                    default -> new BigDecimal("14000");
                };
                BigDecimal special = switch (e.getName()) {
                    case "林致远" -> new BigDecimal("3000"); // 房贷+子女教育
                    case "周明轩" -> new BigDecimal("1500"); // 租房
                    default -> new BigDecimal("1000");
                };
                PaySalaryProfile p = new PaySalaryProfile();
                p.setEmployeeId(e.getId());
                p.setSchemeId(s.getId());
                p.setBaseSalary(base);
                p.setPostAllowance(new BigDecimal("1000"));
                p.setMealAllowance(new BigDecimal("500"));
                p.setSiBase(base);
                p.setHfBase(base);
                p.setSpecialDeduction(special);
                p.setEffectiveFrom(LocalDate.of(2026, 1, 1));
                p.setRemark("演示初始化");
                profileMapper.insert(p);
            }
            log.info("Initialized {} payroll salary profiles", emps.size());
        }

        SysRole hr = roleMapper.selectOne(new LambdaQueryWrapper<SysRole>().eq(SysRole::getCode, "HR_MANAGER"));
        if (hr != null) {
            List<String> existing = roleMapper.selectPermissionsByRoleId(hr.getId());
            for (String c : List.of("payroll:view", "payroll:config", "payroll:run", "payroll:lock")) {
                if (!existing.contains(c)) roleMapper.insertRolePermission(hr.getId(), c);
            }
        }
    }

    private PaySiScheme ensureScheme(String city, String name, String siMin, String siMax,
                                     String hfMin, String hfMax, String medCorp, String medFixed, String hfRate) {
        PaySiScheme s = schemeMapper.selectOne(new LambdaQueryWrapper<PaySiScheme>().eq(PaySiScheme::getCity, city));
        if (s != null) return s;
        s = new PaySiScheme();
        s.setCity(city);
        s.setName(name);
        s.setSiBaseMin(new BigDecimal(siMin));
        s.setSiBaseMax(new BigDecimal(siMax));
        s.setHfBaseMin(new BigDecimal(hfMin));
        s.setHfBaseMax(new BigDecimal(hfMax));
        s.setPensionEmpRate(new BigDecimal("0.0800"));
        s.setMedicalEmpRate(new BigDecimal("0.0200"));
        s.setMedicalEmpFixed(new BigDecimal(medFixed));
        s.setUnempEmpRate(new BigDecimal("0.0050"));
        s.setHfEmpRate(new BigDecimal(hfRate));
        s.setPensionCorpRate(new BigDecimal("0.1600"));
        s.setMedicalCorpRate(new BigDecimal(medCorp));
        s.setUnempCorpRate(new BigDecimal("0.0050"));
        s.setInjuryCorpRate(new BigDecimal("0.0020"));
        s.setHfCorpRate(new BigDecimal(hfRate));
        s.setStatus(1);
        schemeMapper.insert(s);
        return s;
    }
}
