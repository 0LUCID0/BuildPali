package dev.buildpali.core.platform.fabric.v1_21_1.command.categories.clip;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.context.CommandContext;
import dev.buildpali.core.platform.fabric.v1_21_1.BuildPaliCoreFabricMod;
import dev.buildpali.core.platform.fabric.v1_21_1.command.argument.PatternArgumentType;
import dev.buildpali.core.platform.fabric.v1_21_1.service.ClipboardEngine;
import dev.buildpali.api.world.BlockPos3i;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.server.network.ServerPlayerEntity;

/**
 * Handles basic clipboard manipulation and delegations to ShapeCommands.
 */
public final class BasicClipboardActionHandler {
    private BasicClipboardActionHandler() {}

    public static int executeCopy(CommandContext<ServerCommandSource> ctx) {
        return runCopy(ctx, false);
    }

    /** Shared copy/cut entry point; reports the outcome to the player. */
    private static int runCopy(CommandContext<ServerCommandSource> ctx, boolean cut) {
        ServerCommandSource source = ctx.getSource();
        try {
            ServerPlayerEntity player = source.getPlayerOrThrow();
            int n = ClipboardEngine.copy(player, cut);
            if (n == ClipboardEngine.ERR_NO_SELECTION) {
                source.sendError(BuildPaliCoreFabricMod.msg("msg.clipboard.no_selection"));
                return 0;
            }
            if (n == ClipboardEngine.ERR_TOO_LARGE) {
                source.sendError(BuildPaliCoreFabricMod.msg("msg.clipboard.too_large"));
                return 0;
            }
            final int count = n;
            source.sendFeedback(() -> BuildPaliCoreFabricMod.msg(
                cut ? "msg.cut.success" : "msg.copy.success", "count", String.valueOf(count)), false);
            // Hand the client the copied blocks so the paste preview can draw them.
            // (The old path sent this from ShapeCommandExecutor's "copy" branch, which
            // this no longer goes through.)
            try {
                var cb = BuildPaliCoreFabricMod.getPlayerClipboard(player.getUuidAsString());
                if (cb != null) {
                    dev.buildpali.core.platform.fabric.v1_21_1.command.executor.ShapeBiomeGhostHelper
                        .sendClipboardGhostMapFromClipboard(player, cb);
                }
            } catch (Exception ignored) { }
            return 1;
        } catch (Exception e) {
            source.sendError(BuildPaliCoreFabricMod.msg("msg.error", "message", String.valueOf(e.getMessage())));
            return 0;
        }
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
        return runCopy(ctx, true);
    }

    public static int executeCutWithOptions(CommandContext<ServerCommandSource> ctx, boolean entities, boolean biomes) {
        StringBuilder cmd = new StringBuilder("cut");
        if (entities) cmd.append(" -e");
        if (biomes) cmd.append(" -b");
        return BuildPaliCoreFabricMod.executeShapeCommand(ctx, cmd.toString());
    }

    public static int executePaste(CommandContext<ServerCommandSource> ctx, boolean ignoreAir, boolean atOrigin, boolean selectPasted) {
        ServerCommandSource source = ctx.getSource();
        try {
            ServerPlayerEntity player = source.getPlayerOrThrow();
            BlockPos3i target = BlockPos3i.of(
                (int) Math.floor(player.getX()),
                (int) Math.floor(player.getY()),
                (int) Math.floor(player.getZ()));
            int n = ClipboardEngine.paste(player, target, ignoreAir);
            if (n == ClipboardEngine.ERR_NO_SELECTION) {
                source.sendError(BuildPaliCoreFabricMod.msg("msg.clipboard.empty"));
                return 0;
            }
            if (n == ClipboardEngine.ERR_TOO_LARGE) {
                source.sendError(BuildPaliCoreFabricMod.msg("msg.clipboard.too_large"));
                return 0;
            }
            final int count = n;
            source.sendFeedback(() -> BuildPaliCoreFabricMod.msg(
                "msg.paste.success", "count", String.valueOf(count)), false);
            EntityClipboardHandler.pasteEntities(ctx);
            return 1;
        } catch (Exception e) {
            source.sendError(BuildPaliCoreFabricMod.msg("msg.error", "message", String.valueOf(e.getMessage())));
            return 0;
        }
    }

    public static int executePasteNoUndo(CommandContext<ServerCommandSource> ctx) {
        return BuildPaliCoreFabricMod.executeShapeCommand(ctx, "paste -n");
    }

    public static int executeRotate(CommandContext<ServerCommandSource> ctx, String axis) {
        int angle = IntegerArgumentType.getInteger(ctx, "angle");
        ServerCommandSource source = ctx.getSource();
        try {
            int n = ClipboardEngine.rotate(source.getPlayerOrThrow(), angle);
            if (n < 0) {
                source.sendError(BuildPaliCoreFabricMod.msg("msg.clipboard.empty"));
                return 0;
            }
            final int deg = angle;
            source.sendFeedback(() -> BuildPaliCoreFabricMod.msg(
                "msg.rotate.success", "angle", String.valueOf(deg)), false);
            return 1;
        } catch (Exception e) {
            source.sendError(BuildPaliCoreFabricMod.msg("msg.error", "message", String.valueOf(e.getMessage())));
            return 0;
        }
    }

    public static int executeFlip(CommandContext<ServerCommandSource> ctx, String direction) {
        ServerCommandSource source = ctx.getSource();
        try {
            int n = ClipboardEngine.flip(source.getPlayerOrThrow(), direction);
            if (n < 0) {
                source.sendError(BuildPaliCoreFabricMod.msg("msg.clipboard.empty"));
                return 0;
            }
            source.sendFeedback(() -> BuildPaliCoreFabricMod.msg(
                "msg.flip.success", "axis", direction), false);
            return 1;
        } catch (Exception e) {
            source.sendError(BuildPaliCoreFabricMod.msg("msg.error", "message", String.valueOf(e.getMessage())));
            return 0;
        }
    }

    public static int executeClear(CommandContext<ServerCommandSource> ctx) {
        ServerCommandSource source = ctx.getSource();
        try {
            ServerPlayerEntity player = source.getPlayerOrThrow();
            BuildPaliCoreFabricMod.setPlayerClipboard(player.getUuidAsString(), null);
            source.sendFeedback(() -> BuildPaliCoreFabricMod.msg("msg.clipboard.cleared"), false);
            return 1;
        } catch (Exception e) {
            source.sendError(BuildPaliCoreFabricMod.msg("msg.error", "message", String.valueOf(e.getMessage())));
            return 0;
        }
    }

    public static int executeInfo(CommandContext<ServerCommandSource> ctx) {
        ServerCommandSource source = ctx.getSource();
        try {
            ServerPlayerEntity player = source.getPlayerOrThrow();
            int n = ClipboardEngine.size(player);
            if (n == 0) {
                source.sendFeedback(() -> BuildPaliCoreFabricMod.msg("msg.clipboard.empty"), false);
                return 1;
            }
            final int count = n;
            source.sendFeedback(() -> BuildPaliCoreFabricMod.msg(
                "msg.clipboard.info", "count", String.valueOf(count)), false);
            return 1;
        } catch (Exception e) {
            source.sendError(BuildPaliCoreFabricMod.msg("msg.error", "message", String.valueOf(e.getMessage())));
            return 0;
        }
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