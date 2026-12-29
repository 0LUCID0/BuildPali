package dev.buildpali.core.platform.fabric.v1_21_1.command;

import java.util.function.ToIntFunction;
import java.util.function.IntSupplier;
import com.mojang.brigadier.Command;
import com.mojang.brigadier.context.CommandContext;

import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.core.logic.edit.mask.MaskParser;
import dev.buildpali.core.platform.fabric.v1_21_1.command.executor.ShapeCommandExecutor;

import dev.buildpali.core.platform.fabric.v1_21_1.service.macro.MacroService;
import dev.buildpali.core.platform.fabric.v1_21_1.service.ServerPreflightManager;
import net.minecraft.server.command.ServerCommandSource;
import dev.buildpali.core.platform.fabric.v1_21_1.BuildPaliCoreFabricMod;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Runs edit commands: records them for a macro, checks their mask, holds the ones over the player's limit.
 */
public final class CommandExecutionHelper {

    private static final Logger LOG = LoggerFactory.getLogger("buildpali-command");

    private CommandExecutionHelper() {}

    /** A recording macro gets the line as it was written, so {@code $name}s are read again when it plays. */
    private static void record(CommandContext<ServerCommandSource> ctx, String commandArgs) {
        String written = LineVariables.written(ctx.getInput());
        recordCommand(ctx.getSource(), written != null ? written : commandArgs);
    }

    public static void recordCommand(ServerCommandSource source, String command) {
        try {
            var player = source.getPlayer();
            if (player != null) {
                String playerId = player.getUuidAsString();
                var macroService = MacroService.getInstance();
                if (macroService.isRecording(playerId) && LineRuns.recordsNow()) {
                    macroService.recordCommand(playerId, command);
                }
            }
        } catch (Exception failure) {
            LOG.debug("Macro recording failed", failure);
        }
    }

    /** Rejects syntax errors of a per-command {@code mask=} option up front (its variables are filled with the line). */
    public static String prepareMask(ServerCommandSource source, String rawMask) {
        if (rawMask == null || rawMask.trim().isEmpty()) return null;
        String mask = rawMask.trim();
        try {
            MaskParser.parse(mask);
            return mask;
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
        return executeShapeCommand(ctx, commandArgs, commandMask, boxOverride, IntSupplier::getAsInt);
    }

    /** With {@code around} running the edit it is given among steps of its own, also when the edit waits for a confirm. */
    public static int executeShapeCommand(CommandContext<ServerCommandSource> ctx, String commandArgs,
                                          String commandMask, BlockPos3i[] boxOverride, ToIntFunction<IntSupplier> around) {
        record(ctx, commandArgs);
        final String command = withSeed(ctx, commandArgs);
        final boolean hasMask = commandMask != null && !commandMask.trim().isEmpty();
        final String mask = hasMask ? prepareMask(ctx.getSource(), commandMask) : null;
        if (hasMask && mask == null) return 0;
        IntSupplier edit = () -> around.applyAsInt(() -> ShapeCommandExecutor.executePrepared(ctx, command, null, boxOverride, mask, null));
        // over the player's /bp system limit: held for /bp system job confirm
        if (ServerPreflightManager.holdOverLimit(ctx.getSource(), command, boxOverride, edit::getAsInt)) {
            return Command.SINGLE_SUCCESS;
        }
        return edit.getAsInt();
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
        record(ctx, commandArgs);
        return ShapeCommandExecutor.execute(ctx, withSeed(ctx, commandArgs), null, onComplete);
    }
}
