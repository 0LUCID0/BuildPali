package dev.buildpali.core.platform.fabric.v1_21_1.command.categories;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import dev.buildpali.core.platform.fabric.v1_21_1.BuildPaliCoreFabricMod;
import dev.buildpali.core.platform.fabric.v1_21_1.command.argument.PatternArgumentType;
import dev.buildpali.core.platform.fabric.v1_21_1.command.categories.schem.SchemIOCommandHandler;
import dev.buildpali.core.platform.fabric.v1_21_1.command.categories.schem.SchemPoolCommandHandler;
import net.minecraft.server.command.CommandManager;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.text.Text;

/**
 * Schematic commands.
 * Actual load/save implementation provided by the 3dio module and {@link SchemIOCommandHandler}.
 * materials sub-command is implemented via {@link SchemMaterialsExecutor}.
 */
public final class SchemCommands {
    private SchemCommands() {}

    public static void register(LiteralArgumentBuilder<ServerCommandSource> parent,
                                CommandDispatcher<ServerCommandSource> dispatcher) {
        LiteralArgumentBuilder<ServerCommandSource> schem = CommandManager.literal("schem")
            .requires(source -> BuildPaliCoreFabricMod.hasPermission(source, "buildpali.schem", 2))
            .executes(ctx -> HelpCommands.showCategoryPage(ctx.getSource(), "schem"));

        // ── /bp schem save|load|list|delete|paste|code|move|export ──
        SchemIOCommandHandler.register(schem);

        // ── /bp schem loadall|unload|clear ──
        SchemPoolCommandHandler.register(schem);

        // ── /bp schem formats ──
        schem.then(CommandManager.literal("formats")
            .executes(ctx -> {
                ctx.getSource().sendFeedback(() -> Text.literal(
                    "§6.bpschem§7 read/write (BuildPali)  §6.schem§7 read (Sponge v1-v3) + export for WorldEdit (/bp schem export)"), false);
                return 1;
            }));

        // ── /bp schem materials [file] ────────────────────────────────────
        schem.then(CommandManager.literal("materials")
            .executes(ctx -> executeMaterials(ctx, null))
            .then(CommandManager.argument("name", PatternArgumentType.pattern())
                .suggests(SchemIOCommandHandler::suggestNames)
                .executes(ctx -> executeMaterials(ctx,
                    StringArgumentType.getString(ctx, "name")))));

        // Snapshot sub-category (3DIO integration stub)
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

    private static int executeMaterials(CommandContext<ServerCommandSource> ctx, String name) {
        return SchemMaterialsExecutor.executeMaterials(ctx, name);
    }
}
