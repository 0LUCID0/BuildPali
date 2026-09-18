package dev.buildpali.gui.platform.fabric.v1_21_1.client.validation;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.autocomplete.BlockAutocomplete;
import net.minecraft.registry.Registries;
import net.minecraft.util.Identifier;

/**
 * Block ID 유효성 검사 및 정규화.
 * 형식: "namespace:name" (예: "minecraft:stone")
 */
public class BlockValidator {

    /**
     * Block ID 유효성 검사.
     * 형식: "namespace:name" 또는 shorthand (자동으로 "minecraft:" 추가)
     */
    public static boolean isValid(String blockId) {
        if (blockId == null || blockId.trim().isEmpty()) {
            return false;
        }

        String trimmed = blockId.trim();

        // 네임스페이스 포함 형식 검사
        if (!trimmed.contains(":")) {
            // Shorthand 형식 검사 (알파벳, 숫자, 언더스코어만 허용)
            return isAlphaNumericUnder(trimmed);
        }

        if (trimmed.startsWith(":") || trimmed.endsWith(":")) {
            return false;
        }

        try {
            // Minecraft Identifier 형식 검사
            Identifier id = Identifier.of(trimmed);
            String namespace = id.getNamespace();
            String path = id.getPath();

            // 네임스페이스와 경로가 비어있지 않고 유효한 문자만 포함
            return !namespace.isEmpty() && !path.isEmpty()
                && isValidNamespace(namespace)
                && isValidPath(path);
        } catch (Exception e) {
            return false;
        }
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
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (!((c >= 'a' && c <= 'z') || (c >= '0' && c <= '9') || c == '_' || c == '-')) {
                return false;
            }
        }
        return true;
    }

    private static boolean isValidPath(String s) {
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (!((c >= 'a' && c <= 'z') || (c >= '0' && c <= '9') || c == '_' || c == '-' || c == '/')) {
                return false;
            }
        }
        return true;
    }

    private static Boolean registryAvailableCache = null;

    private static boolean isRegistryAvailable() {
        if (registryAvailableCache != null) {
            return registryAvailableCache;
        }
        try {
            boolean available = Registries.BLOCK != null && Registries.BLOCK.getIds() != null && !Registries.BLOCK.getIds().isEmpty();
            registryAvailableCache = available;
            return available;
        } catch (Throwable t) {
            registryAvailableCache = false;
            return false;
        }
    }

    /**
     * Block ID 정규화.
     * "stone" -> "minecraft:stone"
     * "andesite_casing" -> "create:andesite_casing" (모드 블록 탐색)
     * "custom:oak_log" -> "custom:oak_log" (그대로 유지)
     */
    public static String normalize(String blockId) {
        if (blockId == null || blockId.trim().isEmpty()) {
            return "minecraft:stone"; // 기본값
        }

        String trimmed = blockId.trim();

        // 이미 네임스페이스 포함
        if (trimmed.contains(":")) {
            return trimmed;
        }

        if (isRegistryAvailable()) {
            try {
                // 1. 바닐라 레지스트리 확인 (minecraft:name)
                Identifier mcId = Identifier.tryParse("minecraft:" + trimmed);
                if (mcId != null && Registries.BLOCK.containsId(mcId)) {
                    return mcId.toString();
                }

                // 2. 모드 블록 탐색 (경로 일치하는 첫 번째 모드 블록)
                for (Identifier id : Registries.BLOCK.getIds()) {
                    if (id.getPath().equalsIgnoreCase(trimmed)) {
                        return id.toString();
                    }
                }
            } catch (Throwable ignored) {
            }
        }

        // 3. 레지스트리에 없거나 사용 불가하면 기본 minecraft: 접두사 부여
        return "minecraft:" + trimmed;
    }

    /**
     * Block short name 추출 (표시용).
     * "minecraft:stone" -> "stone"
     */
    public static String shortName(String blockId) {
        if (blockId == null) {
            return "?";
        }
        int idx = blockId.indexOf(':');
        return idx >= 0 ? blockId.substring(idx + 1) : blockId;
    }

    /**
     * Block namespace 추출.
     * "minecraft:stone" -> "minecraft"
     */
    public static String namespace(String blockId) {
        if (blockId == null) {
            return "minecraft";
        }
        int idx = blockId.indexOf(':');
        return idx >= 0 ? blockId.substring(0, idx) : "minecraft";
    }

    /**
     * 사용자 입력에서 제안 생성.
     * 예: "gra" -> ["minecraft:grass_block", "minecraft:gravel", ...]
     */
    public static String[] getSuggestions(String partial) {
        return BlockAutocomplete.suggest(partial);
    }

    private static final java.util.regex.Pattern PROPERTY_PAIR_PATTERN =
            java.util.regex.Pattern.compile("^[a-z_]+=.+$");
    private static final java.util.regex.Pattern COMMA_PATTERN =
            java.util.regex.Pattern.compile(",");

    /**
     * Block properties 유효성 검사 (향후 확장용).
     * 예: "powered=true,facing=north"
     */
    public static boolean isValidProperties(String properties) {
        if (properties == null || properties.isEmpty()) {
            return true; // properties는 선택사항
        }

        // 기본 형식 검사 (key=value,key2=value2)
        String[] pairs = COMMA_PATTERN.split(properties);
        for (String pair : pairs) {
            if (!PROPERTY_PAIR_PATTERN.matcher(pair).matches()) {
                return false;
            }
        }
        return true;
    }
}
