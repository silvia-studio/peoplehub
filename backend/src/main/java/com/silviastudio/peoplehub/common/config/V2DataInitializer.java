package com.silviastudio.peoplehub.common.config;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.silviastudio.peoplehub.attendance.entity.AttShift;
import com.silviastudio.peoplehub.attendance.mapper.AttShiftMapper;
import com.silviastudio.peoplehub.common.util.JsonUtil;
import com.silviastudio.peoplehub.leave.entity.LvType;
import com.silviastudio.peoplehub.leave.mapper.LvTypeMapper;
import com.silviastudio.peoplehub.leave.service.LeaveService;
import com.silviastudio.peoplehub.system.entity.SysRole;
import com.silviastudio.peoplehub.system.mapper.SysRoleMapper;
import com.silviastudio.peoplehub.workflow.entity.WfTemplate;
import com.silviastudio.peoplehub.workflow.mapper.WfTemplateMapper;
import com.silviastudio.peoplehub.workflow.service.WorkflowService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.CommandLineRunner;
import org.springframework.core.annotation.Order;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.util.List;

/** V2 初始数据：审批流程模板、假期类型、默认班次、年度节假日、年假额度与角色权限增量授权。 */
@Component
@Order(20)
public class V2DataInitializer implements CommandLineRunner {

    private static final Logger log = LoggerFactory.getLogger(V2DataInitializer.class);

    private final WfTemplateMapper tplMapper;
    private final LvTypeMapper lvTypeMapper;
    private final AttShiftMapper shiftMapper;
    private final SysRoleMapper roleMapper;
    private final LeaveService leaveService;
    private final JdbcTemplate jdbc;
    private final Clock clock;

    public V2DataInitializer(WfTemplateMapper tplMapper, LvTypeMapper lvTypeMapper,
                             AttShiftMapper shiftMapper, SysRoleMapper roleMapper,
                             LeaveService leaveService, JdbcTemplate jdbc, Clock clock) {
        this.tplMapper = tplMapper;
        this.lvTypeMapper = lvTypeMapper;
        this.shiftMapper = shiftMapper;
        this.roleMapper = roleMapper;
        this.leaveService = leaveService;
        this.jdbc = jdbc;
        this.clock = clock;
    }

    @Override
    @Transactional
    public void run(String... args) {
        seedTemplates();
        seedLeaveTypes();
        seedShifts();
        seedHolidays();
        grantRolePermissions();

        int year = LocalDate.now(clock).getYear();
        Integer balCount = jdbc.queryForObject("SELECT COUNT(1) FROM lv_balance WHERE leave_year = ?", Integer.class, year);
        if (balCount == null || balCount == 0) {
            int g = leaveService.grantAnnualLeave(year);
            if (g > 0) log.info("Auto-granted {} annual leave balances for {}", g, year);
        }
    }

    private void seedTemplates() {
        if (tplMapper.selectCount(new LambdaQueryWrapper<WfTemplate>().eq(WfTemplate::getCode, "LEAVE")) == 0) {
            WfTemplate t = new WfTemplate();
            t.setCode("LEAVE");
            t.setName("请假审批流");
            t.setDescription("默认由直属上级审批；请假 ≥ 3 天自动加签人事经理审批");
            t.setStatus(1);
            t.setStepsJson(JsonUtil.toJson(List.of(
                    new WorkflowService.StepDef("直属上级审批", "DIRECT_MANAGER", null, null, null),
                    new WorkflowService.StepDef("人事经理复核", "ROLE", "HR_MANAGER", null, 3.0)
            )));
            tplMapper.insert(t);
        }
        if (tplMapper.selectCount(new LambdaQueryWrapper<WfTemplate>().eq(WfTemplate::getCode, "OVERTIME")) == 0) {
            WfTemplate t = new WfTemplate();
            t.setCode("OVERTIME");
            t.setName("加班审批流");
            t.setDescription("直属上级审批通过后，调休加班自动折算调休余额（8小时=1天）");
            t.setStatus(1);
            t.setStepsJson(JsonUtil.toJson(List.of(
                    new WorkflowService.StepDef("直属上级审批", "DIRECT_MANAGER", null, null, null)
            )));
            tplMapper.insert(t);
        }
    }

    private void seedLeaveTypes() {
        if (lvTypeMapper.selectCount(null) > 0) return;
        addLv("ANNUAL", "年假", 1, 1, "#0e7c86", 1);
        addLv("COMP_OFF", "调休", 1, 1, "#2f6fed", 2);
        addLv("SICK", "病假", 1, 0, "#e08a00", 3);
        addLv("PERSONAL", "事假", 0, 0, "#666666", 4);
        addLv("MARRIAGE", "婚假", 1, 0, "#d9363e", 5);
        addLv("MATERNITY", "产假", 1, 0, "#9c27b0", 6);
        addLv("PATERNITY", "陪产假", 1, 0, "#1f9d55", 7);
    }

    private void addLv(String code, String name, int paid, int deduct, String color, int sort) {
        LvType t = new LvType();
        t.setCode(code); t.setName(name); t.setPaid(paid); t.setDeductBalance(deduct);
        t.setColor(color); t.setStatus(1); t.setSort(sort);
        lvTypeMapper.insert(t);
    }

    private void seedShifts() {
        if (shiftMapper.selectCount(null) > 0) return;
        AttShift s = new AttShift();
        s.setCode("STD");
        s.setName("标准班（早9晚6）");
        s.setWorkStart("09:00");
        s.setWorkEnd("18:00");
        s.setBreakStart("12:00");
        s.setBreakEnd("13:00");
        s.setLateGraceMinutes(5);
        s.setEarlyGraceMinutes(0);
        s.setWorkHours(new BigDecimal("8.00"));
        s.setIsDefault(1);
        s.setStatus(1);
        shiftMapper.insert(s);
    }

    private void seedHolidays() {
        int year = LocalDate.now(clock).getYear();
        Integer cnt = jdbc.queryForObject("SELECT COUNT(1) FROM att_holiday WHERE cal_year = ?", Integer.class, year);
        if (cnt != null && cnt > 0) return;
        addHoliday(year, 1, 1, "元旦", "HOLIDAY");
        addHoliday(year, 5, 1, "劳动节", "HOLIDAY");
        addHoliday(year, 5, 2, "劳动节", "HOLIDAY");
        addHoliday(year, 10, 1, "国庆节", "HOLIDAY");
        addHoliday(year, 10, 2, "国庆节", "HOLIDAY");
        addHoliday(year, 10, 3, "国庆节", "HOLIDAY");
    }

    private void addHoliday(int year, int month, int day, String name, String type) {
        jdbc.update("INSERT INTO att_holiday (holiday_date, name, type, cal_year) VALUES (?,?,?,?)",
                LocalDate.of(year, month, day), name, type, year);
    }

    private void grantRolePermissions() {
        ensureRolePerms("HR_MANAGER", List.of(
                "workflow:view", "workflow:config", "leave:view", "leave:apply", "leave:manage",
                "attendance:view", "attendance:punch", "attendance:manage"));
        ensureRolePerms("DEPT_MANAGER", List.of(
                "workflow:view", "leave:view", "leave:apply", "attendance:view", "attendance:punch"));
        ensureRolePerms("EMPLOYEE", List.of(
                "workflow:view", "leave:view", "leave:apply", "attendance:view", "attendance:punch"));
    }

    private void ensureRolePerms(String roleCode, List<String> codes) {
        SysRole r = roleMapper.selectOne(new LambdaQueryWrapper<SysRole>().eq(SysRole::getCode, roleCode));
        if (r == null) return;
        List<String> existing = roleMapper.selectPermissionsByRoleId(r.getId());
        for (String c : codes) {
            if (!existing.contains(c)) roleMapper.insertRolePermission(r.getId(), c);
        }
    }
}

