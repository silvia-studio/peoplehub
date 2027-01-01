package com.silviastudio.peoplehub.common.config;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.silviastudio.peoplehub.system.entity.SysRole;
import com.silviastudio.peoplehub.system.mapper.SysRoleMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.CommandLineRunner;
import org.springframework.core.annotation.Order;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/** V4 初始数据：默认租户、招聘职位/候选人、绩效周期与评审单、飞书/钉钉/企业微信演示 Webhook。 */
@Component
@Order(40)
public class V4DataInitializer implements CommandLineRunner {

    private static final Logger log = LoggerFactory.getLogger(V4DataInitializer.class);

    private final JdbcTemplate jdbc;
    private final SysRoleMapper roleMapper;

    public V4DataInitializer(JdbcTemplate jdbc, SysRoleMapper roleMapper) {
        this.jdbc = jdbc;
        this.roleMapper = roleMapper;
    }

    @Override
    @Transactional
    public void run(String... args) {
        Integer tCnt = jdbc.queryForObject("SELECT COUNT(1) FROM sys_tenant", Integer.class);
        if (tCnt == null || tCnt == 0) {
            jdbc.update("INSERT INTO sys_tenant (id, code, name, plan_code, max_employees, contact_name, contact_email, expire_date, status, created_at) VALUES (1, 'XINGHE', '星河科技集团', 'ENTERPRISE', 1000, '陈远舟', 'admin@xinghe.example', ?, 1, ?)",
                    LocalDate.now().plusYears(2), LocalDateTime.now());
            log.info("Initialized default SaaS tenant: XINGHE");
        }

        Integer jCnt = jdbc.queryForObject("SELECT COUNT(1) FROM rec_job", Integer.class);
        if (jCnt == null || jCnt == 0) {
            jdbc.update("INSERT INTO rec_job (title, dept_id, headcount, salary_range, city, status, created_at) VALUES ('高级 Java 工程师', 2, 2, '28K-42K·15薪', '上海', 'OPEN', ?)", LocalDateTime.now());
            jdbc.update("INSERT INTO rec_job (title, dept_id, headcount, salary_range, city, status, created_at) VALUES ('高级前端工程师（Vue3）', 3, 1, '24K-35K·14薪', '上海', 'OPEN', ?)", LocalDateTime.now());
            Long j1 = jdbc.queryForObject("SELECT MIN(id) FROM rec_job", Long.class);
            Long j2 = jdbc.queryForObject("SELECT MAX(id) FROM rec_job", Long.class);
            jdbc.update("INSERT INTO rec_candidate (job_id, name, mobile, email, source, stage, rating, interview_time, created_at) VALUES (?,?, '13920000001', 'zhaoming@example.com', 'BOSS', 'OFFER', 5, '2027-01-05 14:00', ?)", j1, "赵明远", LocalDateTime.now());
            jdbc.update("INSERT INTO rec_candidate (job_id, name, mobile, email, source, stage, rating, interview_time, created_at) VALUES (?,?, '13920000002', 'qianyu@example.com', '内推', 'INTERVIEW', 4, '2027-01-06 10:30', ?)", j1, "钱语嫣", LocalDateTime.now());
            jdbc.update("INSERT INTO rec_candidate (job_id, name, mobile, email, source, stage, rating, created_at) VALUES (?,?, '13920000003', 'sunhao@example.com', '猎聘', 'SCREENING', 4, ?)", j2, "孙浩然", LocalDateTime.now());
            jdbc.update("INSERT INTO rec_candidate (job_id, name, mobile, email, source, stage, created_at) VALUES (?,?, '13920000004', 'liuyi@example.com', 'BOSS', 'APPLIED', ?)", j2, "刘艺琳", LocalDateTime.now());
        }

        Integer pCnt = jdbc.queryForObject("SELECT COUNT(1) FROM perf_cycle", Integer.class);
        if (pCnt == null || pCnt == 0) {
            jdbc.update("INSERT INTO perf_cycle (name, period, start_date, end_date, status, created_at) VALUES ('2026 Q4 季度绩效', '季度', '2026-10-01', '2026-12-31', 'OPEN', ?)", LocalDateTime.now());
            Long cid = jdbc.queryForObject("SELECT MAX(id) FROM perf_cycle", Long.class);
            List<Long> empIds = jdbc.queryForList("SELECT id FROM hr_employee WHERE status IN ('PROBATION','REGULAR')", Long.class);
            for (Long eid : empIds) {
                jdbc.update("INSERT INTO perf_review (cycle_id, employee_id, status, created_at) VALUES (?, ?, 'SELF_EVAL', ?)", cid, eid, LocalDateTime.now());
            }
        }

        Integer iCnt = jdbc.queryForObject("SELECT COUNT(1) FROM int_webhook_config", Integer.class);
        if (iCnt == null || iCnt == 0) {
            jdbc.update("INSERT INTO int_webhook_config (provider, name, webhook_url, secret, events, enabled, created_at) VALUES ('FEISHU', '飞书 HR 通知群（演练）', 'mock://feishu/hr-bot', 'demo-secret-feishu', 'ONBOARD,LEAVE,PAYROLL,CONTRACT', 1, ?)", LocalDateTime.now());
            jdbc.update("INSERT INTO int_webhook_config (provider, name, webhook_url, secret, events, enabled, created_at) VALUES ('DINGTALK', '钉钉审批播报（演练）', 'mock://dingtalk/hr-bot', 'demo-secret-dt', 'LEAVE,CONTRACT', 1, ?)", LocalDateTime.now());
            jdbc.update("INSERT INTO int_webhook_config (provider, name, webhook_url, secret, events, enabled, created_at) VALUES ('WECOM', '企业微信人事群（演练）', 'mock://wecom/hr-bot', '', 'ONBOARD,PAYROLL', 1, ?)", LocalDateTime.now());
        }

        SysRole hr = roleMapper.selectOne(new LambdaQueryWrapper<SysRole>().eq(SysRole::getCode, "HR_MANAGER"));
        if (hr != null) {
            List<String> existing = roleMapper.selectPermissionsByRoleId(hr.getId());
            for (String c : List.of("recruit:view", "recruit:edit", "perf:view", "perf:manage", "integration:manage")) {
                if (!existing.contains(c)) roleMapper.insertRolePermission(hr.getId(), c);
            }
        }
    }
}
