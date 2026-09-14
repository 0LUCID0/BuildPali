package dev.buildpali.core.platform.fabric.v1_21_1.service;

import dev.buildpali.core.logic.edit.PlatformBlockInfo;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 커스텀 인자/플래그 관리 서비스
 * 플레이어가 자주 사용하는 값을 변수로 저장하고 명령어에서 사용할 수 있습니다.
 *
 * 예: /bp args add blocks stone,dirt,grass_block
 *     /bp edit set $blocks  -> stone,dirt,grass_block 으로 치환
 */
public class ArgsService {
    private static final ArgsService INSTANCE = new ArgsService();
    private static final java.util.regex.Pattern WHITESPACE_PATTERN = java.util.regex.Pattern.compile("\\s+");

    // playerId -> argName -> value
    private final Map<String, Map<String, String>> playerArgs = new ConcurrentHashMap<>();

    // 전역 인자 (모든 플레이어 사용 가능)
    private final Map<String, String> globalArgs = new ConcurrentHashMap<>();

    private ArgsService() {
        // 기본 전역 인자 - 블록
        globalArgs.put("air", "minecraft:air");
        globalArgs.put("stone", "minecraft:stone");
        globalArgs.put("dirt", "minecraft:dirt");
        globalArgs.put("glass", "minecraft:glass");
        globalArgs.put("wool", "minecraft:white_wool");
        globalArgs.put("concrete", "minecraft:white_concrete");

        // WorldEdit 스타일 patterns
        globalArgs.put("rainbow", "red_wool,orange_wool,yellow_wool,lime_wool,light_blue_wool,blue_wool,purple_wool");
        globalArgs.put("ores", "coal_ore,iron_ore,gold_ore,diamond_ore,emerald_ore,lapis_ore,redstone_ore,copper_ore");
        globalArgs.put("logs", "oak_log,spruce_log,birch_log,jungle_log,acacia_log,dark_oak_log,mangrove_log,cherry_log");
        globalArgs.put("leaves", "oak_leaves,spruce_leaves,birch_leaves,jungle_leaves,acacia_leaves,dark_oak_leaves");
        globalArgs.put("planks", "oak_planks,spruce_planks,birch_planks,jungle_planks,acacia_planks,dark_oak_planks");
        globalArgs.put("stones", "stone,granite,diorite,andesite,deepslate,tuff,calcite");
        globalArgs.put("sands", "sand,red_sand,gravel,soul_sand");
        globalArgs.put("terracotta", "terracotta,white_terracotta,orange_terracotta,magenta_terracotta,light_blue_terracotta,yellow_terracotta,lime_terracotta,pink_terracotta,gray_terracotta,light_gray_terracotta,cyan_terracotta,purple_terracotta,blue_terracotta,brown_terracotta,green_terracotta,red_terracotta,black_terracotta");
        globalArgs.put("glazed", "white_glazed_terracotta,orange_glazed_terracotta,magenta_glazed_terracotta,light_blue_glazed_terracotta,yellow_glazed_terracotta,lime_glazed_terracotta,pink_glazed_terracotta,gray_glazed_terracotta,light_gray_glazed_terracotta,cyan_glazed_terracotta,purple_glazed_terracotta,blue_glazed_terracotta,brown_glazed_terracotta,green_glazed_terracotta,red_glazed_terracotta,black_glazed_terracotta");

        // 비율 패턴 예시
        globalArgs.put("terrain", "50%grass_block,30%dirt,15%stone,5%gravel");
        globalArgs.put("cave", "80%air,15%stone,5%dirt");
        globalArgs.put("forest_floor", "60%grass_block,25%podzol,10%coarse_dirt,5%moss_block");

        // 플래그 예시
        globalArgs.put("hollow", "-h");
        globalArgs.put("noair", "-a");
        globalArgs.put("entities", "-e");
        globalArgs.put("biomes", "-b");
        globalArgs.put("nosource", "-s");
        globalArgs.put("noorigin", "-o");
    }

    public static ArgsService getInstance() {
        return INSTANCE;
    }

    /**
     * 인자 추가/수정
     */
    public void setArg(String playerId, String name, String value) {
        playerArgs.computeIfAbsent(playerId, k -> new ConcurrentHashMap<>())
            .put(name.toLowerCase(Locale.ROOT), value);
    }

    /**
     * 인자 가져오기
     */
    public String getArg(String playerId, String name) {
        String nameLower = name.toLowerCase(Locale.ROOT);

        // 1. 플레이어 인자 먼저 확인
        Map<String, String> playerArg = playerArgs.get(playerId);
        if (playerArg != null) {
            String val = playerArg.get(nameLower);
            if (val != null) return val;
        }

        // 2. 전역 인자 확인
        String globalVal = globalArgs.get(nameLower);
        if (globalVal != null) return globalVal;

        // 3. 동적 태그 바인딩 (e.g. $c:ores, $minecraft:logs, $small_flowers)
        try {
            PlatformBlockInfo info = PlatformBlockInfo.get();
            String tagId = PlatformBlockInfo.namespaced(nameLower);
            if (info.tagExists(tagId)) {
                List<String> blocks = info.tagBlocks(tagId);
                if (!blocks.isEmpty()) return String.join(",", blocks);
            }
            if (info.tagExists("c:" + nameLower)) {
                List<String> blocks = info.tagBlocks("c:" + nameLower);
                if (!blocks.isEmpty()) return String.join(",", blocks);
            }
        } catch (Exception ignored) {}

        return null;
    }

    /**
     * 인자 삭제
     */
    public boolean removeArg(String playerId, String name) {
        Map<String, String> playerArg = playerArgs.get(playerId);
        if (playerArg != null) {
            return playerArg.remove(name.toLowerCase(Locale.ROOT)) != null;
        }
        return false;
    }

    /**
     * 플레이어 인자 목록
     */
    public Map<String, String> listArgs(String playerId) {
        Map<String, String> result = new LinkedHashMap<>();

        // 전역 인자 먼저 (덮어쓰기 가능)
        result.putAll(globalArgs);

        // 플레이어 인자
        Map<String, String> playerArg = playerArgs.get(playerId);
        if (playerArg != null) {
            result.putAll(playerArg);
        }

        return result;
    }

    /**
     * 플레이어 인자만 목록
     */
    public Map<String, String> listPlayerArgs(String playerId) {
        Map<String, String> playerArg = playerArgs.get(playerId);
        return playerArg != null ? new LinkedHashMap<>(playerArg) : new LinkedHashMap<>();
    }

    /**
     * 전역 인자 목록
     */
    public Map<String, String> listGlobalArgs() {
        return new LinkedHashMap<>(globalArgs);
    }

    /**
     * 전역 인자 추가 (admin)
     */
    public void setGlobalArg(String name, String value) {
        globalArgs.put(name.toLowerCase(Locale.ROOT), value);
    }

    /**
     * 전역 인자 삭제 (admin)
     */
    public boolean removeGlobalArg(String name) {
        return globalArgs.remove(name.toLowerCase(Locale.ROOT)) != null;
    }

    /**
     * 플레이어 인자 전체 삭제
     */
    public int clearArgs(String playerId) {
        Map<String, String> playerArg = playerArgs.remove(playerId);
        return playerArg != null ? playerArg.size() : 0;
    }

    /**
     * 명령어 내 $변수 치환
     * 예: "set $blocks" -> "set stone,dirt,grass_block"
     */
    public String resolveArgs(String playerId, String command) {
        if (!command.contains("$")) {
            return command;
        }

        StringBuilder result = new StringBuilder();
        String[] parts = WHITESPACE_PATTERN.split(command);

        for (int i = 0; i < parts.length; i++) {
            if (i > 0) result.append(" ");

            String part = parts[i];
            if (part.startsWith("$")) {
                String argName = part.substring(1);
                String value = getArg(playerId, argName);
                result.append(value != null ? value : part);
            } else {
                result.append(part);
            }
        }

        return result.toString();
    }

    /**
     * 인자 정보
     */
    public ArgInfo getArgInfo(String playerId, String name) {
        String nameLower = name.toLowerCase(Locale.ROOT);

        Map<String, String> playerArg = playerArgs.get(playerId);
        if (playerArg != null) {
            String val = playerArg.get(nameLower);
            if (val != null) {
                return new ArgInfo(name, val, false);
            }
        }

        String globalVal = globalArgs.get(nameLower);
        if (globalVal != null) {
            return new ArgInfo(name, globalVal, true);
        }

        return null;
    }

    public record ArgInfo(String name, String value, boolean isGlobal) {}
}

