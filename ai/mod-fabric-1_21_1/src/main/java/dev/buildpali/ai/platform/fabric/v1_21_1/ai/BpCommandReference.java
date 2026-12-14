package dev.buildpali.ai.platform.fabric.v1_21_1.ai;

import com.google.gson.JsonObject;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.tree.ArgumentCommandNode;
import com.mojang.brigadier.tree.CommandNode;
import com.mojang.brigadier.tree.LiteralCommandNode;
import dev.buildpali.api.command.model.CommandMeta;
import dev.buildpali.api.command.model.ArgumentSpec;
import dev.buildpali.api.command.model.CommandSpec;
import dev.buildpali.api.command.syntax.ArgType;
import dev.buildpali.core.logic.command.form.CommandCatalog;
import dev.buildpali.core.logic.command.form.CommandGrammar;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * A compact one-line-per-command reference of the build commands, read from the live command tree so the model is
 * told the commands and argument forms that actually exist instead of a hand-written list that drifts.
 *
 * <p>Learned at server start and after {@code /reload}. Each line is {@code /bp <path> <arg> [<optional arg>]}; an
 * argument is optional when the command also runs without it.</p>
 */
public final class BpCommandReference {

    /**
     * The categories a build request uses; the rest (sys, help, ai, ...) only cost tokens. Includes {@code schematic}
     * alongside {@code clipboard} so save/load/paste schematic requests resolve directly.
     */
    public static final Set<String> BUILD_CATEGORIES = Set.of(
        "selection", "edit", "generate", "near", "clipboard", "schematic", "history", "mask");

    private static final int MAX_DEPTH = 10;

    private static volatile List<String> lines = List.of();
    private static volatile List<String> typed = List.of();

    private BpCommandReference() {}

    /** Learn the reference from a live dispatcher; keeps the old one when the tree has no {@code bp} root. */
    public static <S> void learnFrom(CommandDispatcher<S> dispatcher) {
        learnFrom(dispatcher, BUILD_CATEGORIES);
    }

    /** Learn the reference of the given categories only (the golden runner compares command lists with it). */
    public static <S> void learnFrom(CommandDispatcher<S> dispatcher, Set<String> categories) {
        if (dispatcher == null) return;
        List<String> built = build(dispatcher, categories);
        if (!built.isEmpty()) lines = built;
        List<String> t = new ArrayList<>();
        for (String l : CommandCatalog.typedLines(dispatcher)) {
            String[] w = l.split(" ", 3);
            if (w.length > 1 && categories.contains(w[1])) t.add(l);
        }
        if (!t.isEmpty()) typed = t;
    }

    /** @return the reference lines, empty until learned. */
    public static List<String> lines() {
        return lines;
    }

    /** @return the reference as one text block for a prompt, or empty until learned. */
    public static String text() {
        return String.join("\n", lines);
    }

    /** @return sorted unique command paths ({@code bp edit set}) derived from {@link #lines()}. */
    public static List<String> paths() {
        if (lines.isEmpty()) return List.of();
        Set<String> unique = new LinkedHashSet<>();
        for (String l : lines) {
            String path = l.startsWith("/") ? l.substring(1) : l;
            path = path.replaceAll(" [<\\[].*$", "").trim();
            if (!path.isEmpty()) unique.add(path);
        }
        return List.copyOf(unique);
    }

    /** @return an Ollama JSON schema constraining replies to {@link #paths()}, or null until learned. */
    public static JsonObject responseJsonSchema() {
        List<String> cmdPaths = paths();
        return cmdPaths.isEmpty() ? null : CommandGrammar.commandListJsonSchema(cmdPaths);
    }

    /**
     * The reference as MCP {@code command.list} entries: name is the command path ({@code bp edit replace}), usage the
     * full line, and the arguments with their kinds from the typed command list (an argument is required when the
     * shortest form that runs has it). The commands still run as typed lines, not through named arguments.
     */
    public static List<CommandSpec> specs() {
        Map<String, List<CommandCatalog.Signature>> byPath = new LinkedHashMap<>();
        for (String l : typed) {
            CommandCatalog.Signature sig = CommandCatalog.parse(l);
            byPath.computeIfAbsent(sig.pathText(), k -> new ArrayList<>()).add(sig);
        }
        List<CommandSpec> out = new ArrayList<>();
        for (String l : lines) {
            String path = l.substring(1).replaceAll(" [<\\[].*$", "");
            out.add(new CommandSpec(new CommandMeta(path, List.of(), "", "buildpali.command", l),
                arguments(byPath.getOrDefault(path, List.of())), List.of()));
        }
        return out;
    }

    /** The longest form's arguments; required when the shortest form that runs has them too. */
    private static List<ArgumentSpec> arguments(List<CommandCatalog.Signature> forms) {
        if (forms.isEmpty()) return List.of();
        CommandCatalog.Signature longest = forms.get(0), shortest = forms.get(0);
        for (CommandCatalog.Signature f : forms) {
            if (f.args.size() > longest.args.size()) longest = f;
            if (f.args.size() < shortest.args.size()) shortest = f;
        }
        List<ArgumentSpec> out = new ArrayList<>();
        for (int i = 0; i < longest.args.size(); i++) {
            CommandCatalog.Arg a = longest.args.get(i);
            if ("literal".equals(a.type)) continue;
            out.add(new ArgumentSpec(a.name, argType(a.type), i < shortest.args.size(), null));
        }
        return out;
    }

    /** The MCP argument kind of a registry type expression ({@code integer(1..64)} is INTEGER). */
    static ArgType argType(String type) {
        String base = type.contains("(") ? type.substring(0, type.indexOf('(')) : type;
        return switch (base) {
            case "integer" -> ArgType.INTEGER;
            case "number" -> ArgType.DOUBLE;
            case "boolean" -> ArgType.BOOLEAN;
            case "pattern" -> ArgType.PATTERN;
            case "mask" -> ArgType.MASK;
            case "player" -> ArgType.PLAYER;
            case "point" -> ArgType.POSITION;
            case "options", "string", "expression" -> ArgType.RAW_REST;
            default -> ArgType.STRING;
        };
    }

    /** Builds the reference lines of the given {@code bp} categories, sorted by command path. */
    public static <S> List<String> build(CommandDispatcher<S> dispatcher, Set<String> categories) {
        CommandNode<S> bp = dispatcher.getRoot().getChild("bp");
        if (bp == null) return List.of();
        // literal path -> argument-name sequences of every executable form under it
        Map<String, List<List<String>>> forms = new LinkedHashMap<>();
        for (CommandNode<S> category : bp.getChildren()) {
            if (!(category instanceof LiteralCommandNode) || !categories.contains(category.getName())) continue;
            walk(category, "bp " + category.getName(), new ArrayList<>(), forms, 0);
        }
        List<String> out = new ArrayList<>();
        forms.keySet().stream().sorted().forEach(path -> out.add(line(path, forms.get(path))));
        return Collections.unmodifiableList(out);
    }

    private static <S> void walk(CommandNode<S> node, String path, List<String> args,
                                 Map<String, List<List<String>>> forms, int depth) {
        if (depth > MAX_DEPTH || node.getRedirect() != null) return;  // a redirect is an alias of a path listed elsewhere
        if (node.getCommand() != null) forms.computeIfAbsent(path, k -> new ArrayList<>()).add(new ArrayList<>(args));
        for (CommandNode<S> child : node.getChildren()) {
            if (child instanceof LiteralCommandNode) {
                if (!args.isEmpty()) continue;  // a word after an argument is a value choice, not a sub-command
                walk(child, path + " " + child.getName(), args, forms, depth + 1);
            } else if (child instanceof ArgumentCommandNode) {
                args.add(child.getName());
                walk(child, path, args, forms, depth + 1);
                args.remove(args.size() - 1);
            }
        }
    }

    /** The longest form, with the arguments past the shortest form bracketed as optional. */
    private static String line(String path, List<List<String>> variants) {
        List<String> longest = variants.get(0);
        int shortest = Integer.MAX_VALUE;
        for (List<String> v : variants) {
            if (v.size() > longest.size()) longest = v;
            shortest = Math.min(shortest, v.size());
        }
        StringBuilder sb = new StringBuilder("/").append(path);
        for (int i = 0; i < longest.size(); i++) {
            String a = "<" + longest.get(i) + ">";
            sb.append(' ').append(i < shortest ? a : "[" + a + "]");
        }
        return sb.toString();
    }
}
