package dev.buildpali.gui.platform.fabric.v1_21_1.client.validation;

import net.minecraft.text.Text;

/**
 * AXIOM GUI 폼 입력 유효성 검사 및 피드백 (Fabric Adapter).
 * 순수 비즈니스 로직은 {@link dev.buildpali.gui.common.validation.FormInputValidator}에 위임하며,
 * 마인크래프트 클라이언트의 {@link Text#translatable} 다국어 텍스트 번역을 결합합니다.
 */
public class FormInputValidator {

    public static class ValidationResult {
        public final boolean valid;
        public final String errorMessage;
        public final String suggestion;
        public final Type type;

        public enum Type {
            VALID, WARNING, ERROR
        }

        public ValidationResult(boolean valid, String message, String suggestion, Type type) {
            this.valid = valid;
            this.errorMessage = message;
            this.suggestion = suggestion;
            this.type = type;
        }

        public static ValidationResult ok() {
            return new ValidationResult(true, null, null, Type.VALID);
        }

        public static ValidationResult warning(String message, String suggestion) {
            return new ValidationResult(false, message, suggestion, Type.WARNING);
        }

        public static ValidationResult error(String message, String suggestion) {
            return new ValidationResult(false, message, suggestion, Type.ERROR);
        }

        public static ValidationResult fromCommon(dev.buildpali.gui.common.validation.FormInputValidator.ValidationResult res) {
            if (res.type == dev.buildpali.gui.common.validation.FormInputValidator.ValidationResult.Type.VALID) {
                return ValidationResult.ok();
            }
            String msg = res.messageKey != null ? Text.translatable(res.messageKey).getString() : "";
            String sug = res.suggestion;
            if (res.messageKey != null && res.messageKey.endsWith(".no_namespace")) {
                sug = Text.translatable("gui.validate.block.auto_correct", res.suggestion).getString();
            } else if (res.messageKey != null && res.messageKey.endsWith(".invalid_id")) {
                sug = Text.translatable("gui.validate.block.suggestion", res.suggestion).getString();
            }
            if (res.type == dev.buildpali.gui.common.validation.FormInputValidator.ValidationResult.Type.WARNING) {
                return ValidationResult.warning(msg, sug);
            }
            return ValidationResult.error(msg, sug);
        }
    }

    /**
     * Block 입력 필드 검증
     */
    public static ValidationResult validateBlock(String blockId) {
        return ValidationResult.fromCommon(dev.buildpali.gui.common.validation.FormInputValidator.validateBlock(blockId));
    }

    /**
     * Biome 입력 필드 검증
     */
    public static ValidationResult validateBiome(String biomeId) {
        return ValidationResult.fromCommon(dev.buildpali.gui.common.validation.FormInputValidator.validateBiome(biomeId));
    }

    /**
     * Radius 입력 필드 검증
     */
    public static ValidationResult validateRadius(int radius) {
        return ValidationResult.fromCommon(dev.buildpali.gui.common.validation.FormInputValidator.validateRadius(radius));
    }

    /**
     * Radius 문자열 입력 검증
     */
    public static ValidationResult validateRadiusString(String radiusStr) {
        return ValidationResult.fromCommon(dev.buildpali.gui.common.validation.FormInputValidator.validateRadiusString(radiusStr));
    }

    /**
     * 전체 폼 입력 검증
     */
    public static FormValidationResult validateForm(String block, String biome, int radius) {
        ValidationResult blockResult = validateBlock(block);
        ValidationResult biomeResult = validateBiome(biome);
        ValidationResult radiusResult = validateRadius(radius);

        return new FormValidationResult(blockResult, biomeResult, radiusResult);
    }

    /**
     * 전체 폼 유효성 검사 결과
     */
    public static class FormValidationResult {
        public final ValidationResult block;
        public final ValidationResult biome;
        public final ValidationResult radius;

        public FormValidationResult(
            ValidationResult block,
            ValidationResult biome,
            ValidationResult radius
        ) {
            this.block = block;
            this.biome = biome;
            this.radius = radius;
        }

        public boolean isValid() {
            return block.valid && biome.valid && radius.valid;
        }

        public boolean hasErrors() {
            return block.type == ValidationResult.Type.ERROR
                || biome.type == ValidationResult.Type.ERROR
                || radius.type == ValidationResult.Type.ERROR;
        }

        public int getErrorCount() {
            int count = 0;
            if (block.type == ValidationResult.Type.ERROR) count++;
            if (biome.type == ValidationResult.Type.ERROR) count++;
            if (radius.type == ValidationResult.Type.ERROR) count++;
            return count;
        }

        public int getWarningCount() {
            int count = 0;
            if (block.type == ValidationResult.Type.WARNING) count++;
            if (biome.type == ValidationResult.Type.WARNING) count++;
            if (radius.type == ValidationResult.Type.WARNING) count++;
            return count;
        }
    }

    /**
     * 자동 정정 (사용자가 명시하지 않으면 제안사항으로 정정)
     */
    public static String autocorrectBlock(String blockId) {
        return dev.buildpali.gui.common.validation.FormInputValidator.autocorrectBlock(blockId);
    }

    /**
     * 자동 정정 (사용자가 명시하지 않으면 제안사항으로 정정)
     */
    public static String autocorrectBiome(String biomeId) {
        return dev.buildpali.gui.common.validation.FormInputValidator.autocorrectBiome(biomeId);
    }

    /**
     * 자동 정정 (반경)
     */
    public static int autocorrectRadius(int radius) {
        return dev.buildpali.gui.common.validation.FormInputValidator.autocorrectRadius(radius);
    }
}

