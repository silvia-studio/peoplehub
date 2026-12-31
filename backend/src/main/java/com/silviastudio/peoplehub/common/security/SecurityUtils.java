package com.silviastudio.peoplehub.common.security;

import com.silviastudio.peoplehub.common.exception.BizException;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;

public final class SecurityUtils {

    private SecurityUtils() {
    }

    public static LoginUser currentUser() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || !(auth.getPrincipal() instanceof LoginUser user)) {
            throw new BizException(HttpStatus.UNAUTHORIZED, "请先登录");
        }
        return user;
    }

    public static LoginUser currentUserOrNull() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth != null && auth.getPrincipal() instanceof LoginUser user) {
            return user;
        }
        return null;
    }

    public static Long currentUserIdOrNull() {
        LoginUser u = currentUserOrNull();
        return u == null ? null : u.userId();
    }

    public static boolean hasPermission(String code) {
        LoginUser u = currentUserOrNull();
        return u != null && u.hasPermission(code);
    }

    public static void requirePermission(String code) {
        if (!hasPermission(code)) {
            throw BizException.forbidden("没有权限执行该操作");
        }
    }
}
