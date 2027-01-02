package dev.buildpali.core.platform.fabric.v1_21_1.command;

import static org.junit.jupiter.api.Assertions.fail;

import dev.buildpali.api.edit.pattern.Pattern;
import dev.buildpali.api.edit.pattern.PatternContext;
import dev.buildpali.api.world.Block;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.api.world.impl.SimpleBlock;
import dev.buildpali.core.logic.edit.PlatformBlockInfo;
import dev.buildpali.core.logic.edit.PlayerEditState;
import dev.buildpali.core.logic.edit.mask.Mask;
import dev.buildpali.core.logic.edit.mask.MaskParser;
import dev.buildpali.core.logic.edit.mask.WorldAwareMask;
import dev.buildpali.core.logic.edit.pattern.PatternParser;
import dev.buildpali.core.logic.edit.pattern.SessionPatternContext;
import java.io.IOException;
import java.lang.reflect.Proxy;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

/**
 * Computes what the docs site's pattern and mask previews show with the real patterns and masks and checks
 * docs/assets/grammar-preview.json holds it, so the pages cannot show what the mod would not do.
 */
class GrammarPreviewTest {

    private static final String PLAYER = "11111111-2222-3333-4444-888888888888";
    private static final int WIDTH = 24, HEIGHT = 12;
    private static final long SEED = 42;
    /** The blocks for the slots {0} to {2}. Each set has its own walls: a random pick also depends on the names. */
    private static final List<List<String>> SETS = List.of(List.of("deepslate", "stone", "calcite"),
        List.of("spruce_planks", "oak_planks", "birch_planks"), List.of("red_terracotta", "orange_terracotta", "yellow_terracotta"));

    /** The ground the masks look at, a cut through hills, a cave, a tree and a pond; the same at every z. */
    private static final List<String> GROUND = List.of(
        "........................",
        "......FFF...............",
        ".....FFFFF..............",
        ".....FFLFF..............",
        ".GG....L................",
        "GDDGG..L..............GG",
        "DDSDDGGGGG..........GGDD",
        "DSSSDDDDDDGG......GGDDDD",
        "SSSSSSDDDDDDAWWWWADDDDSS",
        "SSCCSSSSSDDDAAWWAASSSSSS",
        "SSSCSS....SSSAAAASSCCSSS",
        "SSSSSS...SSSSSSSSSSSSSSS");
    private static final Map<Character, String> GROUND_BLOCKS = new LinkedHashMap<>();
    static {
        GROUND_BLOCKS.put('.', "air");
        GROUND_BLOCKS.put('G', "grass_block");
        GROUND_BLOCKS.put('D', "dirt");
        GROUND_BLOCKS.put('S', "stone");
        GROUND_BLOCKS.put('C', "coal_ore");
        GROUND_BLOCKS.put('W', "water");
        GROUND_BLOCKS.put('A', "sand");
        GROUND_BLOCKS.put('L', "oak_log");
        GROUND_BLOCKS.put('F', "oak_leaves");
    }

    /** A pattern or mask with its choices: each {@code {name}} of the text takes every value of that option. */
    private record Kind(String id, String text, Map<String, List<String>> options) {}

    private static List<Kind> patterns() {
        List<String> sizes = List.of("2", "3", "4", "5", "6", "7", "8");
        return List.of(
            new Kind("single", "{0}", Map.of()),
            new Kind("several", "{0},{1},{2}", Map.of()),
            new Kind("weight", "weight({n},{0}),{1}", Map.of("n", List.of("1", "2", "3", "4", "5", "6", "7", "8", "9"))),
            new Kind("alternate", "{shape}", Map.of("shape", List.of("cycle({0},{2})", "cycle({0},{1},{2})",
                "noaxis(z,cycle2d({0},{2},x=2))", "cycle2d({0},{2},x=3,z=3)"))),
            new Kind("gradient", "gradient({axis},{0},{1},{2},dither={dither})", options(
                "axis", List.of("y", "x"), "dither", List.of("none", "blue", "bayer"))),
            new Kind("noise", "noise({type},{0},{1},{2},size={size})", options(
                "type", List.of("simplex", "perlin", "ridged", "voronoi"), "size", List.of("3", "4", "6", "8", "12"))),
            new Kind("spaced", "spaced2d({n},{2})", Map.of("n", sizes)));
    }

    private static List<Kind> masks() {
        return List.of(
            new Kind("single", "{block}", Map.of("block", List.of("stone", "dirt", "grass_block", "water", "oak_log"))),
            new Kind("several", "{blocks}", Map.of("blocks", List.of("stone|dirt", "sand|water", "oak_log|oak_leaves"))),
            new Kind("not", "!{block}", Map.of("block", List.of("air", "stone", "water"))),
            new Kind("both", "{block}&surface()", Map.of("block", List.of("stone", "dirt", "sand"))),
            new Kind("function", "{f}()", Map.of("f", List.of("surface", "wall", "underground", "solid", "liquid", "ores", "leaves"))),
            new Kind("height", "y({from}..)", Map.of("from", List.of("1", "2", "3", "4", "5", "6", "7", "8", "9", "10"))),
            new Kind("neighbour", "{f}({block})", options("f", List.of("above", "below", "touching"),
                "block", List.of("grass_block", "water", "stone"))),
            new Kind("near", "near({block},{n})", options("block", List.of("water", "oak_log"),
                "n", List.of("1", "2", "3", "4", "5", "6"))),
            new Kind("chance", "chance({p})", Map.of("p", List.of("0.1", "0.2", "0.3", "0.4", "0.5", "0.6", "0.7", "0.8", "0.9"))));
    }

    private static Map<String, List<String>> options(String a, List<String> forA, String b, List<String> forB) {
        Map<String, List<String>> both = new LinkedHashMap<>();
        both.put(a, forA);
        both.put(b, forB);
        return both;
    }

    @AfterEach
    void unbind() {
        PlayerEditState.bindSelection(PLAYER, null, null);
        PlatformBlockInfo.install(null);
    }

    @Test
    void thePagesShowWhatTheModDoes() throws IOException {
        PlayerEditState.bindSelection(PLAYER, BlockPos3i.of(0, 0, 0), BlockPos3i.of(WIDTH - 1, HEIGHT - 1, 0));
        PlatformBlockInfo real = PlatformBlockInfo.get();
        PlatformBlockInfo.install((PlatformBlockInfo) Proxy.newProxyInstance(getClass().getClassLoader(),
            new Class<?>[]{PlatformBlockInfo.class}, (self, method, args) ->
                "isSolid".equals(method.getName()) ? (Object) !List.of("minecraft:air", "minecraft:water").contains(args[0])
                    : method.invoke(real, args)));
        String json = "{\n  \"width\": " + WIDTH + ",\n  \"height\": " + HEIGHT + ",\n  \"seed\": " + SEED
            + ",\n  \"pattern\": {\n    \"sets\": " + list(SETS, GrammarPreviewTest::words)
            + ",\n    \"kinds\": " + kinds(patterns(), text -> words(SETS.stream().map(b -> wall(text, b)).toList()))
            + "\n  },\n  \"mask\": {\n    \"ground\": \"" + String.join("", GROUND) + "\",\n    \"blocks\": {"
            + String.join(", ", GROUND_BLOCKS.entrySet().stream().map(e -> "\"" + e.getKey() + "\": \"" + e.getValue() + "\"").toList())
            + "},\n    \"kinds\": " + kinds(masks(), text -> "\"" + matches(text) + "\"") + "\n  }\n}\n";

        Path root = root();
        Path page = root.resolve("docs/assets/grammar-preview.json");
        if (Files.exists(page) && Files.readString(page, StandardCharsets.UTF_8).replace("\r", "").equals(json)) return;
        Path fresh = root.resolve("core/mod-fabric-1_21_1/build/grammar-preview.json");
        Files.createDirectories(fresh.getParent());
        Files.writeString(fresh, json, StandardCharsets.UTF_8);
        fail("the patterns or masks do something else than the docs pages show: copy " + fresh + " over " + page);
    }

    private static <T> String list(List<T> items, Function<T, String> json) {
        return "[" + String.join(", ", items.stream().map(json).toList()) + "]";
    }

    private static String words(List<String> words) {
        return list(words, w -> "\"" + w + "\"");
    }

    /** Each kind with its options and, for every text they can make, what {@code cells} computes from it. */
    private static String kinds(List<Kind> kinds, Function<String, String> cells) {
        List<String> out = new ArrayList<>();
        for (Kind kind : kinds) {
            out.add("      {\n        \"id\": \"" + kind.id + "\",\n        \"text\": \"" + kind.text + "\",\n        \"options\": {"
                + String.join(", ", kind.options.entrySet().stream().map(o -> "\"" + o.getKey() + "\": " + words(o.getValue())).toList())
                + "},\n        \"cells\": {\n"
                + String.join(",\n", texts(kind).stream().map(t -> "          \"" + t + "\": " + cells.apply(t)).toList())
                + "\n        }\n      }");
        }
        return "[\n" + String.join(",\n", out) + "\n    ]";
    }

    /** Every text the options can make, the first option changing slowest. */
    private static List<String> texts(Kind kind) {
        List<String> texts = List.of(kind.text);
        for (Map.Entry<String, List<String>> option : kind.options.entrySet()) {
            List<String> longer = new ArrayList<>();
            for (String text : texts) for (String value : option.getValue()) longer.add(text.replace("{" + option.getKey() + "}", value));
            texts = longer;
        }
        return texts;
    }

    /** The slot each cell of the wall at z 0 takes, row by row from the top (spaced2d and cycle: of the floor at y 0, seen from above); a dot where the block that was there stays. */
    private static String wall(String text, List<String> blocks) {
        for (int i = 0; i < blocks.size(); i++) text = text.replace("{" + i + "}", blocks.get(i));
        Pattern pattern = PatternParser.parse(text, name -> new SimpleBlock("minecraft:" + name));
        boolean floor = text.startsWith("spaced2d") || text.contains("cycle");
        PatternContext context = SessionPatternContext.of(null, PLAYER, SEED);
        Block before = new SimpleBlock("minecraft:bedrock");
        StringBuilder cells = new StringBuilder();
        for (int y = HEIGHT - 1; y >= 0; y--) {
            for (int x = 0; x < WIDTH; x++) {
                Block block = pattern.apply(context, floor ? BlockPos3i.of(x, 0, HEIGHT - 1 - y) : BlockPos3i.of(x, y, 0), before);
                int slot = block == null ? -1 : blocks.indexOf(block.getId().replace("minecraft:", ""));
                cells.append(slot < 0 ? "." : String.valueOf(slot));
            }
        }
        return cells.toString();
    }

    /** 1 for each cell of the ground the mask matches, 0 for the others, row by row from the top. */
    private static String matches(String text) {
        WorldAwareMask.WorldAccessor world = new WorldAwareMask.WorldAccessor() {
            @Override
            public String getBlockAt(BlockPos3i pos) {
                // past the edges the ground goes on as it ends there; above it is air
                int x = Math.max(0, Math.min(WIDTH - 1, pos.getX())), y = Math.max(0, pos.getY());
                return "minecraft:" + (y >= HEIGHT ? "air" : GROUND_BLOCKS.get(GROUND.get(HEIGHT - 1 - y).charAt(x)));
            }

            @Override
            public long seed() {
                return SEED;
            }
        };
        Mask mask = WorldAwareMask.bindIfAware(MaskParser.parse(text), world);
        StringBuilder cells = new StringBuilder();
        for (int y = HEIGHT - 1; y >= 0; y--) {
            for (int x = 0; x < WIDTH; x++) {
                BlockPos3i pos = BlockPos3i.of(x, y, 0);
                cells.append(mask.test(pos, world.getBlockAt(pos)) ? '1' : '0');
            }
        }
        return cells.toString();
    }

    private static Path root() {
        for (Path p = Path.of("").toAbsolutePath(); p != null; p = p.getParent()) {
            if (Files.exists(p.resolve("docs/spec/command-tree.txt"))) return p;
        }
        throw new IllegalStateException("repository root not found above " + Path.of("").toAbsolutePath());
    }
}
