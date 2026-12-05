package dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.cases.system;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.cases.ui.MouseCases;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.EditorInteractionTestHarness;

import com.mojang.brigadier.tree.ArgumentCommandNode;
import com.mojang.brigadier.tree.CommandNode;
import com.mojang.brigadier.tree.LiteralCommandNode;
import net.minecraft.server.command.ServerCommandSource;

import dev.buildpali.core.logic.command.syntax.CommandTreeLint;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.TreeSet;

import static dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.EditorInteractionTestHarness.*;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.cases.ui.MouseCases.*;
import java.io.IOException;
import java.nio.file.Files;

/**
 * Every /bp command path the server really has, written to command-tree.txt in the run dir ("bp edit set <pattern>"
 * a line): what the docs' commands and the tree's structure rules are checked against (a literal registered from a
 * list is not in the source as text).
 */
public final class DocTreeCases {

    private DocTreeCases() {}

    public static int lines;

    public static void walk(CommandNode<ServerCommandSource> node, String path, int depth, TreeSet<String> out) {
        String here = path;
        if (node instanceof LiteralCommandNode<ServerCommandSource> lit) here = path + " " + lit.getLiteral();
        else if (node instanceof ArgumentCommandNode<ServerCommandSource, ?> arg) here = path + " <" + arg.getName() + ">";
        if (node.getCommand() != null || node.getChildren().isEmpty()) out.add(here.trim());
        if (depth >= 14) return;
        for (CommandNode<ServerCommandSource> c : node.getChildren()) walk(c, here, depth + 1, out);
        if (node.getRedirect() != null && depth < 3) out.add(here.trim() + " -> (redirect)");
    }

    public static void add(List<Case> CASES) {
        CASES.add(new Case("docs.command_tree_dump", 248,
            () -> { },
            () -> {
                begin();
                step(2, () -> {
                    var server = MC.getServer();
                    TreeSet<String> out = new TreeSet<>();
                    server.submitAndJoin(() -> {
                        var bp = server.getCommandManager().getDispatcher().getRoot().getChild("bp");
                        if (bp != null) walk(bp, "", 0, out);
                    });
                    try {
                        Files.write(MC.runDirectory.toPath().resolve("command-tree.txt"), new ArrayList<>(out));
                    } catch (IOException e) {
                        seen.append(" write failed ").append(e);
                    }
                    lines = out.size();
                });
            },
            () -> { },
            MouseCases::run,
            () -> (lines > 100 ? "PASS " : "FAIL ") + lines + " /bp command paths in command-tree.txt", 0));

        // the live tree and the installed aliases against the structure rules (CommandTreeLint); every break goes to
        // command-tree-lint.txt, the verdict counts them by rule
        CASES.add(new Case("docs.command_tree_shape", 248,
            () -> { },
            () -> {
                begin();
                step(2, () -> {
                    var server = MC.getServer();
                    TreeSet<String> paths = new TreeSet<>();
                    Map<String, String> aliases = new TreeMap<>();
                    server.submitAndJoin(() -> {
                        var bp = server.getCommandManager().getDispatcher().getRoot().getChild("bp");
                        if (bp != null) walk(bp, "", 0, paths);
                        aliases.putAll(globalAliases());
                    });
                    lint = CommandTreeLint.check(paths, aliases);
                    seen.append(" paths ").append(paths.size()).append(" aliases ").append(aliases.size());
                    try {
                        Files.write(MC.runDirectory.toPath().resolve("command-tree-lint.txt"), lint);
                    } catch (IOException e) {
                        seen.append(" write failed ").append(e);
                    }
                });
            },
            () -> { },
            MouseCases::run,
            () -> {
                if (lint == null) return "FAIL the check never ran:" + seen;
                if (lint.isEmpty()) return "PASS the /bp tree keeps the structure rules:" + seen;
                Map<String, Integer> byRule = new TreeMap<>();
                for (String l : lint) byRule.merge(l.substring(0, l.indexOf(':')), 1, Integer::sum);
                return "FAIL " + lint.size() + " breaks " + byRule + " (command-tree-lint.txt), first: "
                    + lint.subList(0, Math.min(3, lint.size())) + seen;
            }, 0));
    }

    private static List<String> lint;

    /** The aliases every player gets (installed preset packs included); empty when core is not reachable. */
    @SuppressWarnings("unchecked")
    private static Map<String, String> globalAliases() {
        try {
            Object registry = Class.forName("dev.buildpali.core.platform.fabric.v1_21_1.BuildPaliCoreFabricMod")
                .getMethod("getAliasRegistry").invoke(null);
            return registry == null ? Map.of()
                : (Map<String, String>) registry.getClass().getMethod("getGlobalAliases").invoke(registry);
        } catch (ReflectiveOperationException e) {
            return Map.of();
        }
    }
}

