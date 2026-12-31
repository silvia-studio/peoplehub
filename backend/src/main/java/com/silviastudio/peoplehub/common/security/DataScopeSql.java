package com.silviastudio.peoplehub.common.security;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.silviastudio.peoplehub.common.exception.BizException;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

/**
 * 将当前用户的 DataScopeFilter 拼接为 SQL 条件，用于员工/异动/合同/首页查询。
 */
public final class DataScopeSql {

    private DataScopeSql() {}

    /**
     * 针对 hr_employee 表（或别名 alias，例如 "e"）生成 WHERE 片段（不含 AND）。
     * 返回 "1=1" 表示全部可见，"1=0" 表示不可见。
     */
    public static String employeePredicate(DataScopeFilter filter, String empAlias, String deptAlias) {
        if (filter == null || filter.isEmpty()) {
            return "1=0";
        }
        if (filter.all()) {
            return "1=1";
        }
        String ePrefix = empAlias == null || empAlias.isEmpty() ? "" : empAlias + ".";
        List<String> parts = new ArrayList<>();
        if (!filter.companyIds().isEmpty()) {
            parts.add(ePrefix + "company_id IN (" + joinIds(filter.companyIds()) + ")");
        }
        if (!filter.deptIds().isEmpty()) {
            parts.add(ePrefix + "dept_id IN (" + joinIds(filter.deptIds()) + ")");
        }
        if (!filter.deptPathPrefixes().isEmpty()) {
            String dCond = filter.deptPathPrefixes().stream()
                    .map(p -> sanitizePrefix(p))
                    .map(p -> "d_scope.path LIKE '" + p + "%'")
                    .collect(Collectors.joining(" OR "));
            if (deptAlias != null && !deptAlias.isEmpty()) {
                parts.add("(" + dCond.replace("d_scope.", deptAlias + ".") + ")");
            } else {
                parts.add(ePrefix + "dept_id IN (SELECT d_scope.id FROM org_department d_scope WHERE " + dCond + ")");
            }
        }
        if (filter.selfEmployeeId() != null) {
            parts.add(ePrefix + "id = " + filter.selfEmployeeId());
        }
        return parts.isEmpty() ? "1=0" : "(" + String.join(" OR ", parts) + ")";
    }

    /** 应用到 QueryWrapper<Employee> 上。 */
    public static <T> void applyToEmployeeWrapper(QueryWrapper<T> qw) {
        DataScopeFilter f = SecurityUtils.currentUser().dataScope();
        String pred = employeePredicate(f, null, null);
        if (!"1=1".equals(pred)) {
            qw.apply(pred);
        }
    }

    /** 应用到包含 employee_id 列的表的 QueryWrapper 上。 */
    public static <T> void applyToEmployeeIdWrapper(QueryWrapper<T> qw) {
        DataScopeFilter f = SecurityUtils.currentUser().dataScope();
        String pred = employeePredicate(f, "e_scope", null);
        if (!"1=1".equals(pred)) {
            if ("1=0".equals(pred)) {
                qw.apply("1=0");
            } else {
                qw.apply("employee_id IN (SELECT e_scope.id FROM hr_employee e_scope WHERE " + pred + ")");
            }
        }
    }

    /** 校验单个员工是否在当前用户数据范围内。 */
    public static void assertCanAccessEmployee(Long employeeId, Long companyId, Long deptId, String deptPath) {
        DataScopeFilter f = SecurityUtils.currentUser().dataScope();
        if (canAccessEmployee(f, employeeId, companyId, deptId, deptPath)) {
            return;
        }
        throw BizException.forbidden("无权访问该员工数据");
    }

    public static boolean canAccessEmployee(DataScopeFilter f, Long employeeId, Long companyId, Long deptId, String deptPath) {
        if (f == null || f.isEmpty()) return false;
        if (f.all()) return true;
        if (companyId != null && f.companyIds().contains(companyId)) return true;
        if (deptId != null && f.deptIds().contains(deptId)) return true;
        if (deptPath != null) {
            for (String prefix : f.deptPathPrefixes()) {
                if (deptPath.startsWith(prefix)) return true;
            }
        }
        return employeeId != null && employeeId.equals(f.selfEmployeeId());
    }

    private static String joinIds(Iterable<Long> ids) {
        List<String> list = new ArrayList<>();
        for (Long id : ids) list.add(String.valueOf(id));
        return String.join(",", list);
    }

    private static String sanitizePrefix(String p) {
        // path 只允许数字和斜杠，防止 SQL 注入
        return p.replaceAll("[^0-9/]", "");
    }
}
