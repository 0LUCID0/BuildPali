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
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.context.StringRange;
import com.mojang.brigadier.suggestion.Suggestion;
import com.mojang.brigadier.suggestion.Suggestions;
import dev.buildpali.core.platform.fabric.v1_21_1.command.PlayerWorkQueue;
import dev.buildpali.core.platform.fabric.v1_21_1.service.macro.CommandScripts;
import dev.buildpali.core.platform.fabric.v1_21_1.service.system.SysConfig;
import dev.buildpali.core.platform.fabric.v1_21_1.service.system.SysReport;
import dev.buildpali.core.platform.fabric.v1_21_1.util.ActionTrace;
import net.minecraft.command.CommandSource;
import java.util.Locale;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Registers the /bp sys system commands: info, status, config reload, GUI, tutorial and tips, tracing and bridge connection.
 */
public final class SysCommands {
    private SysCommands() {}

    /** /bp sys cs run (name given) or again (name null). */
    private static int runScript(CommandContext<ServerCommandSource> ctx,
                                 CommandDispatcher<ServerCommandSource> dispatcher, String name, String args) {
        var player = ctx.getSource().getPlayer();
        if (player == null) return 0;
        String[] a = args == null || args.isBlank() ? new String[0] : args.trim().split("\\s+");
        int ran = name == null
            ? CommandScripts.again(player, dispatcher, a)
            : CommandScripts.run(player, dispatcher, name, a);
        return ran >= 0 ? 1 : 0;
    }

    /** msg.sys.tip.1 .. msg.sys.tip.TIPS in the lang files. */
    private static final int TIPS = 10;

    private static int trace(CommandContext<ServerCommandSource> ctx, Boolean on) {
        var player = ctx.getSource().getPlayer();
        if (player == null) return 0;
        boolean now = ActionTrace.set(player, on);
        player.sendMessage(BuildPaliCoreFabricMod.msg(now ? "msg.sys.trace.on" : "msg.sys.trace.off"), false);
        return 1;
    }

    /** {@code s}, made for another command line, moved {@code shift} characters to fit {@code input}. */
    private static Suggestions shifted(Suggestions s, String input, int shift) {
        if (s.isEmpty()) return s;
        return Suggestions.create(input, s.getList().stream()
            .map(x -> new Suggestion(StringRange.between(
                x.getRange().getStart() + shift, x.getRange().getEnd() + shift), x.getText(), x.getTooltip()))
            .toList());
    }

    public static void register(LiteralArgumentBuilder<ServerCommandSource> sys, CommandDispatcher<ServerCommandSource> dispatcher) {
        Objects.requireNonNull(dispatcher);

        // /bp sys limit|help [args] — the same as /bp util limit and /bp help. These (and config,
        // info, alias) sent "sys <sub> <args>" to an engine command that never existed.
        String[][] mirrors = {{"limit", "bp util limit"}, {"help", "bp help"}};
        for (String[] m : mirrors) {
            String target = m[1];
            SuggestionProvider<ServerCommandSource> provider = (ctx, builder) -> {
                try {
                    String full = target + " " + builder.getRemaining();
                    int shift = builder.getStart() - (target.length() + 1);   // from full's offsets to the typed line's
                    return CommandCategoryUtils.delegateSuggestions(dispatcher, full, ctx.getSource(), full.length())
                        .thenApply(s -> shifted(s, builder.getInput(), shift));
                } catch (Exception e) {
                    return builder.buildFuture();
                }
            };
            sys.then(CommandManager.literal(m[0])
                .executes(ctx -> dispatcher.execute(target, ctx.getSource()))
                .then(CommandManager.argument("args", StringArgumentType.greedyString())
                    .suggests(provider)
                    .executes(ctx -> dispatcher.execute(target + " " + StringArgumentType.getString(ctx, "args"), ctx.getSource()))));
        }

        // /bp sys config [key] [value] — the settings in config/buildpali-core.json: all, one, or one set
        sys.then(CommandManager.literal("config")
            .executes(ctx -> SysConfig.run(ctx.getSource(), null, null))
            .then(CommandManager.argument("key", StringArgumentType.word())
                .suggests((ctx, builder) -> CommandSource.suggestMatching(
                    SysConfig.keys(), builder))
                .executes(ctx -> SysConfig.run(ctx.getSource(),
                    StringArgumentType.getString(ctx, "key"), null))
                .then(CommandManager.argument("value", StringArgumentType.greedyString())
                    .executes(ctx -> SysConfig.run(ctx.getSource(),
                        StringArgumentType.getString(ctx, "key"), StringArgumentType.getString(ctx, "value"))))));

        // /bp sys cs run <name> [args] | again [args] | list — WorldEdit's /cs and /.s, as scripts of /bp commands
        //     (buildpali/scripts/<name>.bps; $1..$9, $*, $x $y $z) rather than JavaScript
        sys.then(CommandManager.literal("cs")
            .then(CommandManager.literal("list")
                .executes(ctx -> {
                    var names = CommandScripts.list();
                    ctx.getSource().sendFeedback(() -> BuildPaliCoreFabricMod.msg(names.isEmpty() ? "msg.script.list.empty" : "msg.script.list",
                        "names", String.join(", ", names)), false);
                    return 1;
                }))
            .then(CommandManager.literal("run")
                .then(CommandManager.argument("name", StringArgumentType.word())
                    .suggests((ctx, b) -> CommandSource.suggestMatching(
                        CommandScripts.list(), b))
                    .executes(ctx -> runScript(ctx, dispatcher, StringArgumentType.getString(ctx, "name"), ""))
                    .then(CommandManager.argument("args", StringArgumentType.greedyString())
                        .executes(ctx -> runScript(ctx, dispatcher, StringArgumentType.getString(ctx, "name"),
                            StringArgumentType.getString(ctx, "args"))))))
            .then(CommandManager.literal("again")
                .executes(ctx -> runScript(ctx, dispatcher, null, ""))
                .then(CommandManager.argument("args", StringArgumentType.greedyString())
                    .executes(ctx -> runScript(ctx, dispatcher, null, StringArgumentType.getString(ctx, "args"))))));

        // /bp sys tips — FastAsyncWorldEdit's /tips: one of BuildPali's tips, at random
        sys.then(CommandManager.literal("tips")
            .executes(ctx -> {
                int n = ThreadLocalRandom.current().nextInt(TIPS) + 1;
                ctx.getSource().sendFeedback(() -> BuildPaliCoreFabricMod.msg("msg.sys.tip." + n), false);
                return 1;
            }));

        // /bp sys info — WorldEdit's /we version: versions, memory and the edits running
        sys.then(CommandManager.literal("info")
            .executes(ctx -> SysConfig.info(ctx.getSource())));

        // /bp sys gui [open [screen]] — Opens the BuildPali editor or a specific screen id
        sys.then(CommandManager.literal("gui")
            .executes(ctx -> {
                ctx.getSource().sendFeedback(() -> BuildPaliCoreFabricMod.msg("msg.sys.gui_open", "screen", "editor"), false);
                return 1;
            })
            .then(CommandManager.literal("open")
                .executes(ctx -> {
                    ctx.getSource().sendFeedback(() -> BuildPaliCoreFabricMod.msg("msg.sys.gui_open", "screen", "editor"), false);
                    return 1;
                })
                .then(CommandManager.argument("screen", StringArgumentType.word())
                    .executes(ctx -> {
                        String screenId = StringArgumentType.getString(ctx, "screen");
                        ctx.getSource().sendFeedback(() -> BuildPaliCoreFabricMod.msg("msg.sys.gui_open", "screen", screenId), false);
                        return 1;
                    })))
            .then(CommandManager.literal("tutorial")
                .executes(ctx -> {
                    ctx.getSource().sendFeedback(() -> BuildPaliCoreFabricMod.msg("msg.sys.gui_open", "screen", "tutorial"), false);
                    return 1;
                })
                .then(CommandManager.argument("part", StringArgumentType.word())
                    .executes(ctx -> {
                        String part = StringArgumentType.getString(ctx, "part");
                        ctx.getSource().sendFeedback(() -> BuildPaliCoreFabricMod.msg("msg.sys.gui_open", "screen", "tutorial." + part), false);
                        return 1;
                    }))));
        // /bp sys trace [on|off] — WorldEdit's /we trace: which handler took each click, and where
        sys.then(CommandManager.literal("trace")
            .executes(ctx -> trace(ctx, null))
            .then(CommandManager.literal("on").executes(ctx -> trace(ctx, true)))
            .then(CommandManager.literal("off").executes(ctx -> trace(ctx, false))));

        // /bp sys threads — FastAsyncWorldEdit's /threads: the JVM's threads and BuildPali's work queues
        sys.then(CommandManager.literal("threads")
            .executes(ctx -> {
                var threads = Thread.getAllStackTraces().keySet();
                long bp = threads.stream().filter(t -> t.getName().toLowerCase(Locale.ROOT).contains("buildpali")
                    || t.getName().startsWith("ForkJoinPool")).count();
                long running = threads.stream().filter(t -> t.getState() == Thread.State.RUNNABLE).count();
                var player = ctx.getSource().getPlayer();
                String queue = player == null ? "-" : String.valueOf(
                    PlayerWorkQueue.getOrCreate(player.getUuidAsString()).getQueuedCount());
                ctx.getSource().sendFeedback(() -> BuildPaliCoreFabricMod.msg("msg.sys.threads",
                    "total", String.valueOf(threads.size()), "running", String.valueOf(running), "workers", String.valueOf(bp),
                    "queue", queue), false);
                return 1;
            }));

        // /bp sys reload — WorldEdit's /we reload: the config file, read again
        sys.then(CommandManager.literal("reload")
            .executes(ctx -> {
                try {
                    var c = BuildPaliCoreFabricMod.reloadConfig();
                    ctx.getSource().sendFeedback(() -> BuildPaliCoreFabricMod.msg(
                        "msg.sys.reloaded", "distance", String.valueOf(c.getRayTraceDistance()),
                        "volume", String.valueOf(c.getMaxSelectionVolume())), false);
                    return 1;
                } catch (RuntimeException e) {
                    ctx.getSource().sendError(BuildPaliCoreFabricMod.msg(
                        "msg.error", "message", BuildPaliCoreFabricMod.getLocalizedString("msg.config.reload_failed", "detail", e)));
                    return 0;
                }
            }));

        // /bp sys report — WorldEdit's /we report: versions, mods and your editing state, to a file
        sys.then(CommandManager.literal("report")
            .executes(ctx -> SysReport.write(ctx.getSource())));

        // /bp sys menu - alias for gui
        sys.then(CommandManager.literal("menu")
            .executes(ctx -> {
                ctx.getSource().sendFeedback(() -> BuildPaliCoreFabricMod.msg("msg.sys.gui_open", "screen", "editor"), false);
                return 1;
            }));

        // /bp sys bridge connect [url] | disconnect | status — runtime external WebSocket bridge control
        LiteralArgumentBuilder<ServerCommandSource> bridgeCmd = CommandManager.literal("bridge");
        bridgeCmd.then(CommandManager.literal("connect")
            .executes(ctx -> {
                boolean ok = BuildPaliCoreFabricMod.startBridge(null);
                ctx.getSource().sendFeedback(() -> BuildPaliCoreFabricMod.msg(
                    ok ? "msg.sys.bridge.connected" : "msg.sys.bridge.failed",
                    "url", "ws://localhost:3000"), false);
                return ok ? 1 : 0;
            })
            .then(CommandManager.argument("url", StringArgumentType.greedyString())
                .executes(ctx -> {
                    String url = StringArgumentType.getString(ctx, "url");
                    boolean ok = BuildPaliCoreFabricMod.startBridge(url);
                    ctx.getSource().sendFeedback(() -> BuildPaliCoreFabricMod.msg(
                        ok ? "msg.sys.bridge.connected" : "msg.sys.bridge.failed",
                        "url", url), false);
                    return ok ? 1 : 0;
                })));
        bridgeCmd.then(CommandManager.literal("disconnect")
            .executes(ctx -> {
                BuildPaliCoreFabricMod.stopBridge();
                ctx.getSource().sendFeedback(() -> BuildPaliCoreFabricMod.msg("msg.sys.bridge.disconnected"), false);
                return 1;
            }));
        bridgeCmd.then(CommandManager.literal("status")
            .executes(ctx -> {
                boolean connected = BuildPaliCoreFabricMod.isBridgeConnected();
                String url = BuildPaliCoreFabricMod.getBridgeUrl();
                ctx.getSource().sendFeedback(() -> BuildPaliCoreFabricMod.msg(
                    connected ? "msg.sys.bridge.status.on" : "msg.sys.bridge.status.off",
                    "url", url == null ? "-" : url), false);
                return 1;
            }));
        bridgeCmd.executes(ctx -> {
            boolean connected = BuildPaliCoreFabricMod.isBridgeConnected();
            String url = BuildPaliCoreFabricMod.getBridgeUrl();
            ctx.getSource().sendFeedback(() -> BuildPaliCoreFabricMod.msg(
                connected ? "msg.sys.bridge.status.on" : "msg.sys.bridge.status.off",
                "url", url == null ? "-" : url), false);
            return 1;
        });
        sys.then(bridgeCmd);
    }
}
