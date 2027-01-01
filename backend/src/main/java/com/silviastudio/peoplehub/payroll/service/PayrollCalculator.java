package com.silviastudio.peoplehub.payroll.service;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * 中国大陆个人所得税「累计预扣法」与五险一金计算器（纯函数，便于单元测试）。
 *
 * <p>综合所得年度预扣率表（《个人所得税法》）：
 * <ul>
 *   <li>≤ 36,000：3%，速算扣除 0</li>
 *   <li>36,000 ~ 144,000：10%，速算扣除 2,520</li>
 *   <li>144,000 ~ 300,000：20%，速算扣除 16,920</li>
 *   <li>300,000 ~ 420,000：25%，速算扣除 31,920</li>
 *   <li>420,000 ~ 660,000：30%，速算扣除 52,920</li>
 *   <li>660,000 ~ 960,000：35%，速算扣除 85,920</li>
 *   <li>> 960,000：45%，速算扣除 181,920</li>
 * </ul>
 */
public final class PayrollCalculator {

    public static final BigDecimal STD_DEDUCTION_PER_MONTH = new BigDecimal("5000.00");

    private static final BigDecimal[] BRACKETS = {
            new BigDecimal("36000"),
            new BigDecimal("144000"),
            new BigDecimal("300000"),
            new BigDecimal("420000"),
            new BigDecimal("660000"),
            new BigDecimal("960000")
    };
    private static final BigDecimal[] RATES = {
            new BigDecimal("0.03"),
            new BigDecimal("0.10"),
            new BigDecimal("0.20"),
            new BigDecimal("0.25"),
            new BigDecimal("0.30"),
            new BigDecimal("0.35"),
            new BigDecimal("0.45")
    };
    private static final BigDecimal[] QUICK_DEDUCTIONS = {
            BigDecimal.ZERO,
            new BigDecimal("2520"),
            new BigDecimal("16920"),
            new BigDecimal("31920"),
            new BigDecimal("52920"),
            new BigDecimal("85920"),
            new BigDecimal("181920")
    };

    private PayrollCalculator() {}

    /** 基数封顶保底。 */
    public static BigDecimal clamp(BigDecimal base, BigDecimal min, BigDecimal max) {
        if (base == null) return min;
        if (base.compareTo(min) < 0) return min;
        if (base.compareTo(max) > 0) return max;
        return base;
    }

    /** 按累计应纳税所得额计算累计应预扣个税（四舍五入保留 2 位）。 */
    public static BigDecimal calcCumulativeTax(BigDecimal cumTaxable) {
        if (cumTaxable == null || cumTaxable.compareTo(BigDecimal.ZERO) <= 0) {
            return BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        }
        int tier = 6;
        for (int i = 0; i < BRACKETS.length; i++) {
            if (cumTaxable.compareTo(BRACKETS[i]) <= 0) {
                tier = i;
                break;
            }
        }
        BigDecimal tax = cumTaxable.multiply(RATES[tier]).subtract(QUICK_DEDUCTIONS[tier]);
        return tax.max(BigDecimal.ZERO).setScale(2, RoundingMode.HALF_UP);
    }

    /** 计算本期应预扣税额 = max(0, 累计应扣 - 累计已预扣)。 */
    public static BigDecimal calcMonthWithholdingTax(BigDecimal cumTax, BigDecimal prevCumTax) {
        BigDecimal diff = cumTax.subtract(prevCumTax == null ? BigDecimal.ZERO : prevCumTax);
        return diff.max(BigDecimal.ZERO).setScale(2, RoundingMode.HALF_UP);
    }

    public static BigDecimal money(BigDecimal v) {
        return (v == null ? BigDecimal.ZERO : v).setScale(2, RoundingMode.HALF_UP);
    }
}
