package dev.buildpali.core.logic.util;
import java.util.Locale;
import java.util.regex.Pattern;

public final class ExpressionEvaluator {

    private static final Pattern WHITESPACE_PATTERN = Pattern.compile("\\s+");

    private ExpressionEvaluator() {
        // 유틸리티 클래스는 인스턴스화할 수 없습니다.
    }

    public static double evaluate(String expr) {
        // 공백 제거 및 소문자로 변환
        expr = WHITESPACE_PATTERN.matcher(expr).replaceAll("").toLowerCase(Locale.ROOT);

        // 상수 치환
        expr = expr.replace("pi", String.valueOf(Math.PI));
        expr = expr.replace("e", String.valueOf(Math.E));

        // 함수 치환 (간단한 구현)
        expr = evalFunctions(expr);

        // 수식 계산
        return evalSimple(expr);
    }

    private static String evalFunctions(String expr) {
        // 함수 치환 로직 구현
        return expr;
    }

    private static double evalSimple(String expr) {
        // 간단한 수식 계산 로직 구현
        return 0.0;
    }
}
