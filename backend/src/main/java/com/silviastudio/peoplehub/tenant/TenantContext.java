package com.silviastudio.peoplehub.tenant;

/** 多租户上下文（ThreadLocal），默认租户 1。 */
public final class TenantContext {
    public static final long DEFAULT_TENANT_ID = 1L;
    private static final ThreadLocal<Long> CURRENT = new ThreadLocal<>();

    public static void set(Long tenantId) {
        if (tenantId == null) CURRENT.remove();
        else CURRENT.set(tenantId);
    }

    public static long get() {
        Long id = CURRENT.get();
        return id == null ? DEFAULT_TENANT_ID : id;
    }

    public static void clear() {
        CURRENT.remove();
    }

    private TenantContext() {}
}
