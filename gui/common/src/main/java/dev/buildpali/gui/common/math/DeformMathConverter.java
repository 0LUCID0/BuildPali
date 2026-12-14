package dev.buildpali.gui.common.math;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 수식 문자열을 LaTeX 수식 및 유니코드 프리티 매스 표기로 변환하는 순수 공통 수학 유틸리티.
 */
public final class DeformMathConverter {

    private DeformMathConverter() {}

    private static final Pattern MULTIPLY = Pattern.compile("(\\d+(\\.\\d+)?)\\s*\\*\\s*([a-zA-Z(])");
    private static final Pattern VAR_VAR_MULT = Pattern.compile("([xyz])\\s*\\*\\s*([xyz])");
    private static final Pattern SIMPLE_DIV = Pattern.compile("([a-zA-Z0-9_.]+)\\s*/\\s*(\\d+(\\.\\d+)?)");

    /**
     * 단일 수식을 표준 LaTeX 표기로 변환합니다.
     * 예: "y + sin(x/3.0)*2.0" -> "y + 2\\sin\\left(\\frac{x}{3}\\right)"
     */
    public static String toLatex(String expr) {
        if (expr == null || expr.isBlank()) return "";
        String s = expr.trim().replace("**", "^");

        // 1. 부동소수점 정규화 (3.0 -> 3)
        s = s.replaceAll("\\.0+(?=[^0-9]|$)", "");

        // 2. 삼각함수 및 기본 수학 함수 로만체화
        s = s.replaceAll("\\bsin\\b", "\\\\sin");
        s = s.replaceAll("\\bcos\\b", "\\\\cos");
        s = s.replaceAll("\\btan\\b", "\\\\tan");
        s = s.replaceAll("\\basin\\b", "\\\\arcsin");
        s = s.replaceAll("\\bacos\\b", "\\\\arccos");
        s = s.replaceAll("\\batan\\b", "\\\\arctan");
        s = s.replaceAll("\\bsqrt\\b", "\\\\sqrt");
        s = s.replaceAll("\\babs\\(([^)]+)\\)", "\\\\left|$1\\\\right|");
        s = s.replaceAll("\\bpi\\b", "\\\\pi");

        // 3. 단순 분수 (x/3 -> \frac{x}{3})
        Matcher divMatcher = SIMPLE_DIV.matcher(s);
        s = divMatcher.replaceAll("\\\\frac{$1}{$2}");

        // 4. 곱셈 기호 생략 또는 \cdot 변환
        // sin(...)*2 -> 2\sin(...)
        s = s.replaceAll("(\\\\[a-zA-Z]+(?:\\{[^}]*\\}|\\([^)]*\\)))\\s*\\*\\s*(\\d+(\\.\\d+)?)", "$2$1");
        // 2 * sin(...) -> 2\sin(...)
        Matcher multMatcher = MULTIPLY.matcher(s);
        s = multMatcher.replaceAll("$1$3");
        // x * y -> xy
        s = VAR_VAR_MULT.matcher(s).replaceAll("$1$2");
        // 남은 * 는 \cdot
        s = s.replace("*", " \\cdot ");

        // 5. 괄호 크기 자동 조절
        s = s.replaceAll("\\(([^)]+/[^)]+)\\)", "\\\\left($1\\\\right)");

        return s.trim();
    }

    /**
     * X, Y, Z 세 수식을 완전한 LaTeX cases 환경 블록으로 생성합니다.
     */
    public static String toSystemLatex(String xExpr, String yExpr, String zExpr) {
        String lx = toLatex(xExpr);
        String ly = toLatex(yExpr);
        String lz = toLatex(zExpr);

        return String.format(
            "\\begin{cases}\n" +
            "  X' = %s \\\\\n" +
            "  Y' = %s \\\\\n" +
            "  Z' = %s\n" +
            "\\end{cases}",
            lx, ly, lz
        );
    }

    /**
     * 인라인/채팅용 간결한 단일 줄 LaTeX 수식 ($X'=..., Y'=..., Z'=...$)
     */
    public static String toInlineLatex(String xExpr, String yExpr, String zExpr) {
        return String.format("$X' = %s,\\; Y' = %s,\\; Z' = %s$",
            toLatex(xExpr), toLatex(yExpr), toLatex(zExpr));
    }

    /**
     * 마인크래프트 폰트 환경에 최적화된 유니코드 가독성 수식 문자열 생성
     * 예: "x*(1.0+0.2*cos(y/4.0))" -> "x·(1 + 0.2·cos(y/4))"
     */
    public static String toUnicodePretty(String expr) {
        if (expr == null || expr.isBlank()) return "";
        String s = expr.trim().replace("**", "^");
        s = s.replaceAll("\\.0+(?=[^0-9]|$)", "");
        s = s.replace("*", "·");
        s = s.replace("pi", "π");
        s = s.replace("^2", "²");
        s = s.replace("^3", "³");
        s = s.replace("sqrt", "√");
        return s;
    }
}
