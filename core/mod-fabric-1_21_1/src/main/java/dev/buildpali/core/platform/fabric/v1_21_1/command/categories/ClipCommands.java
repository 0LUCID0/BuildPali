package dev.buildpali.core.platform.fabric.v1_21_1.command.categories;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import dev.buildpali.core.platform.fabric.v1_21_1.BuildPaliCoreFabricMod;
import dev.buildpali.core.platform.fabric.v1_21_1.command.argument.PatternArgumentType;
import net.minecraft.server.command.CommandManager;
import net.minecraft.server.command.ServerCommandSource;

/**
 * Clipboard commands with full argument support.
 * Structure: /bp clip <subcommand> ...
 *
 * Subcommands:
 * - copy, cut: Copy/cut selection to clipboard
 * - paste: Paste clipboard
 * - rotate, flip: Transform clipboard
 * - clear: Clear clipboard
 * - info: Show clipboard info
 * - history: Clipboard history management (list, undo, redo, slot)
 * - schematic: Save/load clipboard (alias for /bp schem)
 */
public final class ClipCommands {
    private ClipCommands() {}

    private static final String[] DIRECTIONS = {"north", "south", "east", "west", "up", "down", "me"};

    public static void register(LiteralArgumentBuilder<ServerCommandSource> parent, CommandDispatcher<ServerCommandSource> dispatcher) {
        LiteralArgumentBuilder<ServerCommandSource> clip = CommandManager.literal("clip")
            .requires(source -> BuildPaliCoreFabricMod.hasPermission(source, "buildpali.clip", 2))
            .executes(ctx -> HelpCommands.showIncompleteCommandHelp(ctx.getSource(), "clip"));

        // ========== BASIC CLIPBOARD OPERATIONS ==========

        // /bp clip copy [-e] [-b]
        clip.then(CommandManager.literal("copy")
            .executes(ClipCommands::executeCopy)
            .then(CommandManager.literal("-e")
                .executes(ctx -> executeCopyWithOptions(ctx, true, false)))
            .then(CommandManager.literal("-b")
                .executes(ctx -> executeCopyWithOptions(ctx, false, true)))
            .then(CommandManager.literal("-eb")
                .executes(ctx -> executeCopyWithOptions(ctx, true, true))));

        // /bp clip cut [-e] [-b]
        clip.then(CommandManager.literal("cut")
            .executes(ClipCommands::executeCut)
            .then(CommandManager.literal("-e")
                .executes(ctx -> executeCutWithOptions(ctx, true, false)))
            .then(CommandManager.literal("-b")
                .executes(ctx -> executeCutWithOptions(ctx, false, true))));

        // /bp clip paste [-a] [-o] [-s] [-n] [-e] [-b]
        clip.then(CommandManager.literal("paste")
            .executes(ctx -> executePaste(ctx, false, false, false))
            .then(CommandManager.literal("-a")
                .executes(ctx -> executePaste(ctx, true, false, false))
                .then(CommandManager.literal("-o")
                    .executes(ctx -> executePaste(ctx, true, true, false))
                    .then(CommandManager.literal("-s")
                        .executes(ctx -> executePaste(ctx, true, true, true)))))
            .then(CommandManager.literal("-o")
                .executes(ctx -> executePaste(ctx, false, true, false))
                .then(CommandManager.literal("-a")
                    .executes(ctx -> executePaste(ctx, true, true, false))))
            .then(CommandManager.literal("-s")
                .executes(ctx -> executePaste(ctx, false, false, true)))
            .then(CommandManager.literal("-n")
                .executes(ClipCommands::executePasteNoUndo)));

        // ========== CLIPBOARD TRANSFORMATION ==========

        // /bp clip rotate <angle> [axis]
        clip.then(CommandManager.literal("rotate")
            .executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "clip", "rotate"))
            .then(CommandManager.argument("angle", IntegerArgumentType.integer(-360, 360))
                .suggests((ctx, builder) -> {
                    builder.suggest("90").suggest("180").suggest("270").suggest("-90");
                    return builder.buildFuture();
                })
                .executes(ctx -> executeRotate(ctx, "y"))
                .then(CommandManager.argument("axis", StringArgumentType.word())
                    .suggests((ctx, builder) -> {
                        builder.suggest("x").suggest("y").suggest("z");
                        return builder.buildFuture();
                    })
                    .executes(ctx -> executeRotate(ctx, StringArgumentType.getString(ctx, "axis"))))));

        // /bp clip flip [direction]
        clip.then(CommandManager.literal("flip")
            .executes(ctx -> executeFlip(ctx, "me"))
            .then(CommandManager.argument("direction", StringArgumentType.word())
                .suggests((ctx, builder) -> {
                    for (String dir : DIRECTIONS) builder.suggest(dir);
                    return builder.buildFuture();
                })
                .executes(ctx -> executeFlip(ctx, StringArgumentType.getString(ctx, "direction")))));

        // ========== CLIPBOARD INFO/MANAGEMENT ==========

        // /bp clip clear
        clip.then(CommandManager.literal("clear")
            .executes(ClipCommands::executeClear));

        // /bp clip info
        clip.then(CommandManager.literal("info")
            .executes(ClipCommands::executeInfo));

        // ========== CLIPBOARD HISTORY ==========

        // /bp clip history
        clip.then(CommandManager.literal("history")
            .executes(ClipCommands::executeHistoryList)
            // /bp clip history list
            .then(CommandManager.literal("list")
                .executes(ClipCommands::executeHistoryList))
            // /bp clip history undo
            .then(CommandManager.literal("undo")
                .executes(ClipCommands::executeHistoryUndo))
            // /bp clip history redo
            .then(CommandManager.literal("redo")
                .executes(ClipCommands::executeHistoryRedo))
            // /bp clip history slot <index>
            .then(CommandManager.literal("slot")
                .executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "clip", "history slot"))
                .then(CommandManager.argument("index", IntegerArgumentType.integer(0, 9))
                    .executes(ClipCommands::executeHistorySlot)))
            // /bp clip history clear
            .then(CommandManager.literal("clear")
                .executes(ClipCommands::executeHistoryClear)));

        // ========== CLIPBOARD APPLY ==========

        // /bp clip apply <operation>
        clip.then(CommandManager.literal("apply")
            .executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "clip", "apply"))
            // /bp clip apply hollow [thickness]
            .then(CommandManager.literal("hollow")
                .executes(ctx -> executeApplyHollow(ctx, 1))
                .then(CommandManager.argument("thickness", IntegerArgumentType.integer(1, 10))
                    .executes(ctx -> executeApplyHollow(ctx, IntegerArgumentType.getInteger(ctx, "thickness")))))
            // /bp clip apply center <pattern>
            .then(CommandManager.literal("center")
                .then(CommandManager.argument("pattern", PatternArgumentType.pattern())
                    .executes(ClipCommands::executeApplyCenter))));

        // Register the clip category
        parent.then(clip);
    }

    // ========== Basic Clipboard Operations ==========

    private static int[] getCenterCoords(CommandContext<ServerCommandSource> ctx) {
        try {
            int x = IntegerArgumentType.getInteger(ctx, "x");
            int y = IntegerArgumentType.getInteger(ctx, "y");
            int z = IntegerArgumentType.getInteger(ctx, "z");
            return new int[]{x, y, z};
        } catch (Exception e) {
            return null;
        }
    }

    private static int executeCopy(CommandContext<ServerCommandSource> ctx) {
        return BuildPaliCoreFabricMod.executeShapeCommand(ctx, "copy");
    }

    private static int executeCopyWithOptions(CommandContext<ServerCommandSource> ctx, boolean entities, boolean biomes) {
        StringBuilder cmd = new StringBuilder("copy");
        if (entities) cmd.append(" -e");
        if (biomes) cmd.append(" -b");
        return BuildPaliCoreFabricMod.executeShapeCommand(ctx, cmd.toString());
    }

    private static int executeCut(CommandContext<ServerCommandSource> ctx) {
        return BuildPaliCoreFabricMod.executeShapeCommand(ctx, "cut");
    }

    private static int executeCutWithOptions(CommandContext<ServerCommandSource> ctx, boolean entities, boolean biomes) {
        StringBuilder cmd = new StringBuilder("cut");
        if (entities) cmd.append(" -e");
        if (biomes) cmd.append(" -b");
        return BuildPaliCoreFabricMod.executeShapeCommand(ctx, cmd.toString());
    }

    private static int executePaste(CommandContext<ServerCommandSource> ctx, boolean ignoreAir, boolean atOrigin, boolean selectPasted) {
        StringBuilder cmd = new StringBuilder("paste");
        if (ignoreAir) cmd.append(" -a");
        if (atOrigin) cmd.append(" -o");
        if (selectPasted) cmd.append(" -s");
        return BuildPaliCoreFabricMod.executeShapeCommand(ctx, cmd.toString());
    }

    private static int executePasteNoUndo(CommandContext<ServerCommandSource> ctx) {
        return BuildPaliCoreFabricMod.executeShapeCommand(ctx, "paste -n");
    }

    // ========== Clipboard Transformation ==========

    private static int executeRotate(CommandContext<ServerCommandSource> ctx, String axis) {
        int angle = IntegerArgumentType.getInteger(ctx, "angle");
        return BuildPaliCoreFabricMod.executeShapeCommand(ctx, "rotate " + angle + " " + axis);
    }

    private static int executeFlip(CommandContext<ServerCommandSource> ctx, String direction) {
        return BuildPaliCoreFabricMod.executeShapeCommand(ctx, "flip " + direction);
    }

    // ========== Clipboard Info/Management ==========

    private static int executeClear(CommandContext<ServerCommandSource> ctx) {
        return BuildPaliCoreFabricMod.executeShapeCommand(ctx, "clearclipboard");
    }

    private static int executeInfo(CommandContext<ServerCommandSource> ctx) {
        return BuildPaliCoreFabricMod.executeShapeCommand(ctx, "clipboardinfo");
    }

    // ========== Clipboard History ==========

    private static int executeHistoryList(CommandContext<ServerCommandSource> ctx) {
        return BuildPaliCoreFabricMod.executeShapeCommand(ctx, "cliphistory list");
    }

    private static int executeHistoryUndo(CommandContext<ServerCommandSource> ctx) {
        return BuildPaliCoreFabricMod.executeShapeCommand(ctx, "cliphistory undo");
    }

    private static int executeHistoryRedo(CommandContext<ServerCommandSource> ctx) {
        return BuildPaliCoreFabricMod.executeShapeCommand(ctx, "cliphistory redo");
    }

    private static int executeHistorySlot(CommandContext<ServerCommandSource> ctx) {
        int slot = IntegerArgumentType.getInteger(ctx, "index");
        return BuildPaliCoreFabricMod.executeShapeCommand(ctx, "cliphistory slot " + slot);
    }

    private static int executeHistoryClear(CommandContext<ServerCommandSource> ctx) {
        return BuildPaliCoreFabricMod.executeShapeCommand(ctx, "cliphistory clear");
    }

    // ========== Clipboard Apply ==========

    private static int executeApplyHollow(CommandContext<ServerCommandSource> ctx, int thickness) {
        return BuildPaliCoreFabricMod.executeShapeCommand(ctx, "clipapply hollow " + thickness);
    }

    private static int executeApplyCenter(CommandContext<ServerCommandSource> ctx) {
        String pattern = PatternArgumentType.getPattern(ctx, "pattern");
        return BuildPaliCoreFabricMod.executeShapeCommand(ctx, "clipapply center " + pattern);
    }
}
