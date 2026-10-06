package dev.buildpali.core.platform.fabric.v1_21_1.command.categories;

import com.mojang.brigadier.CommandDispatcher;
import dev.buildpali.api.clipboard.ClipboardFormats;
import dev.buildpali.api.clipboard.ClipboardIO;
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
 * Load/save go through {@link dev.buildpali.api.clipboard.ClipboardFormats}: core's .nbt, and the 3D I/O module's
 * .schem, .schematic and .litematic when it is installed (which also adds /bp schem verify).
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

        // ── /bp schem formats ── what this game reads and writes: core's .nbt, plus the 3D I/O module's
        schem.then(CommandManager.literal("formats")
            .executes(ctx -> {
                ctx.getSource().sendFeedback(() -> BuildPaliCoreFabricMod.msg("msg.schem.formats.header"), false);
                for (ClipboardIO io : ClipboardFormats.all()) {
                    String ext = "." + io.getFileExtension();
                    ctx.getSource().sendFeedback(() -> BuildPaliCoreFabricMod.msg(
                        io.canWrite() ? "msg.schem.formats.read_write" : "msg.schem.formats.read", "ext", ext), false);
                }
                if (ClipboardFormats.byExtension("schem") == null) {
                    ctx.getSource().sendFeedback(() -> BuildPaliCoreFabricMod.msg("msg.schem.formats.more_with_io"), false);
                }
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

        // /bp schem verify is the 3D I/O module's: no stand-in here (two registrations kept whichever came last)
        parent.then(schem);
    }

    private static int executeMaterials(CommandContext<ServerCommandSource> ctx, String name) {
        return SchemMaterialsExecutor.executeMaterials(ctx, name);
    }
}
