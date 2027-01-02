package dev.buildpali.core.platform.fabric.v1_21_1.command.categories;

import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.ParseResults;
import com.mojang.brigadier.tree.ArgumentCommandNode;
import com.mojang.brigadier.tree.CommandNode;
import dev.buildpali.core.logic.edit.PlatformBlockInfo;
import dev.buildpali.core.logic.edit.mask.MaskParser;
import dev.buildpali.core.logic.edit.pattern.PatternParser;
import dev.buildpali.api.world.Block;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.api.world.impl.SimpleBlock;
import java.io.IOException;
import java.lang.reflect.Proxy;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import net.minecraft.server.command.ServerCommandSource;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * Checks the commands BuildPali itself hands out (help examples, AI prompt, messages, code) against the live tree and
 * parsers, so a renamed command or an old spelling cannot stay behind in a text.
 */
class GivenCommandsTest {

    /** Commands of modules the core tests cannot load. */
    private static final List<String> OTHER_MODULES = List.of("ai", "generate terrain", "schematic verify");

    /** Texts nobody is given: code nothing calls, examples of the API, and the lint that lists forbidden commands. */
    private static final Pattern NOT_GIVEN = Pattern.compile("/ai/logic/(simulation|synthesis)/|/core/logic/examples/|/command/worldedit/|/CommandTreeLint\\.java");

    /** Words that follow "/bp" in a sentence without being a command. */
    private static final Set<String> PROSE = Set.of("command", "commands", "steps", "or", "categories", "node", "noop");

    /** {@code /bp edit set}, {@code "bp edit set}, and what the GUI sends without the root: {@code sendCommand("edit set}. */
    private static final Pattern COMMAND = Pattern.compile(
        "(?:/bp |\"bp |(?:sendCommand|bpCommand)\\((?:String\\.format\\((?:Locale\\.ROOT, )?)?\"(?!/?bp ))([a-z][a-z0-9_]*(?: [a-z][a-z0-9_]*)*)");

    private final CommandDispatcher<ServerCommandSource> tree = TestCommandTree.open();

    @BeforeEach
    void theGameHasTheTags() {
        PlatformBlockInfo real = PlatformBlockInfo.get();
        PlatformBlockInfo.install((PlatformBlockInfo) Proxy.newProxyInstance(getClass().getClassLoader(),
            new Class<?>[]{PlatformBlockInfo.class}, (self, method, args) ->
                "tagExists".equals(method.getName()) ? (Object) true
                    : "tagBlocks".equals(method.getName()) ? List.of("minecraft:white_wool") : method.invoke(real, args)));
    }

    @AfterEach
    void lenientAgain() {
        PlatformBlockInfo.install(null);
    }

    @Test
    void helpExamplesParseInFull() {
        List<String> examples = new ArrayList<>();
        HelpRegistry.CATEGORY_HELP.values().forEach(c -> collect(c, examples));
        assertTrue(examples.size() > 30, () -> "only " + examples.size() + " examples found");
        List<String> bad = new ArrayList<>();
        for (String e : examples) checkInFull(e, bad);
        assertTrue(bad.isEmpty(), () -> String.join("\n", bad));
    }

    @Test
    void commandsInTheAiPromptParseInFull() throws IOException {
        String source = Files.readString(root().resolve(
            "ai/mod-fabric-1_21_1/src/main/java/dev/buildpali/ai/platform/fabric/v1_21_1/ai/AiService.java"), StandardCharsets.UTF_8);
        List<String> bad = new ArrayList<>();
        int found = 0;
        for (Matcher m = Pattern.compile("`(/bp [^`]+)`").matcher(source); m.find(); ) {
            if (m.group(1).endsWith("...")) continue;   // "/bp edit ...": names a category
            found++;
            checkInFull(m.group(1), bad);
        }
        for (Matcher m = Pattern.compile("(weighted mix|height bands): `([^`]+)`").matcher(source); m.find(); ) {
            found++;
            checkValue(m.group(2), false, bad);
        }
        assertTrue(found >= 10, "the prompt's examples were not found: " + found);
        assertTrue(bad.isEmpty(), () -> String.join("\n", bad));
    }

    @Test
    void theSyntaxPagesShowPatternsAndMasksTheParsersRead() throws IOException {
        List<String> bad = new ArrayList<>();
        for (String lang : List.of("en_us", "ko_kr")) {
            JsonObject texts = lang(root().resolve("core/mod-fabric-1_21_1/src/main/resources/assets/buildpali-core/lang/" + lang + ".json"));
            for (String key : texts.keySet()) {
                if (!key.matches("help\\.syntax\\.(mask|pattern)\\.\\d+")) continue;
                String line = texts.get(key).getAsString();
                for (String token : line.substring(0, line.lastIndexOf('|')).split(" {2,}")) {
                    // numbers in another unit stand where a number does
                    if (token.startsWith("percent(")) token = "chance(" + token + ")";
                    else if (token.matches("(deg|rad|slope)\\(.*")) token = "angle(0.." + token + ")";
                    checkValue(token, key.contains(".mask."), bad);
                }
            }
        }
        assertTrue(bad.isEmpty(), () -> String.join("\n", bad));
    }

    @Test
    void commandsNamedInTextsAndCodeExist() throws IOException {
        List<String> bad = new ArrayList<>();
        int[] found = {0};
        Path root = root();
        for (String module : List.of("core", "gui", "ai", "terrain", "3dio", "api")) {
            try (Stream<Path> files = Files.walk(root.resolve(module))) {
                for (Path f : (Iterable<Path>) files::iterator) {
                    String p = root.relativize(f).toString().replace('\\', '/');
                    boolean lang = p.contains("/src/main/resources/") && p.contains("/lang/") && p.endsWith(".json");
                    boolean code = p.endsWith(".java") && (p.contains("/src/main/") || p.contains("/src/client/"))
                        && !p.contains("/util/testing/") && !NOT_GIVEN.matcher(p).find();
                    if (!lang && !code) continue;
                    if (lang) {
                        for (Map.Entry<String, com.google.gson.JsonElement> e : lang(f).entrySet()) {
                            if (e.getValue().isJsonPrimitive()) found[0] += checkPaths(p + " " + e.getKey(), e.getValue().getAsString(), bad);
                        }
                    } else {
                        int n = 0;
                        for (String line : Files.readAllLines(f, StandardCharsets.UTF_8)) {
                            n++;
                            if (!line.trim().matches("(\\*|//|/\\*).*")) found[0] += checkPaths(p + ":" + n, line, bad);
                        }
                    }
                }
            }
        }
        assertTrue(found[0] > 200, () -> "only " + found[0] + " commands found");
        assertTrue(bad.isEmpty(), () -> bad.size() + " commands that do not exist:\n" + String.join("\n", bad));
    }

    private static void collect(HelpRegistry.CategoryHelp help, List<String> out) {
        out.addAll(List.of(help.examples()));
        help.subCategories().values().forEach(s -> collect(s, out));
    }

    private void checkInFull(String command, List<String> bad) {
        String line = command.substring(1);
        for (String other : OTHER_MODULES) if (line.startsWith("bp " + other)) return;
        ParseResults<ServerCommandSource> parsed = tree.parse(line, null);
        if (!parsed.getExceptions().isEmpty() || parsed.getReader().canRead() || parsed.getContext().getLastChild().getCommand() == null) {
            bad.add(command + " stops at " + parsed.getReader().getCursor() + " " + parsed.getExceptions().values());
        }
    }

    /** Blocks by name, and a path, so that gradient(path,...) is read as generate path line reads it. */
    private static final PatternParser.PathResolver ALONG_A_PATH = new PatternParser.PathResolver() {
        @Override public Block resolve(String name) { return new SimpleBlock(name); }
        @Override public double along(BlockPos3i pos) { return 0; }
    };

    private static void checkValue(String value, boolean mask, List<String> bad) {
        try {
            if (mask) MaskParser.parse(value);
            else PatternParser.parse(value, ALONG_A_PATH);
        } catch (RuntimeException e) {
            bad.add((mask ? "mask " : "pattern ") + value + ": " + e.getMessage());
        }
    }

    /** Checks each command's fixed words; the sentence or the arguments after them are not read. */
    private int checkPaths(String where, String text, List<String> bad) {
        int found = 0;
        for (Matcher m = COMMAND.matcher(text); m.find(); ) {
            String path = m.group(1).trim();
            found++;
            if (PROSE.contains(path.split(" ")[0]) || OTHER_MODULES.stream().anyMatch(path::startsWith)) continue;
            CommandNode<ServerCommandSource> node = tree.getRoot().getChild("bp");
            for (String word : path.split(" ")) {
                CommandNode<ServerCommandSource> next = node.getChild(word);
                if (next != null) {
                    node = next;
                    continue;
                }
                // an argument, or a command that is complete here with the sentence going on
                boolean mayEnd = node.getChildren().isEmpty()
                    || node.getChildren().stream().anyMatch(c -> c instanceof ArgumentCommandNode);
                if (!mayEnd) bad.add(where + ": /bp " + path + " (no '" + word + "' after '" + node.getName() + "')");
                break;
            }
        }
        return found;
    }

    private static JsonObject lang(Path file) throws IOException {
        return JsonParser.parseString(Files.readString(file, StandardCharsets.UTF_8)).getAsJsonObject();
    }

    private static Path root() {
        for (Path p = Path.of("").toAbsolutePath(); p != null; p = p.getParent()) {
            if (Files.exists(p.resolve("docs/spec/command-tree.txt"))) return p;
        }
        throw new IllegalStateException("repository root not found above " + Path.of("").toAbsolutePath());
    }
}
