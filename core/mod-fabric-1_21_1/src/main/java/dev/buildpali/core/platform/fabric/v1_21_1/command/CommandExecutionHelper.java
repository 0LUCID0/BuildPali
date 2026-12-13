package dev.buildpali.core.platform.fabric.v1_21_1.command;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.context.CommandContext;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.core.logic.edit.mask.MaskParser;
import dev.buildpali.core.platform.fabric.v1_21_1.command.executor.ShapeCommandExecutor;
import dev.buildpali.core.platform.fabric.v1_21_1.service.macro.ArgsService;
import dev.buildpali.core.platform.fabric.v1_21_1.service.macro.MacroService;
import dev.buildpali.core.platform.fabric.v1_21_1.service.ServerPreflightManager;
import net.minecraft.server.command.ServerCommandSource;
import dev.buildpali.core.platform.fabric.v1_21_1.BuildPaliCoreFabricMod;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Coordinates command preprocessing (macro recording, arg resolution) and execution preflight dispatch.
 */
public final class CommandExecutionHelper {

    private static final Logger LOG = LoggerFactory.getLogger("buildpali-command");

    private CommandExecutionHelper() {}

    public static String prepareCommand(ServerCommandSource source, String command) {
        try {
            var player = source.getPlayer();
            if (player != null) {
                String playerId = player.getUuidAsString();
                var macroService = MacroService.getInstance();
                if (macroService.isRecording(playerId)) {
                    macroService.recordCommand(playerId, command);
                }
                var resolved = ArgsService.getInstance().resolve(playerId, command);
                if (!resolved.unknown().isEmpty()) {
                    // a typo'd $name went on as written: say so (it failed later as a pattern no one could read)
                    source.sendFeedback(() -> BuildPaliCoreFabricMod.msg("args.unknown",
                        "names", String.join(", ", resolved.unknown())), false);
                }
                return resolved.command();
            }
        } catch (Exception failure) {
            LOG.debug("Macro recording or argument resolving failed", failure);
        }
        return command;
    }

    public static void recordCommand(ServerCommandSource source, String command) {
        try {
            var player = source.getPlayer();
            if (player != null) {
                String playerId = player.getUuidAsString();
                var macroService = MacroService.getInstance();
                if (macroService.isRecording(playerId)) {
                    macroService.recordCommand(playerId, command);
                }
            }
        } catch (Exception failure) {
            LOG.debug("Macro recording failed", failure);
        }
    }

    /** Resolves {@code $var} placeholders in a per-command {@code mask=} option and rejects syntax errors up front. */
    public static String prepareMask(ServerCommandSource source, String rawMask) {
        if (rawMask == null || rawMask.trim().isEmpty()) return null;
        String resolvedMask = rawMask.trim();
        try {
            var player = source.getPlayer();
            if (player != null) {
                var resolved = ArgsService.getInstance().resolve(player.getUuidAsString(), resolvedMask);
                if (!resolved.unknown().isEmpty()) {
                    source.sendFeedback(() -> BuildPaliCoreFabricMod.msg("args.unknown",
                        "names", String.join(", ", resolved.unknown())), false);
                }
                resolvedMask = resolved.command();
            }
        } catch (Exception failure) {
            LOG.debug("Mask argument resolving failed", failure);
        }
        try {
            MaskParser.parse(resolvedMask);
            return resolvedMask;
        } catch (Exception e) {
            source.sendError(BuildPaliCoreFabricMod.msg("msg.error", "message", e));
            return null;
        }
    }

    public static int executeShapeCommand(CommandContext<ServerCommandSource> ctx, String commandArgs) {
        return executeShapeCommand(ctx, commandArgs, (String) null);
    }

    public static int executeShapeCommand(CommandContext<ServerCommandSource> ctx, String commandArgs, String commandMask) {
        return executeShapeCommand(ctx, commandArgs, commandMask, (BlockPos3i[]) null);
    }

    public static int executeShapeCommand(CommandContext<ServerCommandSource> ctx, String commandArgs,
                                          String commandMask, BlockPos3i[] boxOverride) {
        final String command = prepareCommand(ctx.getSource(), withSeed(ctx, commandArgs));
        final boolean hasMask = commandMask != null && !commandMask.trim().isEmpty();
        final String mask = hasMask ? prepareMask(ctx.getSource(), commandMask) : null;
        if (hasMask && mask == null) return 0;
        // over the player's /bp system limit: held for /bp system job confirm
        if (ServerPreflightManager.holdOverLimit(ctx.getSource(), command, boxOverride,
                () -> ShapeCommandExecutor.executePrepared(ctx, command, null, boxOverride, mask, null))) {
            return Command.SINGLE_SUCCESS;
        }
        return ShapeCommandExecutor.executePrepared(ctx, command, null, boxOverride, mask, null);
    }

    /**
     * The command's {@code seed=} option, carried into the line the job runs (WorldEditCommands gives it to the
     * patterns); a line that already names a seed (noise) keeps its own.
     */
    static String withSeed(CommandContext<ServerCommandSource> ctx, String commandArgs) {
        String opts;
        try {
            opts = com.mojang.brigadier.arguments.StringArgumentType.getString(ctx,
                dev.buildpali.core.platform.fabric.v1_21_1.command.argument.OptionsArgument.NAME);
        } catch (IllegalArgumentException noOptions) {
            return commandArgs;
        }
        java.util.regex.Matcher m = SEED_OPTION.matcher(opts);
        if (!m.find() || SEED_OPTION.matcher(commandArgs).find()) return commandArgs;
        return commandArgs + " seed=" + m.group(1);
    }

    private static final java.util.regex.Pattern SEED_OPTION = java.util.regex.Pattern.compile("(?:^|\\s)seed=(\\S+)");

    public static int executeShapeCommand(CommandContext<ServerCommandSource> ctx, String commandArgs, Runnable onComplete) {
        commandArgs = prepareCommand(ctx.getSource(), withSeed(ctx, commandArgs));
        return ShapeCommandExecutor.execute(ctx, commandArgs, null, onComplete);
    }
}
