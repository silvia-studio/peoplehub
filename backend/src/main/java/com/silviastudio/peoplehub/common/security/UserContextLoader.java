package com.silviastudio.peoplehub.common.security;

import com.silviastudio.peoplehub.system.entity.SysRole;
import com.silviastudio.peoplehub.system.entity.SysUser;
import com.silviastudio.peoplehub.system.mapper.SysRoleMapper;
import com.silviastudio.peoplehub.system.mapper.SysUserMapper;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import java.util.*;

@Service
public class UserContextLoader {

    public static final String SUPER_ADMIN_ROLE = "SUPER_ADMIN";

    private final SysUserMapper userMapper;
    private final SysRoleMapper roleMapper;
    private final JdbcTemplate jdbc;

    public UserContextLoader(SysUserMapper userMapper, SysRoleMapper roleMapper, JdbcTemplate jdbc) {
        this.userMapper = userMapper;
        this.roleMapper = roleMapper;
        this.jdbc = jdbc;
    }

    public LoginUser loadById(Long userId) {
        SysUser user = userMapper.selectById(userId);
        if (user == null || !Integer.valueOf(1).equals(user.getStatus())) {
            return null;
        }
        List<SysRole> roles = roleMapper.selectByUserId(userId);
        Set<String> roleCodes = new LinkedHashSet<>();
        Set<String> perms = new LinkedHashSet<>();
        boolean superAdmin = Integer.valueOf(1).equals(user.getBuiltin()) && "admin".equals(user.getUsername());

        boolean allowAll = superAdmin;
        Set<Long> companyIds = new HashSet<>();
        Set<Long> deptIds = new HashSet<>();
        Set<String> deptPathPrefixes = new HashSet<>();
        Long selfEmpId = null;

        Long empCompanyId = null;
        Long empDeptId = null;
        String empDeptPath = null;
        if (user.getEmployeeId() != null) {
            List<Map<String, Object>> rows = jdbc.queryForList(
                    "SELECT e.company_id, e.dept_id, d.path AS dept_path FROM hr_employee e " +
                    "LEFT JOIN org_department d ON e.dept_id = d.id WHERE e.id = ?",
                    user.getEmployeeId());
            if (!rows.isEmpty()) {
                Map<String, Object> r = rows.get(0);
                empCompanyId = r.get("company_id") == null ? null : ((Number) r.get("company_id")).longValue();
                empDeptId = r.get("dept_id") == null ? null : ((Number) r.get("dept_id")).longValue();
                empDeptPath = r.get("dept_path") == null ? null : String.valueOf(r.get("dept_path"));
            }
        }

        for (SysRole role : roles) {
            roleCodes.add(role.getCode());
            if (SUPER_ADMIN_ROLE.equals(role.getCode())) {
                superAdmin = true;
                allowAll = true;
            }
            perms.addAll(roleMapper.selectPermissionsByRoleId(role.getId()));
            DataScope scope = parseScope(role.getDataScope());
            switch (scope) {
                case ALL -> allowAll = true;
                case COMPANY -> {
                    if (empCompanyId != null) companyIds.add(empCompanyId);
                }
                case DEPT_AND_CHILDREN -> {
                    if (empDeptPath != null && !empDeptPath.isBlank()) deptPathPrefixes.add(empDeptPath);
                }
                case DEPT -> {
                    if (empDeptId != null) deptIds.add(empDeptId);
                }
                case SELF -> {
                    if (user.getEmployeeId() != null) selfEmpId = user.getEmployeeId();
                }
                case CUSTOM -> {
                    List<Long> customIds = roleMapper.selectDeptIdsByRoleId(role.getId());
                    for (Long did : customIds) {
                        List<String> paths = jdbc.queryForList(
                                "SELECT path FROM org_department WHERE id = ?", String.class, did);
                        if (!paths.isEmpty() && paths.get(0) != null) {
                            deptPathPrefixes.add(paths.get(0));
                        }
                    }
                }
            }
        }

        if (superAdmin) {
            perms.addAll(Permissions.ALL_CODES);
        }

        DataScopeFilter filter = allowAll
                ? DataScopeFilter.allowAll()
                : new DataScopeFilter(false, companyIds, deptIds, deptPathPrefixes, selfEmpId);

        return new LoginUser(user.getId(), user.getUsername(), user.getDisplayName(),
                user.getEmployeeId(), superAdmin, roleCodes, perms, filter);
    }

    private DataScope parseScope(String s) {
        if (s == null || s.isBlank()) return DataScope.SELF;
        try {
            return DataScope.valueOf(s);
        } catch (IllegalArgumentException e) {
            return DataScope.SELF;
        }
    }
}
