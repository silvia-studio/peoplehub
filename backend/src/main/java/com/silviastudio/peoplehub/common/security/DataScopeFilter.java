package com.silviastudio.peoplehub.common.security;

import java.util.Collections;
import java.util.Set;

/**
 * 解析后的当前用户可见员工范围（多角色取并集）。
 */
public record DataScopeFilter(
        boolean all,
        Set<Long> companyIds,
        Set<Long> deptIds,
        Set<String> deptPathPrefixes,
        Long selfEmployeeId
) {
    public static DataScopeFilter allowAll() {
        return new DataScopeFilter(true, Collections.emptySet(), Collections.emptySet(), Collections.emptySet(), null);
    }

    public static DataScopeFilter denyAll() {
        return new DataScopeFilter(false, Collections.emptySet(), Collections.emptySet(), Collections.emptySet(), null);
    }

    public boolean isEmpty() {
        return !all
                && companyIds.isEmpty()
                && deptIds.isEmpty()
                && deptPathPrefixes.isEmpty()
                && selfEmployeeId == null;
    }
}
