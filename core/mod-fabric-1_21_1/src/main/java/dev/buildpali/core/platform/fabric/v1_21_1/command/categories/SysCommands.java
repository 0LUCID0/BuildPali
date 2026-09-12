package dev.buildpali.core.platform.fabric.v1_21_1.command.categories;

import java.util.Objects;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.suggestion.SuggestionProvider;
import net.minecraft.server.command.CommandManager;
import net.minecraft.server.command.ServerCommandSource;

import dev.buildpali.core.platform.fabric.v1_21_1.BuildPaliCoreFabricMod;
import dev.buildpali.core.platform.fabric.v1_21_1.command.CommandCategoryUtils;

public final class SysCommands {
    private SysCommands() {}

    private static int trace(com.mojang.brigadier.context.CommandContext<ServerCommandSource> ctx, Boolean on) {
        var player = ctx.getSource().getPlayer();
        if (player == null) return 0;
        boolean now = dev.buildpali.core.platform.fabric.v1_21_1.util.ActionTrace.set(player, on);
        player.sendMessage(dev.buildpali.core.platform.fabric.v1_21_1.BuildPaliCoreFabricMod.msg(now ? "msg.sys.trace.on" : "msg.sys.trace.off"), false);
        return 1;
    }

    public static void register(LiteralArgumentBuilder<ServerCommandSource> sys, CommandDispatcher<ServerCommandSource> dispatcher) {
        Objects.requireNonNull(dispatcher);

        String[] subs = new String[]{"limit", "config", "alias", "info", "help"};
        for (String sub : subs) {
            SuggestionProvider<ServerCommandSource> provider = (ctx, builder) -> {
                try {
                    String rem = builder.getRemaining();
                    String full = "bp sys " + sub + (rem.isEmpty() ? "" : " " + rem);
                    return CommandCategoryUtils.delegateSuggestions(dispatcher, full, ctx.getSource(), full.length());
                } catch (Exception e) {
                    return builder.buildFuture();
                }
            };

            LiteralArgumentBuilder<ServerCommandSource> lit = CommandManager.literal(sub)
                .executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "sys", sub))
                .then(CommandManager.argument("args", StringArgumentType.greedyString())
                    .suggests(provider)
                    .executes(ctx -> {
                        String args = StringArgumentType.getString(ctx, "args");
                        return BuildPaliCoreFabricMod.executeShapeCommand(ctx, "sys " + sub + (args == null || args.isEmpty() ? "" : " " + args));
                    })
                );
            sys.then(lit);
        }

        // /bp sys gui - Open GUI (placeholder)
        // /bp sys trace [on|off] — WorldEdit's /we trace: which handler took each click, and where
        sys.then(CommandManager.literal("trace")
            .executes(ctx -> trace(ctx, null))
            .then(CommandManager.literal("on").executes(ctx -> trace(ctx, true)))
            .then(CommandManager.literal("off").executes(ctx -> trace(ctx, false))));

        // /bp sys threads — FastAsyncWorldEdit's /threads: the JVM's threads and BuildPali's work queues
        sys.then(CommandManager.literal("threads")
            .executes(ctx -> {
                var threads = Thread.getAllStackTraces().keySet();
                long bp = threads.stream().filter(t -> t.getName().toLowerCase(java.util.Locale.ROOT).contains("buildpali")
                    || t.getName().startsWith("ForkJoinPool")).count();
                long running = threads.stream().filter(t -> t.getState() == Thread.State.RUNNABLE).count();
                var player = ctx.getSource().getPlayer();
                String queue = player == null ? "-" : String.valueOf(
                    dev.buildpali.core.platform.fabric.v1_21_1.command.PlayerWorkQueue.getOrCreate(player.getUuidAsString()).getQueuedCount());
                ctx.getSource().sendFeedback(() -> dev.buildpali.core.platform.fabric.v1_21_1.BuildPaliCoreFabricMod.msg("msg.sys.threads",
                    "total", String.valueOf(threads.size()), "running", String.valueOf(running), "workers", String.valueOf(bp),
                    "queue", queue), false);
                return 1;
            }));

        // /bp sys reload — WorldEdit's /we reload: the config file, read again
        sys.then(CommandManager.literal("reload")
            .executes(ctx -> {
                try {
                    var c = dev.buildpali.core.platform.fabric.v1_21_1.BuildPaliCoreFabricMod.reloadConfig();
                    ctx.getSource().sendFeedback(() -> dev.buildpali.core.platform.fabric.v1_21_1.BuildPaliCoreFabricMod.msg(
                        "msg.sys.reloaded", "distance", String.valueOf(c.getRayTraceDistance()),
                        "volume", String.valueOf(c.getMaxSelectionVolume())), false);
                    return 1;
                } catch (RuntimeException e) {
                    ctx.getSource().sendError(dev.buildpali.core.platform.fabric.v1_21_1.BuildPaliCoreFabricMod.msg(
                        "msg.error", "message", "Config reload failed: " + e.getMessage()));
                    return 0;
                }
            }));

        // /bp sys report — WorldEdit's /we report: versions, mods and your editing state, to a file
        sys.then(CommandManager.literal("report")
            .executes(ctx -> dev.buildpali.core.platform.fabric.v1_21_1.service.SysReport.write(ctx.getSource())));

        sys.then(CommandManager.literal("gui")
            .executes(ctx -> {
                ctx.getSource().sendFeedback(() -> BuildPaliCoreFabricMod.msg("msg.gui.not_available"), false);
                return 1;
            }));

        // /bp sys menu - alias for gui
        sys.then(CommandManager.literal("menu")
            .executes(ctx -> {
                ctx.getSource().sendFeedback(() -> BuildPaliCoreFabricMod.msg("msg.gui.not_available"), false);
                return 1;
            }));
    }
}
