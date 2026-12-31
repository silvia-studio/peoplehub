package com.silviastudio.peoplehub.common.util;

import com.silviastudio.peoplehub.org.entity.Company;
import com.silviastudio.peoplehub.org.entity.Department;
import com.silviastudio.peoplehub.org.entity.Grade;
import com.silviastudio.peoplehub.org.entity.Position;
import com.silviastudio.peoplehub.org.mapper.CompanyMapper;
import com.silviastudio.peoplehub.org.mapper.DepartmentMapper;
import com.silviastudio.peoplehub.org.mapper.GradeMapper;
import com.silviastudio.peoplehub.org.mapper.PositionMapper;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import java.util.HashMap;
import java.util.Map;

/** 轻量名称字典查询，避免列表序列化时 N+1。 */
@Component
public class OrgLookup {

    private final CompanyMapper companyMapper;
    private final DepartmentMapper deptMapper;
    private final PositionMapper positionMapper;
    private final GradeMapper gradeMapper;
    private final JdbcTemplate jdbc;

    public OrgLookup(CompanyMapper companyMapper, DepartmentMapper deptMapper,
                     PositionMapper positionMapper, GradeMapper gradeMapper, JdbcTemplate jdbc) {
        this.companyMapper = companyMapper;
        this.deptMapper = deptMapper;
        this.positionMapper = positionMapper;
        this.gradeMapper = gradeMapper;
        this.jdbc = jdbc;
    }

    public record Snapshot(
            Map<Long, String> companies,
            Map<Long, String> depts,
            Map<Long, String> deptPaths,
            Map<Long, String> positions,
            Map<Long, String> grades,
            Map<Long, String> users,
            Map<Long, String> empNames,
            Map<Long, String> empNos
    ) {
        public String company(Long id) { return id == null ? null : companies.get(id); }
        public String dept(Long id) { return id == null ? null : depts.get(id); }
        public String deptPath(Long id) { return id == null ? null : deptPaths.get(id); }
        public String position(Long id) { return id == null ? null : positions.get(id); }
        public String grade(Long id) { return id == null ? null : grades.get(id); }
        public String user(Long id) { return id == null ? null : users.get(id); }
        public String empName(Long id) { return id == null ? null : empNames.get(id); }
        public String empNo(Long id) { return id == null ? null : empNos.get(id); }
    }

    public Snapshot load() {
        Map<Long, String> companies = new HashMap<>();
        for (Company c : companyMapper.selectList(null)) companies.put(c.getId(), c.getName());

        Map<Long, String> depts = new HashMap<>();
        Map<Long, String> deptPaths = new HashMap<>();
        for (Department d : deptMapper.selectList(null)) {
            depts.put(d.getId(), d.getName());
            deptPaths.put(d.getId(), d.getPath());
        }

        Map<Long, String> positions = new HashMap<>();
        for (Position p : positionMapper.selectList(null)) positions.put(p.getId(), p.getName());

        Map<Long, String> grades = new HashMap<>();
        for (Grade g : gradeMapper.selectList(null)) grades.put(g.getId(), g.getCode() + " " + g.getName());

        Map<Long, String> users = new HashMap<>();
        jdbc.query("SELECT id, display_name FROM sys_user", rs -> {
            users.put(rs.getLong("id"), rs.getString("display_name"));
        });

        Map<Long, String> empNames = new HashMap<>();
        Map<Long, String> empNos = new HashMap<>();
        jdbc.query("SELECT id, name, emp_no FROM hr_employee", rs -> {
            long id = rs.getLong("id");
            empNames.put(id, rs.getString("name"));
            empNos.put(id, rs.getString("emp_no"));
        });

        return new Snapshot(companies, depts, deptPaths, positions, grades, users, empNames, empNos);
    }
}
