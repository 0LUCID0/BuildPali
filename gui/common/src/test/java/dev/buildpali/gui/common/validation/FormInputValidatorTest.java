package dev.buildpali.gui.common.validation;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("FormInputValidator (Common) Unit Tests")
class FormInputValidatorTest {

    @Test
    @DisplayName("validateBlock: 정상, 네임스페이스 누락 경고, 비정상 ID 경고, 빈문자열 에러 판정 검증")
    void testValidateBlock() {
        var okResult = FormInputValidator.validateBlock("minecraft:stone");
        assertTrue(okResult.valid);
        assertEquals(FormInputValidator.ValidationResult.Type.VALID, okResult.type);

        var warnResult = FormInputValidator.validateBlock("stone");
        assertFalse(warnResult.valid);
        assertEquals(FormInputValidator.ValidationResult.Type.WARNING, warnResult.type);
        assertEquals("gui.validate.block.no_namespace", warnResult.messageKey);
        assertEquals("minecraft:stone", warnResult.suggestion);

        var invalidResult = FormInputValidator.validateBlock("stone:invalid@chars");
        assertFalse(invalidResult.valid);
        assertEquals(FormInputValidator.ValidationResult.Type.WARNING, invalidResult.type);
        assertEquals("gui.validate.block.invalid_id", invalidResult.messageKey);

        var errResult = FormInputValidator.validateBlock("");
        assertFalse(errResult.valid);
        assertEquals(FormInputValidator.ValidationResult.Type.ERROR, errResult.type);
        assertEquals("gui.validate.block.empty", errResult.messageKey);
    }

    @Test
    @DisplayName("validateBiome: 정상, 네임스페이스 누락 경고, 에러 판정 검증")
    void testValidateBiome() {
        var okResult = FormInputValidator.validateBiome("minecraft:plains");
        assertTrue(okResult.valid);
        assertEquals(FormInputValidator.ValidationResult.Type.VALID, okResult.type);

        var warnResult = FormInputValidator.validateBiome("plains");
        assertFalse(warnResult.valid);
        assertEquals(FormInputValidator.ValidationResult.Type.WARNING, warnResult.type);
        assertEquals("minecraft:plains", warnResult.suggestion);

        var errResult = FormInputValidator.validateBiome(null);
        assertFalse(errResult.valid);
        assertEquals(FormInputValidator.ValidationResult.Type.ERROR, errResult.type);
        assertEquals("gui.validate.biome.empty", errResult.messageKey);
    }

    @Test
    @DisplayName("validateRadius: 최소값, 정상 범위, 대용량 경고 판정 검증")
    void testValidateRadius() {
        var minErr = FormInputValidator.validateRadius(0);
        assertFalse(minErr.valid);
        assertEquals(FormInputValidator.ValidationResult.Type.ERROR, minErr.type);
        assertEquals("gui.validate.radius.min", minErr.messageKey);

        var ok = FormInputValidator.validateRadius(10);
        assertTrue(ok.valid);
        assertEquals(FormInputValidator.ValidationResult.Type.VALID, ok.type);

        var largeWarn = FormInputValidator.validateRadius(150);
        assertFalse(largeWarn.valid);
        assertEquals(FormInputValidator.ValidationResult.Type.WARNING, largeWarn.type);
        assertEquals("gui.validate.radius.large_warn", largeWarn.messageKey);
    }

    @Test
    @DisplayName("validateRadiusString: 수치 파싱 및 문자열 유효성 검증")
    void testValidateRadiusString() {
        var ok = FormInputValidator.validateRadiusString("15");
        assertTrue(ok.valid);

        var notNum = FormInputValidator.validateRadiusString("abc");
        assertFalse(notNum.valid);
        assertEquals(FormInputValidator.ValidationResult.Type.ERROR, notNum.type);
        assertEquals("gui.validate.radius.not_a_number", notNum.messageKey);

        var empty = FormInputValidator.validateRadiusString("  ");
        assertFalse(empty.valid);
        assertEquals(FormInputValidator.ValidationResult.Type.ERROR, empty.type);
        assertEquals("gui.validate.radius.empty", empty.messageKey);
    }

    @Test
    @DisplayName("validateForm: 복합 폼 검증 상태 취합 검증")
    void testValidateForm() {
        var formResult = FormInputValidator.validateForm("minecraft:stone", "minecraft:plains", 10);
        assertTrue(formResult.isValid());
        assertFalse(formResult.hasErrors());
        assertEquals(0, formResult.getErrorCount());
        assertEquals(0, formResult.getWarningCount());

        var partialWarn = FormInputValidator.validateForm("stone", "minecraft:plains", 10);
        assertFalse(partialWarn.isValid());
        assertFalse(partialWarn.hasErrors());
        assertEquals(1, partialWarn.getWarningCount());

        var errorForm = FormInputValidator.validateForm("", "minecraft:plains", -1);
        assertFalse(errorForm.isValid());
        assertTrue(errorForm.hasErrors());
        assertEquals(2, errorForm.getErrorCount());
    }

    @Test
    @DisplayName("autocorrect: 블록, 바이옴, 반경 자동 보정 검증")
    void testAutocorrect() {
        assertEquals("minecraft:stone", FormInputValidator.autocorrectBlock("stone"));
        assertEquals("minecraft:stone", FormInputValidator.autocorrectBlock("minecraft:stone"));
        assertEquals("minecraft:plains", FormInputValidator.autocorrectBiome("plains"));
        assertEquals(1, FormInputValidator.autocorrectRadius(0));
        assertEquals(50, FormInputValidator.autocorrectRadius(120));
        assertEquals(15, FormInputValidator.autocorrectRadius(15));
    }
}
