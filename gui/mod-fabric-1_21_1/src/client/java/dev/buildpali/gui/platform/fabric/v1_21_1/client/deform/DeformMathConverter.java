package dev.buildpali.gui.platform.fabric.v1_21_1.client.deform;

/**
 * 수식 문자열을 LaTeX 수식 및 유니코드 프리티 매스 표기로 변환하는 유틸리티 (하위 호환 래퍼).
 * 실제 구현은 {@link dev.buildpali.gui.common.math.DeformMathConverter}에 위임됩니다.
 */
public final class DeformMathConverter {

    private DeformMathConverter() {}

    public static String toLatex(String expr) {
        return dev.buildpali.gui.common.math.DeformMathConverter.toLatex(expr);
    }

    public static String toSystemLatex(String xExpr, String yExpr, String zExpr) {
        return dev.buildpali.gui.common.math.DeformMathConverter.toSystemLatex(xExpr, yExpr, zExpr);
    }

    public static String toInlineLatex(String xExpr, String yExpr, String zExpr) {
        return dev.buildpali.gui.common.math.DeformMathConverter.toInlineLatex(xExpr, yExpr, zExpr);
    }

    public static String toUnicodePretty(String expr) {
        return dev.buildpali.gui.common.math.DeformMathConverter.toUnicodePretty(expr);
    }
}
