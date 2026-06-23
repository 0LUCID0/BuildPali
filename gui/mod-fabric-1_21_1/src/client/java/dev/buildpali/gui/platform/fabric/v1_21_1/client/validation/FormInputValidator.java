package dev.buildpali.gui.platform.fabric.v1_21_1.client.validation;

/**
 * AXIOM GUI 폼 입력 유효성 검사 및 피드백.
 * block, biome, radius 필드의 종합 검증.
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
    }

    /**
     * Block 입력 필드 검증
     */
    public static ValidationResult validateBlock(String blockId) {
        if (blockId == null || blockId.trim().isEmpty()) {
            return ValidationResult.error("Block을 입력하세요", "stone");
        }

        String trimmed = blockId.trim();

        // 유효성 검사
        if (!BlockValidator.isValid(trimmed)) {
            String normalized = BlockValidator.normalize(trimmed);
            return ValidationResult.warning(
                "유효하지 않은 Block ID 형식",
                "다음과 같이 입력하세요: " + normalized
            );
        }

        // 네임스페이스 보정 제안
        if (!trimmed.contains(":")) {
            String normalized = BlockValidator.normalize(trimmed);
            return ValidationResult.warning(
                "네임스페이스 미입력",
                normalized + " 로 자동 수정"
            );
        }

        return ValidationResult.ok();
    }

    /**
     * Biome 입력 필드 검증
     */
    public static ValidationResult validateBiome(String biomeId) {
        if (biomeId == null || biomeId.trim().isEmpty()) {
            return ValidationResult.error("Biome을 입력하세요", "minecraft:plains");
        }

        String trimmed = biomeId.trim();

        // 유효성 검사
        if (!BiomeValidator.isValid(trimmed)) {
            String normalized = BiomeValidator.normalize(trimmed);
            return ValidationResult.warning(
                "유효하지 않은 Biome ID 형식",
                "다음과 같이 입력하세요: " + normalized
            );
        }

        // 네임스페이스 보정 제안
        if (!trimmed.contains(":")) {
            String normalized = BiomeValidator.normalize(trimmed);
            return ValidationResult.warning(
                "네임스페이스 미입력",
                normalized + " 로 자동 수정"
            );
        }

        return ValidationResult.ok();
    }

    /**
     * Radius 입력 필드 검증
     */
    public static ValidationResult validateRadius(int radius) {
        if (radius < 1) {
            return ValidationResult.error("최소 반경은 1입니다", "1");
        }
        if (radius > 100) {
            return ValidationResult.warning("매우 큰 반경입니다 (성능 저하 가능)", "50");
        }
        return ValidationResult.ok();
    }

    /**
     * Radius 문자열 입력 검증
     */
    public static ValidationResult validateRadiusString(String radiusStr) {
        if (radiusStr == null || radiusStr.trim().isEmpty()) {
            return ValidationResult.error("반경을 입력하세요", "5");
        }

        try {
            int radius = Integer.parseInt(radiusStr.trim());
            return validateRadius(radius);
        } catch (NumberFormatException e) {
            return ValidationResult.error("숫자를 입력하세요", "5");
        }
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
        if (!BlockValidator.isValid(blockId)) {
            return BlockValidator.normalize(blockId);
        }
        return blockId;
    }

    /**
     * 자동 정정 (사용자가 명시하지 않으면 제안사항으로 정정)
     */
    public static String autocorrectBiome(String biomeId) {
        if (!BiomeValidator.isValid(biomeId)) {
            return BiomeValidator.normalize(biomeId);
        }
        return biomeId;
    }

    /**
     * 자동 정정 (반경)
     */
    public static int autocorrectRadius(int radius) {
        if (radius < 1) return 1;
        if (radius > 100) return 50;
        return radius;
    }
}

