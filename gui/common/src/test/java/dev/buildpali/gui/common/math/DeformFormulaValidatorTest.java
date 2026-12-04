package dev.buildpali.gui.common.math;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Checks that deform formulas with unbalanced parentheses or empty input are rejected before they are sent.
 */
@DisplayName("DeformFormulaValidator Tests")
class DeformFormulaValidatorTest {

    @Test
    @DisplayName("올바른 괄호 쌍 검증")
    void testBalancedParentheses() {
        assertTrue(DeformFormulaValidator.hasBalancedParentheses("x"));
        assertTrue(DeformFormulaValidator.hasBalancedParentheses("(x + y)"));
        assertTrue(DeformFormulaValidator.hasBalancedParentheses("sin(cos(x * 2.0))"));
        assertTrue(DeformFormulaValidator.hasBalancedParentheses("((a + b) * (c + d))"));

        assertFalse(DeformFormulaValidator.hasBalancedParentheses("(x"));
        assertFalse(DeformFormulaValidator.hasBalancedParentheses("x)"));
        assertFalse(DeformFormulaValidator.hasBalancedParentheses(")x("));
        assertFalse(DeformFormulaValidator.hasBalancedParentheses("sin((x)"));
        assertFalse(DeformFormulaValidator.hasBalancedParentheses(null));
    }

    @Test
    @DisplayName("수식 유효성 검사 - 정상 수식")
    void testValidateValid() {
        var result = DeformFormulaValidator.validate("x", "y + sin(x)", "z * 2");
        assertTrue(result.isValid());
        assertEquals(DeformFormulaValidator.Status.VALID, result.status());
        assertEquals("gui.deform.syntax.valid", result.messageKey());
    }

    @Test
    @DisplayName("수식 유효성 검사 - 빈 수식")
    void testValidateEmpty() {
        var res1 = DeformFormulaValidator.validate("", "y", "z");
        assertFalse(res1.isValid());
        assertEquals(DeformFormulaValidator.Status.EMPTY, res1.status());

        var res2 = DeformFormulaValidator.validate("x", "   ", "z");
        assertFalse(res2.isValid());
        assertEquals(DeformFormulaValidator.Status.EMPTY, res2.status());

        var res3 = DeformFormulaValidator.validate("x", "y", null);
        assertFalse(res3.isValid());
        assertEquals(DeformFormulaValidator.Status.EMPTY, res3.status());
    }

    @Test
    @DisplayName("수식 유효성 검사 - 괄호 불일치")
    void testValidateUnbalanced() {
        var res1 = DeformFormulaValidator.validate("x + (2", "y", "z");
        assertFalse(res1.isValid());
        assertEquals(DeformFormulaValidator.Status.UNBALANCED_PARENTHESES, res1.status());

        var res2 = DeformFormulaValidator.validate("x", "sin(y))", "z");
        assertFalse(res2.isValid());
        assertEquals(DeformFormulaValidator.Status.UNBALANCED_PARENTHESES, res2.status());
    }
}
