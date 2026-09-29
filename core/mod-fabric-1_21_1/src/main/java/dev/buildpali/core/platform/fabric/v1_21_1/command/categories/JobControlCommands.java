package dev.buildpali.core.platform.fabric.v1_21_1.command.categories;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import net.minecraft.server.command.CommandManager;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.server.network.ServerPlayerEntity;
import dev.buildpali.core.platform.fabric.v1_21_1.BuildPaliCoreFabricMod;
import dev.buildpali.core.platform.fabric.v1_21_1.command.JobEta;
import dev.buildpali.core.platform.fabric.v1_21_1.command.PlayerWorkQueue;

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
 *
 * <p>Jobs run one at a time, in the order issued (as in WorldEdit), so there is no priority to
 * set: {@code job priority} was a route to an engine command that never existed.</p>
 */
public final class JobControlCommands {
    private JobControlCommands() {}

    public static void register(LiteralArgumentBuilder<ServerCommandSource> parent, CommandDispatcher<ServerCommandSource> dispatcher) {
        LiteralArgumentBuilder<ServerCommandSource> job = CommandManager.literal("job")
            .executes(ctx -> HelpCommands.showCategoryPage(ctx.getSource(), "job"));   // like sys alias/macro/args; status is job status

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

        parent.then(job);
    }

    // ========== Status/List ==========

    // These went through the edit queue to an engine command that never existed: status and
    // list waited behind the very job they were asked about, then said nothing.

    public static int handleStatus(CommandContext<ServerCommandSource> ctx) {
        return showJobs(ctx, false);
    }

    public static int handleList(CommandContext<ServerCommandSource> ctx) {
        return showJobs(ctx, true);
    }

    private static int showJobs(CommandContext<ServerCommandSource> ctx, boolean numbered) {
        ServerPlayerEntity player = ctx.getSource().getPlayer();
        if (player == null) return 0;
        PlayerWorkQueue queue = PlayerWorkQueue.getOrCreate(player.getUuidAsString());
        var jobs = queue.jobs();
        int waiting = queue.getQueuedCount();
        if (jobs.isEmpty() && waiting == 0) {
            ctx.getSource().sendFeedback(() -> BuildPaliCoreFabricMod.msg("job.none_active"), false);
            return 1;
        }
        ctx.getSource().sendFeedback(() -> BuildPaliCoreFabricMod.msg("job.status.header",
            "running", String.valueOf(jobs.size()), "waiting", String.valueOf(waiting)), false);
        var plan = JobEta.forPlayer(player.getUuidAsString());
        boolean first = true;
        for (var j : jobs) {
            String eta = first && !j.paused() && plan.runningLeftMs() != JobEta.UNKNOWN
                ? BuildPaliCoreFabricMod.getLocalizedString("job.eta.left", "time", JobEta.duration(plan.runningLeftMs()),
                    "clock", JobEta.clock(plan.runningLeftMs()))
                : "";
            first = false;
            ctx.getSource().sendFeedback(() -> BuildPaliCoreFabricMod.msg(j.paused() ? "job.status.entry.paused" : "job.status.entry",
                "number", numbered ? j.number() + ". " : "", "job", j.name(),
                "percent", String.valueOf((int) j.progress()),
                "completed", String.valueOf(j.completed()), "total", String.valueOf(j.total()), "eta", eta), false);
        }
        // the waiting ones: when each should start and be done (see JobEta for how)
        int position = 0;
        for (var q : plan.queued()) {
            String pos = String.valueOf(++position);
            if (q.finishesInMs() == JobEta.UNKNOWN) {
                ctx.getSource().sendFeedback(() -> BuildPaliCoreFabricMod.msg(
                    q.startsInMs() == JobEta.UNKNOWN ? "job.status.waiting.unknown" : "job.status.waiting.start_only",
                    "position", pos, "job", q.label(),
                    "start", q.startsInMs() == JobEta.UNKNOWN ? "" : JobEta.duration(q.startsInMs())), false);
            } else {
                ctx.getSource().sendFeedback(() -> BuildPaliCoreFabricMod.msg("job.status.waiting", "position", pos,
                    "job", q.label(), "start", JobEta.duration(q.startsInMs()),
                    "clock", JobEta.clock(q.finishesInMs())), false);
            }
        }
        return 1;
    }

    /** The running job {@code /bp sys job list} numbers {@code number}, or null (and the player is told). */
    private static PlayerWorkQueue.JobView jobNumbered(CommandContext<ServerCommandSource> ctx, PlayerWorkQueue queue) {
        int number = IntegerArgumentType.getInteger(ctx, "id");
        for (var j : queue.jobs()) {
            if (j.number() == number) return j;
        }
        ctx.getSource().sendError(BuildPaliCoreFabricMod.msg("job.no_such", "id", String.valueOf(number)));
        return null;
    }

    private static int byId(CommandContext<ServerCommandSource> ctx, String action) {
        ServerPlayerEntity player = ctx.getSource().getPlayer();
        if (player == null) return 0;
        PlayerWorkQueue queue = PlayerWorkQueue.getOrCreate(player.getUuidAsString());
        PlayerWorkQueue.JobView job = jobNumbered(ctx, queue);
        if (job == null) return 0;
        switch (action) {
            case "pause", "resume" -> {
                boolean pause = action.equals("pause");
                if (!queue.setPaused(job.id(), pause)) {
                    ctx.getSource().sendFeedback(() -> BuildPaliCoreFabricMod.msg(pause ? "job.none_active" : "job.none_paused"), false);
                    return 0;
                }
                ctx.getSource().sendFeedback(() -> BuildPaliCoreFabricMod.msg(pause ? "job.paused" : "job.resumed",
                    "count", job.number() + ". " + job.name()), false);
            }
            case "stop" -> {
                var r = queue.end(job.id(), true);
                ctx.getSource().sendFeedback(() -> BuildPaliCoreFabricMod.msg("job.stopped",
                    "count", String.valueOf(r.jobsStopped()), "blocks", String.valueOf(r.blocksChanged())), false);
            }
            default -> {
                queue.end(job.id(), false);
                ctx.getSource().sendFeedback(() -> BuildPaliCoreFabricMod.msg("job.cancelled",
                    "count", job.number() + ". " + job.name()), false);
            }
        }
        return 1;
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
                    "count", String.valueOf(result.jobsStopped()), "blocks", String.valueOf(result.blocksChanged())), false);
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
        return byId(ctx, "stop");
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
        return byId(ctx, "resume");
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
        return byId(ctx, "pause");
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
        return byId(ctx, "cancel");
    }
}
