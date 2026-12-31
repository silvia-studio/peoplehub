package com.silviastudio.peoplehub.common.security;

import java.util.Set;

/** 注入 SecurityContext 的登录用户上下文。 */
public record LoginUser(
        Long userId,
        String username,
        String displayName,
        Long employeeId,
        boolean superAdmin,
        Set<String> roleCodes,
        Set<String> permissions,
        DataScopeFilter dataScope
) {
    public boolean hasPermission(String code) {
        return superAdmin || permissions.contains(code);
    }
}
