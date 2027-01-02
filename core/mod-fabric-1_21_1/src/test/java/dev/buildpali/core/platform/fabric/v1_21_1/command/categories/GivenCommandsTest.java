package dev.buildpali.core.platform.fabric.v1_21_1.command.categories;

import com.mojang.brigadier.tree.LiteralCommandNode;
import com.mojang.brigadier.StringReader;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.minecraft.command.EntitySelectorReader;
import java.util.HashSet;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.ParseResults;
import com.mojang.brigadier.suggestion.Suggestion;
import com.mojang.brigadier.tree.ArgumentCommandNode;
import com.mojang.brigadier.tree.CommandNode;
import dev.buildpali.core.logic.edit.PlatformBlockInfo;
import dev.buildpali.core.logic.edit.mask.MaskParser;
import dev.buildpali.core.logic.edit.pattern.PatternParser;
import dev.buildpali.api.world.Block;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.core.logic.expression.DeformExpression;
import dev.buildpali.core.logic.expression.ExpressionParser;
import dev.buildpali.api.world.impl.SimpleBlock;
import java.io.IOException;
import java.lang.reflect.Proxy;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import net.minecraft.server.command.ServerCommandSource;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * Checks the commands BuildPali itself hands out (help examples, AI prompt, messages, code, the docs site's command search) against the live tree and
 * parsers, so a text cannot hold a command or a spelling that does not exist.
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
                if (line.startsWith("at=")) continue;   // options for the end of a command, not a pattern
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

    /** docs/spec/command-examples.json: one line per command of the tree, and every line it can build runs to its end. */
    @Test
    void theCommandSearchOfTheDocsBuildsCommandsThatParse() throws IOException {
        JsonObject file = lang(root().resolve("docs/spec/command-examples.json"));
        Map<String, List<String>> kinds = new LinkedHashMap<>();
        List<String> bad = new ArrayList<>();
        for (String kind : List.of("pattern", "mask")) {
            List<String> values = new ArrayList<>();
            for (JsonElement e : file.getAsJsonObject("kinds").getAsJsonArray(kind)) values.add(e.getAsJsonObject().get("value").getAsString());
            for (String value : values) checkValue(value, kind.equals("mask"), bad);
            kinds.put(kind, values);
        }
        for (JsonElement e : file.getAsJsonArray("functions")) {
            JsonObject function = e.getAsJsonObject();
            String value = function.get("value").getAsString();
            boolean mask = function.get("kind").getAsString().equals("mask");
            checkValue(value, mask, bad);
            checkInFull((mask ? "/bp selection count " : "/bp edit set ") + value, bad);
            // cycle() alternates: whoever looks for a gradual change must find gradient() alone
            if (!value.startsWith("gradient(") && function.getAsJsonArray("words").toString().contains("gradient")) bad.add(value + ": answers for gradient()");
        }

        JsonObject commands = file.getAsJsonObject("commands");
        Map<String, List<String>> wanted = shortestForms();
        for (String path : commands.keySet()) if (!wanted.containsKey(path)) bad.add(path + ": no such command with arguments");
        String tree = "\n" + Files.readString(root().resolve("docs/spec/command-tree.txt"), StandardCharsets.UTF_8).replace("\r", "");
        for (String path : file.getAsJsonObject("words").keySet()) {
            if (!tree.contains("\nbp " + path + "\n") && !tree.contains("\nbp " + path + " <")) bad.add(path + ": search words for no such command");
        }
        int lines = 0;
        for (Map.Entry<String, List<String>> command : wanted.entrySet()) {
            String path = command.getKey();
            JsonObject given = commands.getAsJsonObject(path);
            if (given == null || !List.copyOf(given.keySet()).equals(command.getValue())) {
                bad.add(path + ": needs examples for " + command.getValue() + " in docs/spec/command-examples.json");
                continue;
            }
            List<List<String>> values = new ArrayList<>();
            for (String argument : given.keySet()) {
                JsonElement e = given.get(argument);
                List<String> list = new ArrayList<>();
                if (e.isJsonArray()) e.getAsJsonArray().forEach(v -> list.add(v.getAsString()));
                else list.addAll(kinds.getOrDefault(e.getAsString(), List.of()));
                if (list.isEmpty()) bad.add(path + " <" + argument + ">: no example");
                for (String value : list) checkMeaning(path, argument, value, bad);
                values.add(list);
            }
            for (int i = 0; i < values.size(); i++) {
                for (String value : values.get(i)) {
                    StringBuilder line = new StringBuilder("/bp ").append(path);
                    for (int j = 0; j < values.size(); j++) {
                        if (j == i) checkOffered(withoutSelectors(line.substring(1)), value, bad);
                        line.append(' ').append(j == i ? value : values.get(j).get(0));
                    }
                    checkInFull(withoutSelectors(line.toString()), bad);
                    lines++;
                }
            }
        }
        int built = lines;
        assertTrue(built > 600, () -> "only " + built + " lines built");
        assertTrue(bad.isEmpty(), () -> bad.size() + " wrong:\n" + String.join("\n", bad));
    }

    /** Each command of the tree file that takes arguments, with those of its shortest form, as tools/docs/command_search.py picks it. */
    private static Map<String, List<String>> shortestForms() throws IOException {
        List<String> tree = new ArrayList<>();
        Set<String> begun = new HashSet<>();   // what a longer line goes on from
        for (String line : Files.readAllLines(root().resolve("docs/spec/command-tree.txt"), StandardCharsets.UTF_8)) {
            String t = line.trim();
            if (!t.startsWith("bp ") || t.startsWith("bp <") || t.endsWith("-> (redirect)")) continue;
            tree.add(t);
            for (int at = t.indexOf(' '); at >= 0; at = t.indexOf(' ', at + 1)) begun.add(t.substring(0, at));
        }
        Map<String, String> shortest = new TreeMap<>();
        for (String t : tree) {
            int at = t.indexOf(" <");
            if (at < 0 || begun.contains(t)) continue;
            shortest.merge(t.substring(3, at), t.substring(at + 1), (a, b) -> b.length() < a.length() ? b : a);
        }
        Map<String, List<String>> out = new TreeMap<>();
        shortest.forEach((path, form) -> {
            List<String> arguments = new ArrayList<>();
            for (Matcher m = Pattern.compile("<([^>]+)>").matcher(form); m.find(); ) if (!m.group(1).equals("opts")) arguments.add(m.group(1));
            if (!arguments.isEmpty()) out.put(path, arguments);
        });
        return out;
    }

    /** {@code line} with one entity named for each selector: the tree takes selectors only from a player who may use them. */
    private static String withoutSelectors(String line) {
        return line.replaceAll("@e\\[[^\\]]*\\]", "dd12be42-52a9-4a91-a8a1-11c01849e498");
    }

    /** What the tree takes as any text, but the command reads further: formulas, and commands inside commands. */
    private void checkMeaning(String path, String argument, String value, List<String> bad) {
        String bare = value.replaceAll("^\"|\"$", "");
        try {
            if (value.startsWith("@")) {
                new EntitySelectorReader(new StringReader(value), true).read();
            } else if (argument.equals("expression")) {
                if (path.endsWith("deform")) DeformExpression.parse(bare);
                else if (path.endsWith("calculate")) ExpressionParser.value(bare);
                else ExpressionParser.compile(bare);
            } else if (argument.equals("brush")) {
                checkInFull("/bp tool brush " + value, bad);
            } else if (argument.equals("command") && !value.startsWith("say ")) {
                checkInFull(value.startsWith("bp ") ? "/" + value : "/bp " + value, bad);
            } else if (argument.equals("pairs")) {
                for (String block : value.split(" ")) checkValue(block, false, bad);
            }
        } catch (RuntimeException | CommandSyntaxException e) {
            bad.add(path + " <" + argument + "> " + value + ": " + e.getMessage());
        }
    }

    /** Where the command offers its words without a player or a world, the example is one of them. */
    private void checkOffered(String before, String value, List<String> bad) {
        for (String other : OTHER_MODULES) if (before.startsWith("bp " + other)) return;
        List<String> offered = offered(before, "");
        boolean words = offered.stream().anyMatch(o -> o.matches("[a-z_]+")) && value.matches("[a-z_]+");
        // a long list starts with what fits most: the rest comes once something is typed, and a whole word is not offered again
        if (words && !offered.contains(value) && !offered(before, value).contains(value)
            && !offered(before, value.substring(0, value.length() - 1)).contains(value)) {
            bad.add(before + " " + value + ": offers " + offered.subList(0, Math.min(12, offered.size())));
        }
    }

    /** What the argument after {@code before} offers once {@code typed} stands there; the words of other commands are left out. */
    private List<String> offered(String before, String typed) {
        List<String> out = new ArrayList<>();
        try {
            tree.getCompletionSuggestions(tree.parse(before + " " + typed, null)).join().getList().stream().map(Suggestion::getText).forEach(out::add);
        } catch (RuntimeException needsAPlayer) {
            return List.of();
        }
        CommandNode<ServerCommandSource> at = tree.findNode(List.of(before.split(" ")));
        if (at != null) at.getChildren().stream().filter(c -> c instanceof LiteralCommandNode).map(CommandNode::getName).forEach(out::remove);
        return out;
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
