package dev.buildpali.core.platform.fabric.v1_21_1.service.macro;

import dev.buildpali.api.command.syntax.ValueTemplate;
import dev.buildpali.api.msg.InputException;
import dev.buildpali.core.logic.command.syntax.CommandVariables;
import dev.buildpali.core.logic.edit.PlatformBlockInfo;
import dev.buildpali.core.logic.edit.mask.MaskParser;
import dev.buildpali.core.logic.expression.ExpressionParser;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Predicate;
import java.util.function.Supplier;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * 커스텀 인자/플래그 관리 서비스
 * 플레이어가 자주 사용하는 값을 변수로 저장하고 명령어에서 사용할 수 있습니다.
 *
 * 예: /bp custom arguments add blocks stone,dirt,grass_block
 *     /bp edit set $blocks  -> stone,dirt,grass_block 으로 치환
 *
 * <p>In a command: {@code $name} anywhere in a word, {@code $name.2} the second item of a list, {@code $$} a plain
 * {@code $} ({@link ValueTemplate} owns the notation). A name that is no variable is refused. Players' variables and
 * the global ones set by an admin are saved (config/buildpali_args.json) and come back after a restart.
 */
public class ArgsService {
    private static final ArgsService INSTANCE = new ArgsService();
    private static final Logger LOG = LoggerFactory.getLogger("buildpali-command");
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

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
            .put(name, value);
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
        // 1. 플레이어 인자 먼저 확인
        Map<String, String> playerArg = playerArgs.get(playerId);
        if (playerArg != null) {
            String val = playerArg.get(name);
            if (val != null) return val;
        }

        // 2. 활성 통합 프리셋 팩의 patterns / masks 확인 ($이름 공유 네임스페이스)
        var pLookup = presetLookup;
        if (pLookup != null) {
            String presetVal = pLookup.apply(name);
            if (presetVal != null) return presetVal;
        }

        // 3. 전역 인자 확인
        String globalVal = globalArgs.get(name);
        if (globalVal != null) return globalVal;

        // 3. 동적 태그 바인딩 (e.g. $logs, $small_flowers)
        try {
            PlatformBlockInfo info = PlatformBlockInfo.get();
            String tagId = PlatformBlockInfo.namespaced(name);
            if (info.tagExists(tagId)) {
                List<String> blocks = info.tagBlocks(tagId);
                if (!blocks.isEmpty()) return String.join(",", blocks);
            }
            if (info.tagExists("c:" + name)) {
                List<String> blocks = info.tagBlocks("c:" + name);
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
        if (playerArg != null && playerArg.remove(name) != null) {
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
        globalArgs.put(name, value);
        save();
    }

    /**
     * 전역 인자 삭제 (admin)
     */
    public boolean removeGlobalArg(String name) {
        boolean removed = globalArgs.remove(name) != null;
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

    /** The names {@code playerId} can use in a command; an empty id (the console) has the global ones. */
    public ValueTemplate.Scope scope(String playerId) {
        return new PlayerScope(playerId);
    }

    /** The names a player's command line can use ({@code $name}); item n of a comma list is its part {@code .n}. */
    private final class PlayerScope implements ValueTemplate.Scope {
        private final String playerId;

        PlayerScope(String playerId) {
            this.playerId = playerId;
        }

        @Override
        public String value(String name) {
            return getArg(playerId, name);
        }

        @Override
        public String part(String name, String part) {
            if (!part.matches("[0-9]{1,6}")) return null;
            List<String> items = MaskParser.splitTop(getArg(playerId, name), ',', false);
            int n = Integer.parseInt(part);
            return n >= 1 && n <= items.size() ? unweighted(items.get(n - 1)) : null;
        }

        @Override
        public Collection<String> names() {
            return listArgs(playerId).keySet();
        }
    }

    /**
     * 명령어 내 $변수 치환 (기호는 {@link ValueTemplate})
     * 예: "set $blocks" -> "set stone,dirt,grass_block"; "set $blocks.2" -> "set dirt"; "$$" -> "$"
     *
     * @throws InputException naming the variable that does not exist (and a close name), or a place that cannot be read
     */
    public String resolveArgs(String playerId, String command) {
        if (command == null) return null;
        return orBiomeHint(() -> ValueTemplate.fill(command, scope(playerId), ExpressionParser.VALUES));
    }

    /**
     * A whole command line with its {@code $name}s filled, before it is read ({@link CommandVariables}).
     *
     * @param category whether a word is a category of {@code /bp}
     * @throws InputException as {@link #resolveArgs}, or when a value would become more than one word
     */
    public List<String> resolveLine(String playerId, String line, Predicate<String> category,
                                    CommandVariables.NumberPlaces places) {
        return orBiomeHint(() -> CommandVariables.lines(line, category, scope(playerId), ExpressionParser.VALUES, places));
    }

    private static <T> T orBiomeHint(Supplier<T> filling) {
        try {
            return filling.get();
        } catch (ValueTemplate.TemplateException e) {
            // FAWE's $plains: no value of that name, but a biome, which has its own notation here
            String name = e.unknownName();
            if (name == null || !PlatformBlockInfo.installed() || !PlatformBlockInfo.get().biomeExists(PlatformBlockInfo.namespaced(name))) throw e;
            String converted = "biome(" + name + ")";
            throw new InputException("msg.parse.pattern.worldedit_form",
                "Write patterns in BuildPali syntax: " + converted, "converted", converted);
        }
    }

    /** A list item without the {@code weight(n, ...)} around it. */
    private static String unweighted(String item) {
        String s = item.trim();
        if (!s.toLowerCase(Locale.ROOT).startsWith("weight") || !s.endsWith(")")) return s;
        int open = s.indexOf('(');
        if (open < 6 || !s.substring(6, open).trim().isEmpty()) return s;
        List<String> args = MaskParser.splitTop(s.substring(open + 1, s.length() - 1), ',', false);
        return args.size() == 2 ? args.get(1).trim() : s;
    }

    /**
     * 인자 정보
     */
    public ArgInfo getArgInfo(String playerId, String name) {
        Map<String, String> playerArg = playerArgs.get(playerId);
        if (playerArg != null) {
            String val = playerArg.get(name);
            if (val != null) {
                return new ArgInfo(name, val, false);
            }
        }

        String globalVal = globalArgs.get(name);
        if (globalVal != null) {
            return new ArgInfo(name, globalVal, true);
        }

        return null;
    }

    public record ArgInfo(String name, String value, boolean isGlobal) {}
}

