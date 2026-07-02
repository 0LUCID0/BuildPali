package dev.buildpali.core.platform.fabric.v1_21_1.command.categories;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.core.platform.fabric.v1_21_1.BuildPaliCoreFabricMod;
import dev.buildpali.core.platform.fabric.v1_21_1.clipboard.ClipboardManager;
import net.minecraft.server.command.CommandManager;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.server.network.ServerPlayerEntity;

/**
 * Schematic commands.
 * Actual load/save implementation provided by the 3dio module.
 * materials sub-command is implemented here.
 */
public final class SchemCommands {
    private SchemCommands() {}

    public static void register(LiteralArgumentBuilder<ServerCommandSource> parent,
                                CommandDispatcher<ServerCommandSource> dispatcher) {
        LiteralArgumentBuilder<ServerCommandSource> schem = CommandManager.literal("schem")
            .requires(source -> BuildPaliCoreFabricMod.hasPermission(source, "buildpali.schem", 2))
            .executes(ctx -> {
                ctx.getSource().sendFeedback(() ->
                    BuildPaliCoreFabricMod.msg("msg.schem.requires_3dio"), false);
                return 0;
            });

        // Placeholder commands
        String[] subs = {"load", "save", "list", "paste", "delete", "formats"};
        for (String sub : subs) {
            schem.then(CommandManager.literal(sub)
                .executes(ctx -> {
                    ctx.getSource().sendFeedback(() ->
                        BuildPaliCoreFabricMod.msg("msg.schem.requires_3dio"), false);
                    return 0;
                }));
        }

        // ── /bp schem materials [file] ────────────────────────────────────
        // Lists the block count from the current clipboard (or a named file)
        schem.then(CommandManager.literal("materials")
            .executes(ctx -> executeMaterials(ctx, null))
            .then(CommandManager.argument("name", StringArgumentType.word())
                .executes(ctx -> executeMaterials(ctx,
                    StringArgumentType.getString(ctx, "name")))));

        // Snapshot sub-category
        LiteralArgumentBuilder<ServerCommandSource> snapshot =
            CommandManager.literal("snapshot")
                .executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(
                    ctx.getSource(), "schem", "snapshot"));

        snapshot.then(CommandManager.literal("list")
            .executes(ctx -> { ctx.getSource().sendFeedback(() ->
                BuildPaliCoreFabricMod.msg("msg.schem.requires_3dio"), false); return 0; }));
        snapshot.then(CommandManager.literal("use")
            .then(CommandManager.argument("name", StringArgumentType.word())
                .executes(ctx -> { ctx.getSource().sendFeedback(() ->
                    BuildPaliCoreFabricMod.msg("msg.schem.requires_3dio"), false); return 0; })));

        schem.then(snapshot);

        schem.then(CommandManager.literal("restore")
            .executes(ctx -> { ctx.getSource().sendFeedback(() ->
                BuildPaliCoreFabricMod.msg("msg.schem.requires_3dio"), false); return 0; }));

        // ── /bp schem verify ─────────────────────────────────────────────────
        // Stub — actual implementation is provided by the 3dio module.
        // 3dio registers the real commands when it is loaded.
        LiteralArgumentBuilder<ServerCommandSource> verify =
            CommandManager.literal("verify")
                .executes(ctx -> { ctx.getSource().sendFeedback(() ->
                    BuildPaliCoreFabricMod.msg("msg.schem.requires_3dio"), false); return 0; });

        verify.then(CommandManager.literal("start")
            .executes(ctx -> { ctx.getSource().sendFeedback(() ->
                BuildPaliCoreFabricMod.msg("msg.schem.requires_3dio"), false); return 0; })
            .then(CommandManager.argument("file", StringArgumentType.word())
                .executes(ctx -> { ctx.getSource().sendFeedback(() ->
                    BuildPaliCoreFabricMod.msg("msg.schem.requires_3dio"), false); return 0; })));

        verify.then(CommandManager.literal("stop")
            .executes(ctx -> { ctx.getSource().sendFeedback(() ->
                BuildPaliCoreFabricMod.msg("msg.schem.requires_3dio"), false); return 0; }));

        verify.then(CommandManager.literal("status")
            .executes(ctx -> { ctx.getSource().sendFeedback(() ->
                BuildPaliCoreFabricMod.msg("msg.schem.requires_3dio"), false); return 0; }));

        schem.then(verify);
        parent.then(schem);
    }

    // =========================================================================
    // Materials command
    // =========================================================================

    /**
     * /bp schem materials [file]
     *
     * Without a file name: analyses the current clipboard and shows a sorted
     * block-count list.  With a file name: delegates to the 3dio module (stub).
     */
    private static int executeMaterials(CommandContext<ServerCommandSource> ctx, String name) {
        ServerPlayerEntity player = ctx.getSource().getPlayer();
        if (player == null) {
            ctx.getSource().sendFeedback(() ->
                BuildPaliCoreFabricMod.msg("error.player_only"), false);
            return 0;
        }

        if (name != null) {
            // File-based: delegate to 3dio (not yet loaded)
            ctx.getSource().sendFeedback(() ->
                BuildPaliCoreFabricMod.msg("msg.schem.requires_3dio"), false);
            return 0;
        }

        // Clipboard-based: read from ClipboardManager
        ClipboardManager cm =
            BuildPaliCoreFabricMod.getClipboardManager();
        if (cm == null || cm.isEmpty(player.getUuidAsString())) {
            player.sendMessage(net.minecraft.text.Text.literal(
                "§c[BuildPali] §r클립보드가 비어있습니다."), false);
            return 0;
        }

        java.util.Map<BlockPos3i, String> data =
            cm.getClipboard(player.getUuidAsString());
        if (data == null || data.isEmpty()) {
            player.sendMessage(net.minecraft.text.Text.literal(
                "§c[BuildPali] §r클립보드 데이터 없음."), false);
            return 0;
        }

        // Count blocks
        java.util.Map<String, Integer> counts = new java.util.TreeMap<>();
        for (String id : data.values()) {
            String normalized = id.contains(":") ? id : "minecraft:" + id;
            counts.merge(normalized, 1, Integer::sum);
        }

        // Sort by count descending
        java.util.List<java.util.Map.Entry<String, Integer>> sorted =
            new java.util.ArrayList<>(counts.entrySet());
        sorted.sort((a, b) -> b.getValue() - a.getValue());

        int total = data.size();
        player.sendMessage(net.minecraft.text.Text.literal(
            "§a[BuildPali] §r재료 목록 (§b" + total + "§r 블록 총계):"), false);

        int shown = 0;
        for (java.util.Map.Entry<String, Integer> e : sorted) {
            if (shown++ >= 30) break; // show top 30
            double pct = e.getValue() * 100.0 / total;
            // Strip namespace for readability
            String shortName = e.getKey().contains(":")
                ? e.getKey().substring(e.getKey().indexOf(':') + 1)
                : e.getKey();
            player.sendMessage(net.minecraft.text.Text.literal(
                "  §e" + shortName + " §7×§b " + e.getValue()
                + " §7(" + String.format("%.1f", pct) + "%)"), false);
        }
        if (sorted.size() > 30) {
            player.sendMessage(net.minecraft.text.Text.literal(
                "  §7... 외 §e" + (sorted.size()-30) + "§7 종 더"), false);
        }
        return 1;
    }
}

