package dev.buildpali.gui.common.math;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Checks the pretty-printed form of deform formulas: trig, absolute value, fractions, multiplication and number
 * normalisation.
 */
class DeformMathConverterTest {

    @Test
    @DisplayName("null 또는 빈 문자열 입력 시 빈 문자열을 반환해야 한다")
    void testNullOrBlank() {
        assertEquals("", DeformMathConverter.toLatex(null));
        assertEquals("", DeformMathConverter.toLatex(""));
        assertEquals("", DeformMathConverter.toLatex("   "));
        assertEquals("", DeformMathConverter.toLatex("\t\n"));
        assertEquals("", DeformMathConverter.toUnicodePretty(null));
        assertEquals("", DeformMathConverter.toUnicodePretty(""));
        assertEquals("", DeformMathConverter.toUnicodePretty("   "));
    }

    @Test
    @DisplayName("기본 변수 항등식 변환")
    void testIdentity() {
        assertEquals("x", DeformMathConverter.toLatex("x"));
        assertEquals("y", DeformMathConverter.toLatex("y"));
        assertEquals("z", DeformMathConverter.toLatex("z"));
    }

    @Test
    @DisplayName("소수점 정규화: 3.0 -> 3")
    void testFloatNormalization() {
        assertEquals("x + 3", DeformMathConverter.toLatex("x + 3.0"));
        assertEquals("x + 3.5", DeformMathConverter.toLatex("x + 3.5"));
    }

    @Test
    @DisplayName("삼각함수 및 수학 기호 로만체화")
    void testTrigFunctions() {
        assertTrue(DeformMathConverter.toLatex("sin(x)").contains("\\sin"));
        assertTrue(DeformMathConverter.toLatex("cos(y)").contains("\\cos"));
        assertTrue(DeformMathConverter.toLatex("tan(z)").contains("\\tan"));
        assertTrue(DeformMathConverter.toLatex("sqrt(x)").contains("\\sqrt"));
        assertTrue(DeformMathConverter.toLatex("pi").contains("\\pi"));
    }

    @Test
    @DisplayName("절댓값 함수 변환: abs(x) -> \\left|x\\right|")
    void testAbsoluteValue() {
        assertEquals("\\left|x\\right|", DeformMathConverter.toLatex("abs(x)"));
    }

    @Test
    @DisplayName("단순 분수 변환: x/3 -> \\frac{x}{3}")
    void testFraction() {
        assertEquals("\\frac{x}{3}", DeformMathConverter.toLatex("x/3"));
    }

    @Test
    @DisplayName("곱셈 기호 생략 및 계수 앞 배치: 2 * x -> 2x, x * y -> xy")
    void testMultiplication() {
        assertEquals("2x", DeformMathConverter.toLatex("2 * x"));
        assertEquals("xy", DeformMathConverter.toLatex("x * y"));
    }

    @Test
    @DisplayName("복합 기하 변형 수식 변환 검증")
    void testComplexFormula() {
        String result = DeformMathConverter.toLatex("y + sin(x/3.0)*2.0");
        assertNotNull(result);
        assertTrue(result.contains("\\sin"));
        assertTrue(result.contains("\\frac{x}{3}"));
    }

    @Test
    @DisplayName("toSystemLatex: 3축 연립방정식 cases 환경 블록 생성")
    void testSystemLatex() {
        String system = DeformMathConverter.toSystemLatex("x", "y + 1", "z");
        assertTrue(system.startsWith("\\begin{cases}"));
        assertTrue(system.endsWith("\\end{cases}"));
        assertTrue(system.contains("X' = x"));
        assertTrue(system.contains("Y' = y + 1"));
        assertTrue(system.contains("Z' = z"));
    }

    @Test
    @DisplayName("toInlineLatex: 단일 라인 수식 문자열 생성")
    void testInlineLatex() {
        String inline = DeformMathConverter.toInlineLatex("x", "y", "z");
        assertEquals("$X' = x,\\; Y' = y,\\; Z' = z$", inline);
    }

    @Test
    @DisplayName("toUnicodePretty: 마인크래프트 UI 친화적 유니코드 변환")
    void testUnicodePretty() {
        String pretty = DeformMathConverter.toUnicodePretty("x**2 + sqrt(y) + pi*3.0");
        assertTrue(pretty.contains("²"));
        assertTrue(pretty.contains("√"));
        assertTrue(pretty.contains("π"));
        assertTrue(pretty.contains("·"));
        assertFalse(pretty.contains("3.0"));
    }
}
