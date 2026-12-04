package dev.buildpali.gui.platform.fabric.v1_21_1.client.util;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.EditorState;

import java.math.BigDecimal;
import java.math.MathContext;
import java.math.RoundingMode;

/**
 * Formats counts, volumes, and large numbers according to configurable notation preferences.
 */
public final class LargeNumberFormatter {

    public static final String STYLE_COMMA = "comma";
    public static final String STYLE_KR_HANGUL = "kr_hangul";
    public static final String STYLE_KR_HANJA = "kr_hanja";
    public static final String STYLE_EN_SHORT = "en_short";
    public static final String STYLE_SCIENTIFIC = "scientific";
    public static final String STYLE_ENGINEERING = "engineering";
    public static final String STYLE_ABC = "abc";

    public static final String[] ALL_STYLES = {
        STYLE_COMMA,
        STYLE_KR_HANGUL,
        STYLE_KR_HANJA,
        STYLE_EN_SHORT,
        STYLE_SCIENTIFIC,
        STYLE_ENGINEERING,
        STYLE_ABC
    };

    public static final String SEP_DOT = "dot";
    public static final String SEP_COMMA = "comma";
    public static final String SEP_SPACE = "space";
    public static final String SEP_NONE = "none";

    public static final String[] ALL_SEPS = {
        SEP_DOT,
        SEP_COMMA,
        SEP_SPACE,
        SEP_NONE
    };

    private static final String[] KR_HANGUL_UNITS = {
        "", "만", "억", "조", "경", "해", "자", "양", "구", "간", "정", "재", "극"
    };
    private static final String[] KR_HANJA_UNITS = {
        "", "萬", "億", "兆", "京", "垓", "秭", "穰", "溝", "澗", "正", "載", "極"
    };
    private static final String[] EN_SHORT_UNITS = {
        "", "K", "M", "B", "T", "Qa", "Qi", "Sx", "Sp", "Oc", "No", "Dc"
    };

    private static final BigDecimal BD_1000 = BigDecimal.valueOf(1000);
    private static final BigDecimal BD_10000 = BigDecimal.valueOf(10000);
    private static final BigDecimal BD_TEN = BigDecimal.TEN;

    private LargeNumberFormatter() {}

    public static String format(long value) {
        EditorState st = EditorState.get();
        if (st == null) {
            return format(value, STYLE_COMMA, 2, true, SEP_DOT, 1000);
        }
        return format(
            value,
            st.numberFormatStyle,
            st.numberFormatDecimals,
            st.numberFormatTrimZeros,
            st.numberFormatDecimalSep,
            st.numberFormatThreshold
        );
    }

    public static String format(double value) {
        EditorState st = EditorState.get();
        if (st == null) {
            return format(value, STYLE_COMMA, 2, true, SEP_DOT, 1000);
        }
        return format(
            value,
            st.numberFormatStyle,
            st.numberFormatDecimals,
            st.numberFormatTrimZeros,
            st.numberFormatDecimalSep,
            st.numberFormatThreshold
        );
    }

    public static String format(
        long value,
        String style,
        int decimals,
        boolean trimZeros,
        String decimalSep,
        int threshold
    ) {
        String normStyle = normalizeStyle(style);
        int normDecimals = clampDecimals(decimals);
        Separators seps = Separators.of(decimalSep);
        long normThreshold = Math.max(0L, (long) threshold);

        if (value == 0L) {
            return "0";
        }
        boolean negative = value < 0L;
        BigDecimal abs = BigDecimal.valueOf(value).abs();

        if (STYLE_COMMA.equals(normStyle)) {
            return (negative ? "-" : "") + groupIntegerDigits(abs.toPlainString(), seps.group);
        }
        return formatMagnitude(abs, negative, true, normStyle, normDecimals, trimZeros, seps, normThreshold);
    }

    public static String format(
        double value,
        String style,
        int decimals,
        boolean trimZeros,
        String decimalSep,
        int threshold
    ) {
        if (Double.isNaN(value)) return "NaN";
        if (Double.isInfinite(value)) return value < 0 ? "-Infinity" : "Infinity";

        String normStyle = normalizeStyle(style);
        int normDecimals = clampDecimals(decimals);
        Separators seps = Separators.of(decimalSep);
        long normThreshold = Math.max(0L, (long) threshold);

        if (value == 0.0) {
            return formatDecimal(BigDecimal.ZERO, normDecimals, trimZeros, seps);
        }
        boolean negative = value < 0.0;
        BigDecimal abs = BigDecimal.valueOf(Math.abs(value));
        return formatMagnitude(abs, negative, false, normStyle, normDecimals, trimZeros, seps, normThreshold);
    }

    private static String formatMagnitude(
        BigDecimal abs,
        boolean negative,
        boolean exactIntegerInput,
        String style,
        int decimals,
        boolean trimZeros,
        Separators seps,
        long threshold
    ) {
        if (abs.compareTo(BigDecimal.ZERO) == 0) {
            return exactIntegerInput ? "0" : formatDecimal(BigDecimal.ZERO, decimals, trimZeros, seps);
        }

        BigDecimal bdThreshold = BigDecimal.valueOf(threshold);
        if (STYLE_COMMA.equals(style) || abs.compareTo(bdThreshold) < 0) {
            return formatPlain(abs, negative, exactIntegerInput, decimals, trimZeros, seps);
        }

        return switch (style) {
            case STYLE_KR_HANGUL -> formatTiered(abs, negative, exactIntegerInput, decimals, trimZeros, seps, BD_10000, KR_HANGUL_UNITS);
            case STYLE_KR_HANJA -> formatTiered(abs, negative, exactIntegerInput, decimals, trimZeros, seps, BD_10000, KR_HANJA_UNITS);
            case STYLE_EN_SHORT -> formatTiered(abs, negative, exactIntegerInput, decimals, trimZeros, seps, BD_1000, EN_SHORT_UNITS);
            case STYLE_ABC -> formatAbc(abs, negative, exactIntegerInput, decimals, trimZeros, seps);
            case STYLE_SCIENTIFIC -> formatExponent(abs, negative, decimals, trimZeros, seps, false);
            case STYLE_ENGINEERING -> formatExponent(abs, negative, decimals, trimZeros, seps, true);
            default -> formatPlain(abs, negative, exactIntegerInput, decimals, trimZeros, seps);
        };
    }

    private static String formatPlain(
        BigDecimal abs,
        boolean negative,
        boolean exactIntegerInput,
        int decimals,
        boolean trimZeros,
        Separators seps
    ) {
        if (exactIntegerInput) {
            return (negative ? "-" : "") + groupIntegerDigits(abs.toPlainString(), seps.group);
        }
        BigDecimal rounded = abs.setScale(decimals, RoundingMode.HALF_UP);
        boolean isZero = rounded.compareTo(BigDecimal.ZERO) == 0;
        return (negative && !isZero ? "-" : "") + formatDecimal(rounded, decimals, trimZeros, seps);
    }

    private static String formatTiered(
        BigDecimal abs,
        boolean negative,
        boolean exactIntegerInput,
        int decimals,
        boolean trimZeros,
        Separators seps,
        BigDecimal step,
        String[] units
    ) {
        if (abs.compareTo(step) < 0) {
            return formatPlain(abs, negative, exactIntegerInput, decimals, trimZeros, seps);
        }

        int tier = 0;
        BigDecimal scaled = abs;
        while (scaled.compareTo(step) >= 0 && tier < units.length - 1) {
            scaled = scaled.divide(step, decimals + 6, RoundingMode.HALF_UP);
            tier++;
        }

        BigDecimal rounded = scaled.setScale(decimals, RoundingMode.HALF_UP);
        if (rounded.compareTo(step) >= 0) {
            if (tier < units.length - 1) {
                scaled = scaled.divide(step, decimals + 6, RoundingMode.HALF_UP);
                tier++;
                rounded = scaled.setScale(decimals, RoundingMode.HALF_UP);
            } else {
                return formatExponent(abs, negative, decimals, trimZeros, seps, false);
            }
        }

        boolean isZero = rounded.compareTo(BigDecimal.ZERO) == 0;
        String numStr = formatDecimal(rounded, decimals, trimZeros, seps);
        return (negative && !isZero ? "-" : "") + numStr + units[tier];
    }

    private static String formatAbc(
        BigDecimal abs,
        boolean negative,
        boolean exactIntegerInput,
        int decimals,
        boolean trimZeros,
        Separators seps
    ) {
        if (abs.compareTo(BD_1000) < 0) {
            return formatPlain(abs, negative, exactIntegerInput, decimals, trimZeros, seps);
        }

        int tier = 0;
        BigDecimal scaled = abs;
        while (scaled.compareTo(BD_1000) >= 0) {
            scaled = scaled.divide(BD_1000, decimals + 6, RoundingMode.HALF_UP);
            tier++;
        }

        BigDecimal rounded = scaled.setScale(decimals, RoundingMode.HALF_UP);
        if (rounded.compareTo(BD_1000) >= 0) {
            scaled = scaled.divide(BD_1000, decimals + 6, RoundingMode.HALF_UP);
            tier++;
            rounded = scaled.setScale(decimals, RoundingMode.HALF_UP);
        }

        boolean isZero = rounded.compareTo(BigDecimal.ZERO) == 0;
        String numStr = formatDecimal(rounded, decimals, trimZeros, seps);
        return (negative && !isZero ? "-" : "") + numStr + abcSuffix(tier);
    }

    private static String formatExponent(
        BigDecimal abs,
        boolean negative,
        int decimals,
        boolean trimZeros,
        Separators seps,
        boolean engineering
    ) {
        if (abs.compareTo(BigDecimal.ZERO) == 0) {
            return "0";
        }
        BigDecimal normalized = abs.stripTrailingZeros();
        int rawExp = (normalized.precision() - normalized.scale()) - 1;
        int exp = engineering ? Math.floorDiv(rawExp, 3) * 3 : rawExp;

        BigDecimal mantissa = scaledByPow10(abs, -exp);
        BigDecimal limit = engineering ? BD_1000 : BD_TEN;
        BigDecimal rounded = mantissa.setScale(decimals, RoundingMode.HALF_UP);
        if (rounded.compareTo(limit) >= 0) {
            int step = engineering ? 3 : 1;
            exp += step;
            mantissa = scaledByPow10(mantissa, -step);
            rounded = mantissa.setScale(decimals, RoundingMode.HALF_UP);
        }

        boolean isZero = rounded.compareTo(BigDecimal.ZERO) == 0;
        String numStr = formatDecimal(rounded, decimals, trimZeros, seps);
        return (negative && !isZero ? "-" : "") + numStr + "e" + exp;
    }

    private static BigDecimal scaledByPow10(BigDecimal value, int power) {
        if (power == 0) return value;
        return value.movePointRight(power).round(new MathContext(16, RoundingMode.HALF_UP));
    }

    private static String formatDecimal(
        BigDecimal value,
        int decimals,
        boolean trimZeros,
        Separators seps
    ) {
        BigDecimal scaled = value.setScale(decimals, RoundingMode.HALF_UP);
        if (trimZeros) {
            scaled = scaled.stripTrailingZeros();
            if (scaled.scale() < 0) {
                scaled = scaled.setScale(0, RoundingMode.UNNECESSARY);
            }
        }
        String plain = scaled.toPlainString();
        int dotIdx = plain.indexOf('.');
        if (dotIdx < 0) {
            return groupIntegerDigits(plain, seps.group);
        }
        String intPart = groupIntegerDigits(plain.substring(0, dotIdx), seps.group);
        String fracPart = plain.substring(dotIdx + 1);
        if (fracPart.isEmpty()) {
            return intPart;
        }
        return intPart + seps.decimal + fracPart;
    }

    private static String groupIntegerDigits(String digits, String groupSep) {
        if (groupSep == null || groupSep.isEmpty() || digits.length() <= 3) {
            return digits;
        }
        int len = digits.length();
        StringBuilder sb = new StringBuilder(len + (len - 1) / 3);
        int firstGroupLen = len % 3;
        if (firstGroupLen == 0) firstGroupLen = 3;
        sb.append(digits, 0, firstGroupLen);
        for (int i = firstGroupLen; i < len; i += 3) {
            sb.append(groupSep).append(digits, i, i + 3);
        }
        return sb.toString();
    }

    public static String abcSuffix(int tier) {
        if (tier <= 0) return "";
        StringBuilder sb = new StringBuilder();
        int n = tier;
        while (n > 0) {
            n--;
            sb.append((char) ('a' + (n % 26)));
            n /= 26;
        }
        return sb.reverse().toString();
    }

    public static String styleLangKey(String style) {
        return switch (normalizeStyle(style)) {
            case STYLE_KR_HANGUL -> "gui.settings.numfmt.style.kr_hangul";
            case STYLE_KR_HANJA -> "gui.settings.numfmt.style.kr_hanja";
            case STYLE_EN_SHORT -> "gui.settings.numfmt.style.en_short";
            case STYLE_SCIENTIFIC -> "gui.settings.numfmt.style.scientific";
            case STYLE_ENGINEERING -> "gui.settings.numfmt.style.engineering";
            case STYLE_ABC -> "gui.settings.numfmt.style.abc";
            default -> "gui.settings.numfmt.style.comma";
        };
    }

    public static String normalizeStyle(String style) {
        if (style == null) return STYLE_COMMA;
        return switch (style) {
            case STYLE_COMMA, STYLE_KR_HANGUL, STYLE_KR_HANJA, STYLE_EN_SHORT,
                STYLE_SCIENTIFIC, STYLE_ENGINEERING, STYLE_ABC -> style;
            default -> STYLE_COMMA;
        };
    }

    public static String normalizeSep(String decimalSep) {
        if (decimalSep == null) return SEP_DOT;
        return switch (decimalSep) {
            case SEP_DOT, SEP_COMMA, SEP_SPACE, SEP_NONE -> decimalSep;
            default -> SEP_DOT;
        };
    }

    public static int clampDecimals(int decimals) {
        return Math.max(0, Math.min(4, decimals));
    }

    private record Separators(String group, String decimal) {
        private static final Separators DOT = new Separators(",", ".");
        private static final Separators COMMA = new Separators(".", ",");
        private static final Separators SPACE = new Separators(" ", ".");
        private static final Separators NONE = new Separators("", ".");

        static Separators of(String sep) {
            return switch (normalizeSep(sep)) {
                case SEP_COMMA -> COMMA;
                case SEP_SPACE -> SPACE;
                case SEP_NONE -> NONE;
                default -> DOT;
            };
        }
    }
}
