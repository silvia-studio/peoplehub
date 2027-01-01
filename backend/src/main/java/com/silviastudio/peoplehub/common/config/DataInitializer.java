package com.silviastudio.peoplehub.common.config;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.silviastudio.peoplehub.change.entity.EmployeeChange;
import com.silviastudio.peoplehub.change.mapper.EmployeeChangeMapper;
import com.silviastudio.peoplehub.common.crypto.CryptoService;
import com.silviastudio.peoplehub.common.security.Permissions;
import com.silviastudio.peoplehub.common.security.UserContextLoader;
import com.silviastudio.peoplehub.common.util.IdCardUtil;
import com.silviastudio.peoplehub.common.util.JsonUtil;
import com.silviastudio.peoplehub.contract.entity.Contract;
import com.silviastudio.peoplehub.contract.mapper.ContractMapper;
import com.silviastudio.peoplehub.employee.entity.Employee;
import com.silviastudio.peoplehub.employee.entity.JobAssignment;
import com.silviastudio.peoplehub.employee.mapper.EmployeeMapper;
import com.silviastudio.peoplehub.employee.mapper.JobAssignmentMapper;
import com.silviastudio.peoplehub.org.entity.Company;
import com.silviastudio.peoplehub.org.entity.Department;
import com.silviastudio.peoplehub.org.entity.Grade;
import com.silviastudio.peoplehub.org.entity.Position;
import com.silviastudio.peoplehub.org.mapper.CompanyMapper;
import com.silviastudio.peoplehub.org.mapper.DepartmentMapper;
import com.silviastudio.peoplehub.org.mapper.GradeMapper;
import com.silviastudio.peoplehub.org.mapper.PositionMapper;
import com.silviastudio.peoplehub.system.entity.SysRole;
import com.silviastudio.peoplehub.system.entity.SysUser;
import com.silviastudio.peoplehub.system.mapper.SysRoleMapper;
import com.silviastudio.peoplehub.system.mapper.SysUserMapper;
import com.silviastudio.peoplehub.system.service.SequenceService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.CommandLineRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/**
 * 首次启动初始化：内置角色、默认管理员账号（admin / Admin1234）及可选演示数据。
 */
@Component
@org.springframework.core.annotation.Order(10)
public class DataInitializer implements CommandLineRunner {

    private static final Logger log = LoggerFactory.getLogger(DataInitializer.class);

    private final AppProperties props;
    private final SysUserMapper userMapper;
    private final SysRoleMapper roleMapper;
    private final PasswordEncoder passwordEncoder;
    private final CompanyMapper companyMapper;
    private final DepartmentMapper deptMapper;
    private final PositionMapper positionMapper;
    private final GradeMapper gradeMapper;
    private final EmployeeMapper employeeMapper;
    private final JobAssignmentMapper assignmentMapper;
    private final EmployeeChangeMapper changeMapper;
    private final ContractMapper contractMapper;
    private final SequenceService sequenceService;
    private final CryptoService crypto;
    private final Clock clock;

    public DataInitializer(AppProperties props, SysUserMapper userMapper, SysRoleMapper roleMapper,
                           PasswordEncoder passwordEncoder, CompanyMapper companyMapper,
                           DepartmentMapper deptMapper, PositionMapper positionMapper, GradeMapper gradeMapper,
                           EmployeeMapper employeeMapper, JobAssignmentMapper assignmentMapper,
                           EmployeeChangeMapper changeMapper, ContractMapper contractMapper,
                           SequenceService sequenceService, CryptoService crypto, Clock clock) {
        this.props = props;
        this.userMapper = userMapper;
        this.roleMapper = roleMapper;
        this.passwordEncoder = passwordEncoder;
        this.companyMapper = companyMapper;
        this.deptMapper = deptMapper;
        this.positionMapper = positionMapper;
        this.gradeMapper = gradeMapper;
        this.employeeMapper = employeeMapper;
        this.assignmentMapper = assignmentMapper;
        this.changeMapper = changeMapper;
        this.contractMapper = contractMapper;
        this.sequenceService = sequenceService;
        this.crypto = crypto;
        this.clock = clock;
    }

    @Override
    @Transactional
    public void run(String... args) {
        SysRole superAdmin = ensureRole(UserContextLoader.SUPER_ADMIN_ROLE, "超级管理员",
                "拥有全部功能与数据权限", true, "ALL", Permissions.ALL_CODES);
        SysRole hrBp = ensureRole("HR_MANAGER", "人事经理",
                "负责员工全生命周期、合同与组织架构维护", true, "ALL",
                List.of("dashboard:view", "org:view", "org:edit", "employee:view", "employee:create",
                        "employee:edit", "employee:export", "employee:import", "employee:sensitive",
                        "change:view", "change:create", "change:cancel", "contract:view", "contract:edit"));
        SysRole deptMgr = ensureRole("DEPT_MANAGER", "部门经理",
                "仅查看本部门及下级员工信息", true, "DEPT_AND_CHILDREN",
                List.of("dashboard:view", "org:view", "employee:view", "change:view", "contract:view"));
        ensureRole("EMPLOYEE", "普通员工", "仅查看本人档案", true, "SELF",
                List.of("employee:view"));

        SysUser admin = userMapper.selectOne(new LambdaQueryWrapper<SysUser>().eq(SysUser::getUsername, "admin"));
        if (admin == null) {
            admin = new SysUser();
            admin.setUsername("admin");
            admin.setPasswordHash(passwordEncoder.encode("Admin1234"));
            admin.setDisplayName("系统管理员");
            admin.setStatus(1);
            admin.setBuiltin(1);
            admin.setFailedCount(0);
            userMapper.insert(admin);
            roleMapper.insertUserRole(admin.getId(), superAdmin.getId());
            log.info("Initialized default admin account: admin / Admin1234");
        }

        if (props.demoData() && companyMapper.selectCount(null) == 0) {
            seedDemoData(hrBp, deptMgr);
            log.info("Initialized PeopleHub demo dataset");
        }
    }

    private SysRole ensureRole(String code, String name, String desc, boolean builtin,
                               String scope, List<String> perms) {
        SysRole r = roleMapper.selectOne(new LambdaQueryWrapper<SysRole>().eq(SysRole::getCode, code));
        if (r == null) {
            r = new SysRole();
            r.setCode(code);
            r.setName(name);
            r.setDescription(desc);
            r.setBuiltin(builtin ? 1 : 0);
            r.setDataScope(scope);
            roleMapper.insert(r);
            for (String p : perms) roleMapper.insertRolePermission(r.getId(), p);
        }
        return r;
    }

    private void seedDemoData(SysRole hrRole, SysRole mgrRole) {
        LocalDate today = LocalDate.now(clock);

        Company sh = company("XH-SH", "星河科技有限公司（上海）", "星河上海", "91310115MA1K4X2E8A", "陈远舟", "上海市浦东新区张江高科", 1);
        Company bj = company("XH-BJ", "星河科技有限公司（北京）", "星河北京", "91110108MA01B7C91K", "陈远舟", "北京市海淀区中关村", 2);

        Department rdCenter = dept(sh.getId(), 0L, "/", "RD", "研发中心", 20, 1);
        Department backend = dept(sh.getId(), rdCenter.getId(), rdCenter.getPath(), "RD-BE", "后端研发部", 10, 1);
        Department frontend = dept(sh.getId(), rdCenter.getId(), rdCenter.getPath(), "RD-FE", "前端研发部", 8, 2);
        Department product = dept(sh.getId(), 0L, "/", "PM", "产品中心", 8, 2);
        Department hrDept = dept(sh.getId(), 0L, "/", "HR", "人力资源部", 5, 3);
        Department bjSales = dept(bj.getId(), 0L, "/", "BJ-SA", "华北销售部", 12, 1);

        Position pBackend = pos("BE-ENG", "后端工程师", "T", backend.getId(), 1);
        Position pFrontend = pos("FE-ENG", "前端工程师", "T", frontend.getId(), 2);
        Position pRdDir = pos("RD-DIR", "研发总监", "M", rdCenter.getId(), 3);
        Position pPm = pos("PM-MGR", "产品经理", "P", product.getId(), 4);
        Position pHrbp = pos("HR-BP", "HRBP", "P", hrDept.getId(), 5);
        Position pSales = pos("SA-REP", "大客户经理", "S", bjSales.getId(), 6);

        Grade gP4 = grade("P4", "工程师", "P", 4, 1);
        Grade gP5 = grade("P5", "高级工程师", "P", 5, 2);
        Grade gP6 = grade("P6", "专家", "P", 6, 3);
        Grade gM2 = grade("M2", "总监", "M", 2, 4);

        Employee e1 = emp("林致远", "MALE", "13810000001", "31011519880512123", sh.getId(), rdCenter.getId(), pRdDir.getId(), gM2.getId(), null, "REGULAR", "FULL_TIME", today.minusYears(3), 0, "上海", "MASTER");
        Employee e2 = emp("苏婉清", "FEMALE", "13810000002", "31010419920318234", sh.getId(), hrDept.getId(), pHrbp.getId(), gP5.getId(), e1.getId(), "REGULAR", "FULL_TIME", today.minusYears(2), 0, "上海", "BACHELOR");
        Employee e3 = emp("周明轩", "MALE", "13810000003", "32010219940921345", sh.getId(), backend.getId(), pBackend.getId(), gP5.getId(), e1.getId(), "REGULAR", "FULL_TIME", today.minusMonths(18), 0, "上海", "BACHELOR");
        Employee e4 = emp("许知夏", "FEMALE", "13810000004", "33010619971105456", sh.getId(), frontend.getId(), pFrontend.getId(), gP4.getId(), e1.getId(), "PROBATION", "FULL_TIME", today.minusMonths(2).minusDays(15), 3, "上海", "BACHELOR");
        Employee e5 = emp("陆景行", "MALE", "13810000005", "11010819910715567", bj.getId(), bjSales.getId(), pSales.getId(), gP6.getId(), null, "REGULAR", "FULL_TIME", today.minusYears(4), 0, "北京", "BACHELOR");
        Employee e6 = emp("沈星河", "MALE", "13810000006", "31011019960122678", sh.getId(), product.getId(), pPm.getId(), gP5.getId(), e1.getId(), "REGULAR", "FULL_TIME", today.minusYears(1), 0, "上海", "MASTER");
        Employee e7 = emp("江念安", "FEMALE", "13810000007", "44030520020810789", sh.getId(), backend.getId(), pBackend.getId(), gP4.getId(), e3.getId(), "PENDING", "INTERN", today.plusDays(7), 0, "上海", "BACHELOR");
        Employee e8 = emp("顾清扬", "MALE", "13810000008", "31010519930414890", sh.getId(), backend.getId(), pBackend.getId(), gP4.getId(), e3.getId(), "RESIGNED", "FULL_TIME", today.minusYears(2), 0, "上海", "BACHELOR");
        e8.setResignDate(today.minusDays(12));
        e8.setResignType("VOLUNTARY");
        e8.setResignReason("个人职业规划");
        employeeMapper.updateById(e8);

        rdCenter.setManagerId(e1.getId());
        deptMapper.updateById(rdCenter);
        hrDept.setManagerId(e2.getId());
        deptMapper.updateById(hrDept);
        backend.setManagerId(e3.getId());
        deptMapper.updateById(backend);
        bjSales.setManagerId(e5.getId());
        deptMapper.updateById(bjSales);

        // 合同（包含即将到期 & 连续两次固定期限提示）
        contract(e1, sh.getId(), "OPEN_ENDED", today.minusYears(3), null, 2, "ACTIVE");
        contract(e2, sh.getId(), "FIXED_TERM", today.minusYears(2), today.plusDays(25), 1, "ACTIVE");
        Contract oldC5 = contract(e5, bj.getId(), "FIXED_TERM", today.minusYears(4), today.minusYears(1), 1, "RENEWED");
        Contract curC5 = contract(e5, bj.getId(), "FIXED_TERM", today.minusYears(1).plusDays(1), today.plusDays(40), 2, "ACTIVE");
        curC5.setPreviousId(oldC5.getId());
        contractMapper.updateById(curC5);
        contract(e3, sh.getId(), "FIXED_TERM", today.minusMonths(18), today.plusMonths(18), 1, "ACTIVE");
        contract(e6, sh.getId(), "FIXED_TERM", today.minusYears(1), today.plusYears(2), 1, "ACTIVE");

        // 一条待生效调岗异动
        EmployeeChange ch = new EmployeeChange();
        ch.setEmployeeId(e3.getId());
        ch.setType("PROMOTE");
        ch.setStatus("PENDING");
        ch.setEffectiveDate(today.plusDays(14));
        ch.setReason("年度晋升评审通过");
        ch.setPayload(JsonUtil.toJson(Map.of("gradeId", gP6.getId())));
        ch.setBeforeJson(JsonUtil.toJson(Map.of("gradeName", "P5 高级工程师")));
        ch.setAfterJson(JsonUtil.toJson(Map.of("gradeName", "P6 专家")));
        ch.setSummary("P5 高级工程师 → P6 专家");
        changeMapper.insert(ch);

        // 演示账号：HR 经理 & 部门经理（方便面试演示数据权限）
        createDemoUser("hr", "苏婉清 (HR)", "Hr123456", e2.getId(), hrRole.getId());
        createDemoUser("rd_mgr", "林致远 (研发总监)", "Mgr12345", e1.getId(), mgrRole.getId());
    }

    private void createDemoUser(String username, String displayName, String password, Long empId, Long roleId) {
        if (userMapper.selectCount(new LambdaQueryWrapper<SysUser>().eq(SysUser::getUsername, username)) == 0) {
            SysUser u = new SysUser();
            u.setUsername(username);
            u.setDisplayName(displayName);
            u.setPasswordHash(passwordEncoder.encode(password));
            u.setEmployeeId(empId);
            u.setStatus(1);
            u.setBuiltin(0);
            u.setFailedCount(0);
            userMapper.insert(u);
            roleMapper.insertUserRole(u.getId(), roleId);
        }
    }

    private Company company(String code, String name, String shortName, String credit, String lp, String addr, int sort) {
        Company c = new Company();
        c.setCode(code); c.setName(name); c.setShortName(shortName); c.setCreditCode(credit);
        c.setLegalPerson(lp); c.setAddress(addr); c.setStatus(1); c.setSort(sort);
        companyMapper.insert(c);
        return c;
    }

    private Department dept(Long compId, Long parentId, String parentPath, String code, String name, int budget, int sort) {
        Department d = new Department();
        d.setCompanyId(compId); d.setParentId(parentId); d.setPath("/");
        d.setCode(code); d.setName(name); d.setHeadcountBudget(budget); d.setStatus(1); d.setSort(sort);
        deptMapper.insert(d);
        d.setPath(parentPath + d.getId() + "/");
        deptMapper.updateById(d);
        return d;
    }

    private Position pos(String code, String name, String cat, Long deptId, int sort) {
        Position p = new Position();
        p.setCode(code); p.setName(name); p.setCategory(cat); p.setDeptId(deptId); p.setStatus(1); p.setSort(sort);
        positionMapper.insert(p);
        return p;
    }

    private Grade grade(String code, String name, String seq, int level, int sort) {
        Grade g = new Grade();
        g.setCode(code); g.setName(name); g.setSequence(seq); g.setLevel(level); g.setSort(sort);
        gradeMapper.insert(g);
        return g;
    }

    private Employee emp(String name, String gender, String mobile, String id17,
                         Long compId, Long deptId, Long posId, Long gradeId, Long mgrId,
                         String status, String empType, LocalDate hireDate, int probMonths,
                         String location, String edu) {
        String idNum = IdCardUtil.withCheckDigit(id17);
        Employee e = new Employee();
        e.setEmpNo(sequenceService.nextEmpNo());
        e.setName(name); e.setGender(gender);
        e.setMobile(mobile); e.setMobileHash(crypto.hash(mobile));
        e.setWorkEmail(e.getEmpNo().toLowerCase() + "@xinghe.example");
        e.setIdType("ID_CARD"); e.setIdNumber(idNum); e.setIdNumberHash(crypto.hash(idNum));
        e.setBirthDate(IdCardUtil.birthDate(idNum));
        e.setNationality("中国"); e.setHighestEducation(edu);
        e.setCompanyId(compId); e.setDeptId(deptId); e.setPositionId(posId); e.setGradeId(gradeId); e.setManagerId(mgrId);
        e.setStatus(status); e.setEmploymentType(empType); e.setWorkLocation(location);
        e.setHireDate(hireDate); e.setProbationMonths(probMonths);
        if (probMonths > 0) e.setProbationEndDate(hireDate.plusMonths(probMonths));
        if ("REGULAR".equals(status)) e.setRegularDate(hireDate.plusMonths(probMonths));
        employeeMapper.insert(e);

        JobAssignment ja = new JobAssignment();
        ja.setEmployeeId(e.getId()); ja.setCompanyId(compId); ja.setDeptId(deptId);
        ja.setPositionId(posId); ja.setGradeId(gradeId); ja.setManagerId(mgrId);
        ja.setEmploymentType(empType); ja.setWorkLocation(location);
        ja.setEffectiveFrom(hireDate); ja.setChangeType("ONBOARD");
        ja.setCreatedAt(LocalDateTime.now(clock));
        assignmentMapper.insert(ja);
        return e;
    }

    private Contract contract(Employee e, Long compId, String type, LocalDate start, LocalDate end, int seq, String status) {
        Contract c = new Contract();
        c.setEmployeeId(e.getId()); c.setCompanyId(compId);
        c.setContractNo(sequenceService.nextContractNo(start.getYear()));
        c.setType(type); c.setStatus(status);
        c.setStartDate(start); c.setEndDate(end); c.setSignDate(start);
        c.setSignSeq(seq);
        contractMapper.insert(c);
        return c;
    }
}
