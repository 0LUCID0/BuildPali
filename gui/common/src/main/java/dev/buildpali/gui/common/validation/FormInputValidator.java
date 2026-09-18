package dev.buildpali.gui.common.validation;

import java.util.Locale;

/**
 * Platform-independent form input validation and feedback engine.
 * Validates block IDs, biome IDs, and brush radii without Minecraft client dependencies.
 */
public class FormInputValidator {

    public static class ValidationResult {
        public final boolean valid;
        public final String messageKey;
        public final String suggestion;
        public final Type type;

        public enum Type {
            VALID, WARNING, ERROR
        }

        public ValidationResult(boolean valid, String messageKey, String suggestion, Type type) {
            this.valid = valid;
            this.messageKey = messageKey;
            this.suggestion = suggestion;
            this.type = type;
        }

        public static ValidationResult ok() {
            return new ValidationResult(true, null, null, Type.VALID);
        }

        public static ValidationResult warning(String messageKey, String suggestion) {
            return new ValidationResult(false, messageKey, suggestion, Type.WARNING);
        }

        public static ValidationResult error(String messageKey, String suggestion) {
            return new ValidationResult(false, messageKey, suggestion, Type.ERROR);
        }
    }

    public static boolean isValidIdentifier(String id) {
        if (id == null || id.trim().isEmpty()) {
            return false;
        }
        String trimmed = id.trim();
        if (!trimmed.contains(":")) {
            return isAlphaNumericUnder(trimmed);
        }
        if (trimmed.startsWith(":") || trimmed.endsWith(":")) {
            return false;
        }
        String[] parts = trimmed.split(":", 2);
        if (parts.length != 2 || parts[0].isEmpty() || parts[1].isEmpty()) {
            return false;
        }
        return isValidNamespace(parts[0]) && isValidPath(parts[1]);
    }

    private static boolean isAlphaNumericUnder(String s) {
        if (s.isEmpty()) return false;
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (!((c >= 'a' && c <= 'z') || (c >= '0' && c <= '9') || c == '_')) {
                return false;
            }
        }
        return true;
    }

    private static boolean isValidNamespace(String s) {
        if (s.isEmpty()) return false;
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (!((c >= 'a' && c <= 'z') || (c >= '0' && c <= '9') || c == '_' || c == '-')) {
                return false;
            }
        }
        return true;
    }

    private static boolean isValidPath(String s) {
        if (s.isEmpty()) return false;
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (!((c >= 'a' && c <= 'z') || (c >= '0' && c <= '9') || c == '_' || c == '-' || c == '/')) {
                return false;
            }
        }
        return true;
    }

    public static String normalizeIdentifier(String id, String defaultNamespace) {
        if (id == null || id.trim().isEmpty()) {
            return defaultNamespace + ":stone";
        }
        String trimmed = id.trim().toLowerCase(Locale.ROOT);
        if (!trimmed.contains(":")) {
            return defaultNamespace + ":" + trimmed;
        }
        return trimmed;
    }

    public static ValidationResult validateBlock(String blockId) {
        if (blockId == null || blockId.trim().isEmpty()) {
            return ValidationResult.error("gui.validate.block.empty", "stone");
        }
        String trimmed = blockId.trim();
        if (!isValidIdentifier(trimmed)) {
            String normalized = normalizeIdentifier(trimmed, "minecraft");
            return ValidationResult.warning("gui.validate.block.invalid_id", normalized);
        }
        if (!trimmed.contains(":")) {
            String normalized = normalizeIdentifier(trimmed, "minecraft");
            return ValidationResult.warning("gui.validate.block.no_namespace", normalized);
        }
        return ValidationResult.ok();
    }

    public static ValidationResult validateBiome(String biomeId) {
        if (biomeId == null || biomeId.trim().isEmpty()) {
            return ValidationResult.error("gui.validate.biome.empty", "minecraft:plains");
        }
        String trimmed = biomeId.trim();
        if (!isValidIdentifier(trimmed)) {
            String normalized = normalizeIdentifier(trimmed, "minecraft");
            return ValidationResult.warning("gui.validate.biome.invalid_id", normalized);
        }
        if (!trimmed.contains(":")) {
            String normalized = normalizeIdentifier(trimmed, "minecraft");
            return ValidationResult.warning("gui.validate.block.no_namespace", normalized);
        }
        return ValidationResult.ok();
    }

    public static ValidationResult validateRadius(int radius) {
        if (radius < 1) {
            return ValidationResult.error("gui.validate.radius.min", "1");
        }
        if (radius > 100) {
            return ValidationResult.warning("gui.validate.radius.large_warn", "50");
        }
        return ValidationResult.ok();
    }

    public static ValidationResult validateRadiusString(String radiusStr) {
        if (radiusStr == null || radiusStr.trim().isEmpty()) {
            return ValidationResult.error("gui.validate.radius.empty", "5");
        }
        try {
            int radius = Integer.parseInt(radiusStr.trim());
            return validateRadius(radius);
        } catch (NumberFormatException e) {
            return ValidationResult.error("gui.validate.radius.not_a_number", "5");
        }
    }

    public static FormValidationResult validateForm(String block, String biome, int radius) {
        return new FormValidationResult(validateBlock(block), validateBiome(biome), validateRadius(radius));
    }

    public static class FormValidationResult {
        public final ValidationResult block;
        public final ValidationResult biome;
        public final ValidationResult radius;

        public FormValidationResult(ValidationResult block, ValidationResult biome, ValidationResult radius) {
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

    public static String autocorrectBlock(String blockId) {
        if (!isValidIdentifier(blockId)) {
            return normalizeIdentifier(blockId, "minecraft");
        }
        if (!blockId.contains(":")) {
            return "minecraft:" + blockId.trim();
        }
        return blockId;
    }

    public static String autocorrectBiome(String biomeId) {
        if (!isValidIdentifier(biomeId)) {
            return normalizeIdentifier(biomeId, "minecraft");
        }
        if (!biomeId.contains(":")) {
            return "minecraft:" + biomeId.trim();
        }
        return biomeId;
    }

    public static int autocorrectRadius(int radius) {
        if (radius < 1) return 1;
        if (radius > 100) return 50;
        return radius;
    }
}
