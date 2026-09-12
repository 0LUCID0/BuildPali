package dev.buildpali.core.platform.fabric.v1_21_1.command.categories;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import net.minecraft.server.command.CommandManager;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.server.network.ServerPlayerEntity;
import dev.buildpali.core.platform.fabric.v1_21_1.BuildPaliCoreFabricMod;

/**
 * Job control commands - manage async block editing jobs.
 * Structure: /bp job <subcommand> ...
 *
 * Subcommands:
 * - status: Show current job queue status
 * - pause [id|all]: Pause job(s)
 * - resume [id|all]: Resume job(s)
 * - stop [id|all]: Stop job(s) and keep changes
 * - cancel [id|all]: Cancel job(s) and revert changes
 * - list: List all active jobs
 * - priority <id> <priority>: Set job priority
 */
public final class JobControlCommands {
    private JobControlCommands() {}

    public static void register(LiteralArgumentBuilder<ServerCommandSource> parent, CommandDispatcher<ServerCommandSource> dispatcher) {
        LiteralArgumentBuilder<ServerCommandSource> job = CommandManager.literal("job")
            .executes(JobControlCommands::handleStatus);

        // /bp job status
        job.then(CommandManager.literal("status")
            .executes(JobControlCommands::handleStatus));

        // /bp job list
        job.then(CommandManager.literal("list")
            .executes(JobControlCommands::handleList));

        // /bp job pause [all]
        job.then(CommandManager.literal("pause")
            .executes(JobControlCommands::handlePause)
            .then(CommandManager.literal("all")
                .executes(JobControlCommands::handlePauseAll))
            .then(CommandManager.argument("id", IntegerArgumentType.integer(1))
                .executes(JobControlCommands::handlePauseById)));

        // /bp job resume [all]
        job.then(CommandManager.literal("resume")
            .executes(JobControlCommands::handleResume)
            .then(CommandManager.literal("all")
                .executes(JobControlCommands::handleResumeAll))
            .then(CommandManager.argument("id", IntegerArgumentType.integer(1))
                .executes(JobControlCommands::handleResumeById)));

        // /bp job stop [all]
        job.then(CommandManager.literal("stop")
            .executes(JobControlCommands::handleStop)
            .then(CommandManager.literal("all")
                .executes(JobControlCommands::handleStopAll))
            .then(CommandManager.argument("id", IntegerArgumentType.integer(1))
                .executes(JobControlCommands::handleStopById)));

        // /bp job cancel [all]
        job.then(CommandManager.literal("cancel")
            .executes(JobControlCommands::handleCancel)
            .then(CommandManager.literal("all")
                .executes(JobControlCommands::handleCancelAll))
            .then(CommandManager.argument("id", IntegerArgumentType.integer(1))
                .executes(JobControlCommands::handleCancelById)));

        // /bp job priority <id> <priority>
        job.then(CommandManager.literal("priority")
            .executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "job", "priority"))
            .then(CommandManager.argument("id", IntegerArgumentType.integer(1))
                .then(CommandManager.argument("priority", IntegerArgumentType.integer(1, 10))
                    .executes(JobControlCommands::handlePriority))));

        parent.then(job);
    }

    // ========== Status/List ==========

    public static int handleStatus(CommandContext<ServerCommandSource> ctx) {
        return BuildPaliCoreFabricMod.executeShapeCommand(ctx, "queue status");
    }

    public static int handleList(CommandContext<ServerCommandSource> ctx) {
        return BuildPaliCoreFabricMod.executeShapeCommand(ctx, "queue list");
    }

    // ========== Stop ==========

    public static int handleStopAll(CommandContext<ServerCommandSource> ctx) {
        try {
            ServerPlayerEntity player = ctx.getSource().getPlayerOrThrow();
            String playerId = player.getUuidAsString();
            var result = BuildPaliCoreFabricMod.stopAllJobs(playerId);
            if (result.jobsStopped() > 0) {
                ctx.getSource().sendFeedback(() -> BuildPaliCoreFabricMod.msg("job.stopped.all",
                    "count", String.valueOf(result.jobsStopped()),
                    "blocks", String.valueOf(result.blocksChanged())), false);
            } else {
                ctx.getSource().sendFeedback(() -> BuildPaliCoreFabricMod.msg("job.none_active"), false);
            }
            return 1;
        } catch (Exception e) {
            ctx.getSource().sendError(BuildPaliCoreFabricMod.msg("msg.error", "message", e.getMessage()));
            return 0;
        }
    }

    public static int handleStop(CommandContext<ServerCommandSource> ctx) {
        try {
            ServerPlayerEntity player = ctx.getSource().getPlayerOrThrow();
            String playerId = player.getUuidAsString();
            var result = BuildPaliCoreFabricMod.stopCurrentJob(playerId);
            if (result.jobsStopped() > 0) {
                ctx.getSource().sendFeedback(() -> BuildPaliCoreFabricMod.msg("job.stopped",
                    "blocks", String.valueOf(result.blocksChanged())), false);
            } else {
                ctx.getSource().sendFeedback(() -> BuildPaliCoreFabricMod.msg("job.none_active"), false);
            }
            return 1;
        } catch (Exception e) {
            ctx.getSource().sendError(BuildPaliCoreFabricMod.msg("msg.error", "message", e.getMessage()));
            return 0;
        }
    }

    public static int handleStopById(CommandContext<ServerCommandSource> ctx) {
        int id = IntegerArgumentType.getInteger(ctx, "id");
        return BuildPaliCoreFabricMod.executeShapeCommand(ctx, "queue stop " + id);
    }

    // ========== Resume ==========

    public static int handleResumeAll(CommandContext<ServerCommandSource> ctx) {
        try {
            ServerPlayerEntity player = ctx.getSource().getPlayerOrThrow();
            String playerId = player.getUuidAsString();
            int resumed = BuildPaliCoreFabricMod.resumeAllJobs(playerId);
            if (resumed > 0) {
                ctx.getSource().sendFeedback(() -> BuildPaliCoreFabricMod.msg("job.resumed.all",
                    "count", String.valueOf(resumed)), false);
            } else {
                ctx.getSource().sendFeedback(() -> BuildPaliCoreFabricMod.msg("job.none_paused"), false);
            }
            return 1;
        } catch (Exception e) {
            ctx.getSource().sendError(BuildPaliCoreFabricMod.msg("msg.error", "message", e.getMessage()));
            return 0;
        }
    }

    public static int handleResume(CommandContext<ServerCommandSource> ctx) {
        try {
            ServerPlayerEntity player = ctx.getSource().getPlayerOrThrow();
            String playerId = player.getUuidAsString();
            int resumed = BuildPaliCoreFabricMod.resumeCurrentJob(playerId);
            if (resumed > 0) {
                ctx.getSource().sendFeedback(() -> BuildPaliCoreFabricMod.msg("job.resumed", "count", String.valueOf(resumed)), false);
            } else {
                ctx.getSource().sendFeedback(() -> BuildPaliCoreFabricMod.msg("job.none_paused"), false);
            }
            return 1;
        } catch (Exception e) {
            ctx.getSource().sendError(BuildPaliCoreFabricMod.msg("msg.error", "message", e.getMessage()));
            return 0;
        }
    }

    public static int handleResumeById(CommandContext<ServerCommandSource> ctx) {
        int id = IntegerArgumentType.getInteger(ctx, "id");
        return BuildPaliCoreFabricMod.executeShapeCommand(ctx, "queue resume " + id);
    }

    // ========== Pause ==========

    public static int handlePauseAll(CommandContext<ServerCommandSource> ctx) {
        try {
            ServerPlayerEntity player = ctx.getSource().getPlayerOrThrow();
            String playerId = player.getUuidAsString();
            int paused = BuildPaliCoreFabricMod.pauseAllJobs(playerId);
            if (paused > 0) {
                ctx.getSource().sendFeedback(() -> BuildPaliCoreFabricMod.msg("job.paused.all",
                    "count", String.valueOf(paused)), false);
            } else {
                ctx.getSource().sendFeedback(() -> BuildPaliCoreFabricMod.msg("job.none_active"), false);
            }
            return 1;
        } catch (Exception e) {
            ctx.getSource().sendError(BuildPaliCoreFabricMod.msg("msg.error", "message", e.getMessage()));
            return 0;
        }
    }

    public static int handlePause(CommandContext<ServerCommandSource> ctx) {
        try {
            ServerPlayerEntity player = ctx.getSource().getPlayerOrThrow();
            String playerId = player.getUuidAsString();
            int paused = BuildPaliCoreFabricMod.pauseCurrentJob(playerId);
            if (paused > 0) {
                ctx.getSource().sendFeedback(() -> BuildPaliCoreFabricMod.msg("job.paused", "count", String.valueOf(paused)), false);
            } else {
                ctx.getSource().sendFeedback(() -> BuildPaliCoreFabricMod.msg("job.none_active"), false);
            }
            return 1;
        } catch (Exception e) {
            ctx.getSource().sendError(BuildPaliCoreFabricMod.msg("msg.error", "message", e.getMessage()));
            return 0;
        }
    }

    public static int handlePauseById(CommandContext<ServerCommandSource> ctx) {
        int id = IntegerArgumentType.getInteger(ctx, "id");
        return BuildPaliCoreFabricMod.executeShapeCommand(ctx, "queue pause " + id);
    }

    // ========== Cancel ==========

    public static int handleCancelAll(CommandContext<ServerCommandSource> ctx) {
        try {
            ServerPlayerEntity player = ctx.getSource().getPlayerOrThrow();
            String playerId = player.getUuidAsString();
            int cancelled = BuildPaliCoreFabricMod.cancelAllJobs(playerId);
            if (cancelled > 0) {
                ctx.getSource().sendFeedback(() -> BuildPaliCoreFabricMod.msg("job.cancelled.all",
                    "count", String.valueOf(cancelled)), false);
            } else {
                ctx.getSource().sendFeedback(() -> BuildPaliCoreFabricMod.msg("job.none_active"), false);
            }
            return 1;
        } catch (Exception e) {
            ctx.getSource().sendError(BuildPaliCoreFabricMod.msg("msg.error", "message", e.getMessage()));
            return 0;
        }
    }

    public static int handleCancel(CommandContext<ServerCommandSource> ctx) {
        try {
            ServerPlayerEntity player = ctx.getSource().getPlayerOrThrow();
            String playerId = player.getUuidAsString();
            int cancelled = BuildPaliCoreFabricMod.cancelCurrentJob(playerId);
            if (cancelled > 0) {
                ctx.getSource().sendFeedback(() -> BuildPaliCoreFabricMod.msg("job.cancelled", "count", String.valueOf(cancelled)), false);
            } else {
                ctx.getSource().sendFeedback(() -> BuildPaliCoreFabricMod.msg("job.none_active"), false);
            }
            return 1;
        } catch (Exception e) {
            ctx.getSource().sendError(BuildPaliCoreFabricMod.msg("msg.error", "message", e.getMessage()));
            return 0;
        }
    }

    public static int handleCancelById(CommandContext<ServerCommandSource> ctx) {
        int id = IntegerArgumentType.getInteger(ctx, "id");
        return BuildPaliCoreFabricMod.executeShapeCommand(ctx, "queue cancel " + id);
    }

    // ========== Priority ==========

    public static int handlePriority(CommandContext<ServerCommandSource> ctx) {
        int id = IntegerArgumentType.getInteger(ctx, "id");
        int priority = IntegerArgumentType.getInteger(ctx, "priority");
        return BuildPaliCoreFabricMod.executeShapeCommand(ctx, "queue priority " + id + " " + priority);
    }
}
