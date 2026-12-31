package com.silviastudio.peoplehub.common.mask;

public final class MaskUtil {

    private MaskUtil() {
    }

    public static String mask(String value, SensitiveType type) {
        if (value == null || value.isEmpty()) {
            return value;
        }
        return switch (type) {
            case MOBILE -> keep(value, 3, 4);
            case ID_NUMBER -> keep(value, 4, 4);
            case BANK_ACCOUNT -> value.length() <= 4 ? "****" : "**** **** **** " + value.substring(value.length() - 4);
        };
    }

    private static String keep(String v, int head, int tail) {
        if (v.length() <= head + tail) {
            return "*".repeat(v.length());
        }
        return v.substring(0, head) + "*".repeat(v.length() - head - tail) + v.substring(v.length() - tail);
    }

    /** 前端回传的值包含 * 时视为"未修改"。 */
    public static boolean isMaskedOrBlank(String value) {
        return value == null || value.isBlank() || value.contains("*");
    }
}
