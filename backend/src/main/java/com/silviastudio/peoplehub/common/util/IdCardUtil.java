package com.silviastudio.peoplehub.common.util;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.regex.Pattern;

/** 中国大陆 18 位居民身份证校验（GB 11643-1999）。 */
public final class IdCardUtil {

    private static final Pattern PATTERN = Pattern.compile("^[1-9]\\d{16}[\\dXx]$");
    private static final int[] WEIGHTS = {7, 9, 10, 5, 8, 4, 2, 1, 6, 3, 7, 9, 10, 5, 8, 4, 2};
    private static final char[] CHECK = {'1', '0', 'X', '9', '8', '7', '6', '5', '4', '3', '2'};
    private static final DateTimeFormatter BASIC = DateTimeFormatter.ofPattern("uuuuMMdd")
            .withResolverStyle(java.time.format.ResolverStyle.STRICT);

    private IdCardUtil() {
    }

    public static boolean isValid(String id) {
        if (id == null || !PATTERN.matcher(id).matches()) {
            return false;
        }
        int sum = 0;
        for (int i = 0; i < 17; i++) {
            sum += (id.charAt(i) - '0') * WEIGHTS[i];
        }
        if (Character.toUpperCase(id.charAt(17)) != CHECK[sum % 11]) {
            return false;
        }
        LocalDate birth = birthDate(id);
        return birth != null && !birth.isAfter(LocalDate.now()) && birth.getYear() >= 1900;
    }

    public static LocalDate birthDate(String id) {
        try {
            return LocalDate.parse(id.substring(6, 14), BASIC);
        } catch (DateTimeParseException | StringIndexOutOfBoundsException e) {
            return null;
        }
    }

    /** 第 17 位奇数为男，偶数为女。 */
    public static String gender(String id) {
        return (id.charAt(16) - '0') % 2 == 1 ? "MALE" : "FEMALE";
    }

    /** 根据前 17 位计算校验码，生成合法身份证号（用于演示数据）。 */
    public static String withCheckDigit(String first17) {
        int sum = 0;
        for (int i = 0; i < 17; i++) {
            sum += (first17.charAt(i) - '0') * WEIGHTS[i];
        }
        return first17 + CHECK[sum % 11];
    }
}
