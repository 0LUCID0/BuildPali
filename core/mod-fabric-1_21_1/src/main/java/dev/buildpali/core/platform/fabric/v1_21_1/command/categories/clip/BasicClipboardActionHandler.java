package dev.buildpali.core.platform.fabric.v1_21_1.command.categories.clip;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.context.CommandContext;
import dev.buildpali.core.platform.fabric.v1_21_1.BuildPaliCoreFabricMod;
import dev.buildpali.core.platform.fabric.v1_21_1.command.argument.PatternArgumentType;
import net.minecraft.server.command.ServerCommandSource;

/**
 * Handles basic clipboard manipulation and delegations to ShapeCommands.
 */
public final class BasicClipboardActionHandler {
    private BasicClipboardActionHandler() {}

    public static int executeCopy(CommandContext<ServerCommandSource> ctx) {
        return BuildPaliCoreFabricMod.executeShapeCommand(ctx, "copy");
    }

    public static int executeCopyWithOptions(CommandContext<ServerCommandSource> ctx, boolean entities, boolean biomes) {
        StringBuilder cmd = new StringBuilder("copy");
        if (entities) cmd.append(" -e");
        if (biomes) cmd.append(" -b");
        int result = BuildPaliCoreFabricMod.executeShapeCommand(ctx, cmd.toString());
        if (entities) EntityClipboardHandler.captureEntities(ctx);
        return result;
    }

    public static int executeCut(CommandContext<ServerCommandSource> ctx) {
        return BuildPaliCoreFabricMod.executeShapeCommand(ctx, "cut");
    }

    public static int executeCutWithOptions(CommandContext<ServerCommandSource> ctx, boolean entities, boolean biomes) {
        StringBuilder cmd = new StringBuilder("cut");
        if (entities) cmd.append(" -e");
        if (biomes) cmd.append(" -b");
        return BuildPaliCoreFabricMod.executeShapeCommand(ctx, cmd.toString());
    }

    public static int executePaste(CommandContext<ServerCommandSource> ctx, boolean ignoreAir, boolean atOrigin, boolean selectPasted) {
        StringBuilder cmd = new StringBuilder("paste");
        if (ignoreAir) cmd.append(" -a");
        if (atOrigin) cmd.append(" -o");
        if (selectPasted) cmd.append(" -s");
        int result = BuildPaliCoreFabricMod.executeShapeCommand(ctx, cmd.toString());
        EntityClipboardHandler.pasteEntities(ctx);
        return result;
    }

    public static int executePasteNoUndo(CommandContext<ServerCommandSource> ctx) {
        return BuildPaliCoreFabricMod.executeShapeCommand(ctx, "paste -n");
    }

    public static int executeRotate(CommandContext<ServerCommandSource> ctx, String axis) {
        int angle = IntegerArgumentType.getInteger(ctx, "angle");
        return BuildPaliCoreFabricMod.executeShapeCommand(ctx, "rotate " + angle + " " + axis);
    }

    public static int executeFlip(CommandContext<ServerCommandSource> ctx, String direction) {
        return BuildPaliCoreFabricMod.executeShapeCommand(ctx, "flip " + direction);
    }

    public static int executeClear(CommandContext<ServerCommandSource> ctx) {
        return BuildPaliCoreFabricMod.executeShapeCommand(ctx, "clearclipboard");
    }

    public static int executeInfo(CommandContext<ServerCommandSource> ctx) {
        return BuildPaliCoreFabricMod.executeShapeCommand(ctx, "clipboardinfo");
    }

    public static int executeHistoryList(CommandContext<ServerCommandSource> ctx) {
        return BuildPaliCoreFabricMod.executeShapeCommand(ctx, "cliphistory list");
    }

    public static int executeHistoryUndo(CommandContext<ServerCommandSource> ctx) {
        return BuildPaliCoreFabricMod.executeShapeCommand(ctx, "cliphistory undo");
    }

    public static int executeHistoryRedo(CommandContext<ServerCommandSource> ctx) {
        return BuildPaliCoreFabricMod.executeShapeCommand(ctx, "cliphistory redo");
    }

    public static int executeHistorySlot(CommandContext<ServerCommandSource> ctx) {
        int slot = IntegerArgumentType.getInteger(ctx, "index");
        return BuildPaliCoreFabricMod.executeShapeCommand(ctx, "cliphistory slot " + slot);
    }

    public static int executeHistoryClear(CommandContext<ServerCommandSource> ctx) {
        return BuildPaliCoreFabricMod.executeShapeCommand(ctx, "cliphistory clear");
    }

    public static int executeApplyHollow(CommandContext<ServerCommandSource> ctx, int thickness) {
        return BuildPaliCoreFabricMod.executeShapeCommand(ctx, "clipapply hollow " + thickness);
    }

    public static int executeApplyCenter(CommandContext<ServerCommandSource> ctx) {
        String pattern = PatternArgumentType.getPattern(ctx, "pattern");
        return BuildPaliCoreFabricMod.executeShapeCommand(ctx, "clipapply center " + pattern);
    }
}