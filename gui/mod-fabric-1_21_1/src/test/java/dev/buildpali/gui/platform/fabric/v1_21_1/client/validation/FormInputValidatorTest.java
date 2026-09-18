package dev.buildpali.gui.platform.fabric.v1_21_1.client.validation;

import net.minecraft.SharedConstants;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("FormInputValidator Unit Tests")
class FormInputValidatorTest {

    @BeforeAll
    static void setUp() {
        try {
            SharedConstants.createGameVersion();
        } catch (Throwable ignored) {
        }
    }

    @Test
    @DisplayName("validateBlock: 정상, 경고(shorthand), 에러(빈문자열) 판정 검증")
    void testValidateBlock() {
        var okResult = FormInputValidator.validateBlock("minecraft:stone");
        assertTrue(okResult.valid);
        assertEquals(FormInputValidator.ValidationResult.Type.VALID, okResult.type);

        var warnResult = FormInputValidator.validateBlock("stone");
        assertFalse(warnResult.valid);
        assertEquals(FormInputValidator.ValidationResult.Type.WARNING, warnResult.type);
        assertNotNull(warnResult.suggestion);

        var errResult = FormInputValidator.validateBlock("");
        assertFalse(errResult.valid);
        assertEquals(FormInputValidator.ValidationResult.Type.ERROR, errResult.type);
    }

    @Test
    @DisplayName("validateBiome: 정상, 경고(shorthand), 에러 판정 검증")
    void testValidateBiome() {
        var okResult = FormInputValidator.validateBiome("minecraft:plains");
        assertTrue(okResult.valid);
        assertEquals(FormInputValidator.ValidationResult.Type.VALID, okResult.type);

        var warnResult = FormInputValidator.validateBiome("plains");
        assertFalse(warnResult.valid);
        assertEquals(FormInputValidator.ValidationResult.Type.WARNING, warnResult.type);

        var errResult = FormInputValidator.validateBiome(null);
        assertFalse(errResult.valid);
        assertEquals(FormInputValidator.ValidationResult.Type.ERROR, errResult.type);
    }

    @Test
    @DisplayName("validateRadius: 최소값, 정상 범위, 대용량 경고 판정 검증")
    void testValidateRadius() {
        var minErr = FormInputValidator.validateRadius(0);
        assertFalse(minErr.valid);
        assertEquals(FormInputValidator.ValidationResult.Type.ERROR, minErr.type);

        var ok = FormInputValidator.validateRadius(10);
        assertTrue(ok.valid);
        assertEquals(FormInputValidator.ValidationResult.Type.VALID, ok.type);

        var largeWarn = FormInputValidator.validateRadius(150);
        assertFalse(largeWarn.valid);
        assertEquals(FormInputValidator.ValidationResult.Type.WARNING, largeWarn.type);
    }

    @Test
    @DisplayName("validateRadiusString: 수치 파싱 및 문자열 유효성 검증")
    void testValidateRadiusString() {
        var ok = FormInputValidator.validateRadiusString("15");
        assertTrue(ok.valid);

        var notNum = FormInputValidator.validateRadiusString("abc");
        assertFalse(notNum.valid);
        assertEquals(FormInputValidator.ValidationResult.Type.ERROR, notNum.type);

        var empty = FormInputValidator.validateRadiusString("  ");
        assertFalse(empty.valid);
        assertEquals(FormInputValidator.ValidationResult.Type.ERROR, empty.type);
    }

    @Test
    @DisplayName("validateForm: 복합 폼 검증 상태 취합 검증")
    void testValidateForm() {
        var formResult = FormInputValidator.validateForm("minecraft:stone", "minecraft:plains", 10);
        assertTrue(formResult.isValid());

        var partialWarn = FormInputValidator.validateForm("stone", "minecraft:plains", 10);
        assertFalse(partialWarn.isValid());
        assertTrue(partialWarn.getWarningCount() > 0);
    }
}
