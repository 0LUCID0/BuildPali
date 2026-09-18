package dev.buildpali.gui.platform.fabric.v1_21_1.client.validation;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.autocomplete.BiomeAutocomplete;
import net.minecraft.client.MinecraftClient;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.util.Identifier;

/**
 * Biome namespace 유효성 검사 및 정규화.
 * 형식: "namespace:name" (예: "minecraft:plains")
 */
public class BiomeValidator {

    /**
     * Biome ID 유효성 검사.
     * 형식: "namespace:name" 또는 shorthand (자동으로 "minecraft:" 추가)
     */
    public static boolean isValid(String biomeId) {
        if (biomeId == null || biomeId.trim().isEmpty()) {
            return false;
        }

        String trimmed = biomeId.trim();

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

    /**
     * Biome ID 정규화.
     * "plains" -> "minecraft:plains"
     * "origin_valley" -> "bop:origin_valley" (모드 바이옴 탐색)
     * "custom:forest" -> "custom:forest" (그대로 유지)
     */
    public static String normalize(String biomeId) {
        if (biomeId == null || biomeId.trim().isEmpty()) {
            return "minecraft:plains"; // 기본값
        }

        String trimmed = biomeId.trim();

        // 이미 네임스페이스 포함
        if (trimmed.contains(":")) {
            return trimmed;
        }

        // 1. 클라이언트 레지스트리 매니저에서 바닐라 / 모드 바이옴 확인
        try {
            MinecraftClient client = MinecraftClient.getInstance();
            if (client != null && client.world != null) {
                var registry = client.world.getRegistryManager().get(RegistryKeys.BIOME);
                Identifier mcId = Identifier.tryParse("minecraft:" + trimmed);
                if (mcId != null && registry.containsId(mcId)) {
                    return mcId.toString();
                }
                for (Identifier id : registry.getIds()) {
                    if (id.getPath().equalsIgnoreCase(trimmed)) {
                        return id.toString();
                    }
                }
            }
        } catch (Throwable ignored) {
        }

        // 2. 레지스트리 조회가 불가능하거나 없으면 기본 minecraft: 접두사 부여
        return "minecraft:" + trimmed;
    }

    /**
     * Biome short name 추출 (표시용).
     * "minecraft:plains" -> "plains"
     */
    public static String shortName(String biomeId) {
        if (biomeId == null) {
            return "?";
        }
        int idx = biomeId.indexOf(':');
        return idx >= 0 ? biomeId.substring(idx + 1) : biomeId;
    }

    /**
     * Biome namespace 추출.
     * "minecraft:plains" -> "minecraft"
     */
    public static String namespace(String biomeId) {
        if (biomeId == null) {
            return "minecraft";
        }
        int idx = biomeId.indexOf(':');
        return idx >= 0 ? biomeId.substring(0, idx) : "minecraft";
    }

    /**
     * 사용자 입력에서 제안 생성.
     * 예: "for" -> ["minecraft:forest", "minecraft:flower_forest"]
     */
    public static String[] getSuggestions(String partial) {
        return BiomeAutocomplete.suggest(partial);
    }
}
