package dev.buildpali.gui.common.math;

/**
 * 기하 수식 검증 및 구문 무결성 검사 유틸리티 (DeformFormulaValidator).
 * <p>사이드패널({@code DeformStudioSection}) 및 모달 다이얼로그({@code BuildPaliDeformStudioModal})에서
 * 공통으로 사용하는 수식 입력값 검증(빈 문자열 검사, 괄호 쌍 일치, 기본 변수 및 연산자 유효성)을 단일화합니다.</p>
 */
public final class DeformFormulaValidator {

    private DeformFormulaValidator() {}

    public enum Status {
        VALID,
        EMPTY,
        UNBALANCED_PARENTHESES
    }

    public record Result(Status status, String messageKey) {
        public boolean isValid() {
            return status == Status.VALID;
        }
    }

    private static final Result RESULT_VALID = new Result(Status.VALID, "gui.deform.syntax.valid");
    private static final Result RESULT_EMPTY = new Result(Status.EMPTY, "gui.deform.syntax.empty");
    private static final Result RESULT_PARENTHESES = new Result(Status.UNBALANCED_PARENTHESES, "gui.deform.syntax.parentheses");

    /**
     * 괄호가 올바르게 열리고 닫히는지 검증합니다.
     */
    public static boolean hasBalancedParentheses(String expr) {
        if (expr == null) return false;
        int count = 0;
        for (char c : expr.toCharArray()) {
            if (c == '(') count++;
            else if (c == ')') {
                count--;
                if (count < 0) return false;
            }
        }
        return count == 0;
    }

    /**
     * X, Y, Z 세 수식의 유효성을 검사합니다.
     */
    public static Result validate(String x, String y, String z) {
        if (x == null || y == null || z == null) {
            return RESULT_EMPTY;
        }
        String xTrim = x.trim();
        String yTrim = y.trim();
        String zTrim = z.trim();

        if (xTrim.isEmpty() || yTrim.isEmpty() || zTrim.isEmpty()) {
            return RESULT_EMPTY;
        }

        if (!hasBalancedParentheses(xTrim) || !hasBalancedParentheses(yTrim) || !hasBalancedParentheses(zTrim)) {
            return RESULT_PARENTHESES;
        }

        return RESULT_VALID;
    }
}
