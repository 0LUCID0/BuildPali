package dev.buildpali.core.platform.fabric.v1_21_1.command.categories;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import net.minecraft.server.command.CommandManager;
import net.minecraft.server.command.ServerCommandSource;
import dev.buildpali.core.platform.fabric.v1_21_1.BuildPaliCoreFabricMod;

/**
 * Schematic commands - placeholder for 3dio module.
 * Structure: /bp schem <subcommand> ...
 *
 * This category is a stub - actual implementation is provided by the 3dio module.
 * The 3dio module provides schematic load/save/paste functionality.
 *
 * When 3dio is installed, the following commands will be available:
 * - load: Load schematic from file
 * - save: Save selection to schematic
 * - list: List available schematics
 * - paste: Paste loaded schematic
 * - delete: Delete schematic file
 * - formats: List supported formats
 */
public final class SchemCommands {
    private SchemCommands() {}

    public static void register(LiteralArgumentBuilder<ServerCommandSource> parent, CommandDispatcher<ServerCommandSource> dispatcher) {
        LiteralArgumentBuilder<ServerCommandSource> schem = CommandManager.literal("schem")
            .requires(source -> BuildPaliCoreFabricMod.hasPermission(source, "buildpali.schem", 2))
            .executes(ctx -> {
                ctx.getSource().sendFeedback(() ->
                    BuildPaliCoreFabricMod.msg("msg.schem.requires_3dio"), false);
                return 0;
            });

        // Placeholder commands - show message that 3dio is required
        String[] subs = {"load", "save", "list", "paste", "delete", "formats"};
        for (String sub : subs) {
            schem.then(CommandManager.literal(sub)
                .executes(ctx -> {
                    ctx.getSource().sendFeedback(() ->
                        BuildPaliCoreFabricMod.msg("msg.schem.requires_3dio"), false);
                    return 0;
                }));
        }

        // Snapshot sub-category
        LiteralArgumentBuilder<ServerCommandSource> snapshot = CommandManager.literal("snapshot")
            .executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "schem", "snapshot"));

        // /bp schem snapshot list
        snapshot.then(CommandManager.literal("list")
            .executes(ctx -> {
                ctx.getSource().sendFeedback(() ->
                    BuildPaliCoreFabricMod.msg("msg.schem.requires_3dio"), false);
                return 0;
            }));

        // /bp schem snapshot use <name>
        snapshot.then(CommandManager.literal("use")
            .then(CommandManager.argument("name", com.mojang.brigadier.arguments.StringArgumentType.word())
                .executes(ctx -> {
                    ctx.getSource().sendFeedback(() ->
                        BuildPaliCoreFabricMod.msg("msg.schem.requires_3dio"), false);
                    return 0;
                })));

        schem.then(snapshot);

        // /bp schem restore - 스냅샷에서 복원
        schem.then(CommandManager.literal("restore")
            .executes(ctx -> {
                ctx.getSource().sendFeedback(() ->
                    BuildPaliCoreFabricMod.msg("msg.schem.requires_3dio"), false);
                return 0;
            }));

        parent.then(schem);
    }
}
