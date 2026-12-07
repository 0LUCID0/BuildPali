package dev.buildpali.core.platform.fabric.v1_21_1.service.macro;

import dev.buildpali.core.logic.edit.PlatformBlockInfo;
import dev.buildpali.core.logic.edit.mask.MaskFunctions;
import dev.buildpali.core.logic.edit.mask.MaskParser;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Random;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * 커스텀 인자/플래그 관리 서비스
 * 플레이어가 자주 사용하는 값을 변수로 저장하고 명령어에서 사용할 수 있습니다.
 *
 * 예: /bp args add blocks stone,dirt,grass_block
 *     /bp edit set $blocks  -> stone,dirt,grass_block 으로 치환
 *
 * <p>In a command: {@code $name} anywhere in a word ({@code 50%$stone,$dirt}), {@code $name[2]} the second item of a
 * list, {@code $name?} one item at random (by the list's weights), {@code $$} a plain {@code $}. A name that is no
 * variable stays as written and is reported ({@link Resolved#unknown}). Players' variables and the global ones set by
 * an admin are saved (config/buildpali_args.json) and come back after a restart.
 */
public class ArgsService {
    private static final ArgsService INSTANCE = new ArgsService();
    private static final Logger LOG = LoggerFactory.getLogger("buildpali-command");
    /** $$, or $name with an optional [n] or ?; a name may be a tag (c:ores, minecraft:mineable/axe). */
    private static final Pattern VAR = Pattern.compile(
        "\\$\\$|\\$([A-Za-z_][A-Za-z0-9_]*(?::[A-Za-z0-9_/.]+)?)(\\[(\\d+)\\]|\\?)?");
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final Random RANDOM = new Random();

    /** Where the variables are saved; null until the server sets it (then nothing is saved). */
    private Path file;
    /** The built-in globals, to save only what an admin changed. */
    private final Map<String, String> builtIn = new LinkedHashMap<>();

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
        globalArgs.put("terrain", "weight(50,grass_block),weight(30,dirt),weight(15,stone),weight(5,gravel)");
        globalArgs.put("cave", "weight(80,air),weight(15,stone),weight(5,dirt)");
        globalArgs.put("forest_floor", "weight(60,grass_block),weight(25,podzol),weight(10,coarse_dirt),weight(5,moss_block)");

        // 플래그 예시
        globalArgs.put("hollow", "-h");
        globalArgs.put("noair", "-a");
        globalArgs.put("entities", "-e");
        globalArgs.put("biomes", "-b");
        globalArgs.put("nosource", "-s");
        globalArgs.put("noorigin", "-o");
        builtIn.putAll(globalArgs);
    }

    /** What the save file holds: players' variables, the globals set or changed, the built-in ones removed. */
    private static final class Saved {
        Map<String, Map<String, String>> players = new LinkedHashMap<>();
        Map<String, String> global = new LinkedHashMap<>();
        List<String> removedBuiltIn = new ArrayList<>();
    }

    /** Loads the saved variables from {@code path} and saves there from now on. */
    public synchronized void load(Path path) {
        this.file = path;
        if (path == null || !Files.exists(path)) return;
        try (var reader = Files.newBufferedReader(path, StandardCharsets.UTF_8)) {
            Saved saved = GSON.fromJson(reader, Saved.class);
            if (saved == null) return;
            if (saved.players != null) {
                for (var e : saved.players.entrySet()) {
                    if (e.getValue() != null) playerArgs.computeIfAbsent(e.getKey(), k -> new ConcurrentHashMap<>()).putAll(e.getValue());
                }
            }
            if (saved.global != null) globalArgs.putAll(saved.global);
            if (saved.removedBuiltIn != null) saved.removedBuiltIn.forEach(globalArgs::remove);
            LOG.debug("Loaded variables from {}: {} players, {} globals", path, playerArgs.size(), globalArgs.size());
        } catch (Exception e) {
            LOG.warn("Could not read the variables from {}; starting with the built-in ones", path, e);
        }
    }

    private synchronized void save() {
        if (file == null) return;
        Saved saved = new Saved();
        for (var e : playerArgs.entrySet()) if (!e.getValue().isEmpty()) saved.players.put(e.getKey(), new TreeMap<>(e.getValue()));
        for (var e : globalArgs.entrySet()) {
            if (!e.getValue().equals(builtIn.get(e.getKey()))) saved.global.put(e.getKey(), e.getValue());
        }
        for (String k : builtIn.keySet()) if (!globalArgs.containsKey(k)) saved.removedBuiltIn.add(k);
        try {
            Files.createDirectories(file.getParent());
            Path tmp = file.resolveSibling(file.getFileName() + ".tmp");
            Files.writeString(tmp, GSON.toJson(saved), StandardCharsets.UTF_8);
            Files.move(tmp, file, StandardCopyOption.REPLACE_EXISTING);
        } catch (Exception e) {
            LOG.warn("Could not save the variables to {}", file, e);
        }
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
        save();
    }

    private static volatile java.util.function.Function<String, String> presetLookup;
    private static volatile java.util.function.Supplier<Map<String, String>> presetListSupplier;

    public static void setPresetLookup(java.util.function.Function<String, String> lookup) {
        presetLookup = lookup;
    }

    public static void setPresetListSupplier(java.util.function.Supplier<Map<String, String>> supplier) {
        presetListSupplier = supplier;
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

        // 2. 활성 통합 프리셋 팩의 patterns / masks 확인 ($이름 공유 네임스페이스)
        var pLookup = presetLookup;
        if (pLookup != null) {
            String presetVal = pLookup.apply(nameLower);
            if (presetVal != null) return presetVal;
        }

        // 3. 전역 인자 확인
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
        if (playerArg != null && playerArg.remove(name.toLowerCase(Locale.ROOT)) != null) {
            save();
            return true;
        }
        return false;
    }

    /**
     * 플레이어 인자 목록
     */
    public Map<String, String> listArgs(String playerId) {
        Map<String, String> result = new LinkedHashMap<>();

        // 전역 인자 먼저 (프리셋/플레이어 인자가 우선)
        result.putAll(globalArgs);

        var ps = presetListSupplier;
        if (ps != null) {
            Map<String, String> pMap = ps.get();
            if (pMap != null) result.putAll(pMap);
        }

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
        save();
    }

    /**
     * 전역 인자 삭제 (admin)
     */
    public boolean removeGlobalArg(String name) {
        boolean removed = globalArgs.remove(name.toLowerCase(Locale.ROOT)) != null;
        if (removed) save();
        return removed;
    }

    /**
     * 플레이어 인자 전체 삭제
     */
    public int clearArgs(String playerId) {
        Map<String, String> playerArg = playerArgs.remove(playerId);
        if (playerArg != null) save();
        return playerArg != null ? playerArg.size() : 0;
    }

    /** A command with its variables replaced, and the names that were no variable (left as written). */
    public record Resolved(String command, List<String> unknown) {}

    /**
     * 명령어 내 $변수 치환
     * 예: "set $blocks" -> "set stone,dirt,grass_block"; "set 50%$stone,$dirt" too; "$$" -> "$"
     */
    public String resolveArgs(String playerId, String command) {
        return resolve(playerId, command).command();
    }

    /** {@link #resolveArgs}, with the names that matched no variable. */
    public Resolved resolve(String playerId, String command) {
        if (command == null || command.indexOf('$') < 0) return new Resolved(command, List.of());
        List<String> unknown = new ArrayList<>();
        var m = VAR.matcher(command);
        StringBuilder sb = new StringBuilder();
        while (m.find()) {
            String rep;
            if (m.group().equals("$$")) {
                rep = "$";
            } else {
                String value = getArg(playerId, m.group(1));
                if (value == null) {
                    unknown.add("$" + m.group(1));
                    rep = m.group();
                } else {
                    rep = pick(value, m.group(2), m.group(3));
                    if (rep == null) {
                        unknown.add(m.group());   // [n] past the list's end
                        rep = m.group();
                    }
                }
            }
            m.appendReplacement(sb, Matcher.quoteReplacement(rep));
        }
        m.appendTail(sb);
        return new Resolved(sb.toString(), unknown);
    }

    /**
     * The value, or one item of it: {@code [n]} the n-th (from 1) of its comma list, its weight dropped; {@code ?} one
     * at random by the weights ("50%grass_block,30%dirt"). null when n is past the end.
     */
    static String pick(String value, String selector, String index) {
        if (selector == null) return value;
        String[] items = MaskParser.splitTop(value, ',', false).toArray(new String[0]);
        if (index != null) {
            int n = Integer.parseInt(index);
            return n >= 1 && n <= items.length ? unweighted(items[n - 1]) : null;
        }
        double total = 0;
        double[] w = new double[items.length];
        for (int i = 0; i < items.length; i++) {
            w[i] = weight(items[i]);
            total += w[i];
        }
        double r = RANDOM.nextDouble() * total;
        for (int i = 0; i < items.length; i++) {
            r -= w[i];
            if (r < 0) return unweighted(items[i]);
        }
        return unweighted(items[items.length - 1]);
    }

    /** Extracts {@code [ratioText, innerPattern]} from {@code weight(n, pattern)}, or null. */
    private static String[] parseNativeWeight(String trimmed) {
        String lower = trimmed.toLowerCase(Locale.ROOT);
        if (!lower.startsWith("weight") || !trimmed.endsWith(")")) return null;
        int open = trimmed.indexOf('(');
        if (open < 6 || !trimmed.substring(6, open).trim().isEmpty()) return null;
        List<String> args = MaskParser.splitTop(trimmed.substring(open + 1, trimmed.length() - 1), ',', false);
        if (args.size() != 2) return null;
        return new String[]{args.get(0).trim(), args.get(1).trim()};
    }

    private static double weight(String item) {
        String trimmed = item.trim();
        String[] nw = parseNativeWeight(trimmed);
        if (nw != null) {
            try {
                return MaskFunctions.num(nw[0], MaskFunctions.Quantity.FRACTION, trimmed);
            } catch (RuntimeException ignored) {}
        }
        int pct = trimmed.indexOf('%');
        if (pct > 0) {
            try {
                return Double.parseDouble(trimmed.substring(0, pct).trim());
            } catch (NumberFormatException ignored) {}
        }
        int colon = trailingRatioColon(trimmed);
        if (colon > 0) {
            try {
                return Double.parseDouble(trimmed.substring(colon + 1).trim());
            } catch (NumberFormatException ignored) {}
        }
        return 1;
    }

    private static String unweighted(String item) {
        String s = item.trim();
        String[] nw = parseNativeWeight(s);
        if (nw != null) {
            try {
                MaskFunctions.num(nw[0], MaskFunctions.Quantity.FRACTION, s);
                return nw[1];
            } catch (RuntimeException ignored) {}
        }
        int pct = s.indexOf('%');
        if (pct > 0) {
            try {
                Double.parseDouble(s.substring(0, pct).trim());
                return s.substring(pct + 1).trim();
            } catch (NumberFormatException ignored) {}
        }
        int colon = trailingRatioColon(s);
        if (colon > 0) {
            try {
                Double.parseDouble(s.substring(colon + 1).trim());
                return s.substring(0, colon).trim();
            } catch (NumberFormatException ignored) {}
        }
        return s;
    }

    private static int trailingRatioColon(String item) {
        int depth = 0;
        int lastColon = -1;
        for (int i = 0; i < item.length(); i++) {
            char c = item.charAt(i);
            if (c == '[' || c == '{') depth++;
            else if ((c == ']' || c == '}') && depth > 0) depth--;
            else if (c == ':' && depth == 0) lastColon = i;
        }
        if (lastColon <= 0 || lastColon >= item.length() - 1) return -1;
        String suffix = item.substring(lastColon + 1).trim();
        return suffix.matches("\\d+(?:\\.\\d+)?") ? lastColon : -1;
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

