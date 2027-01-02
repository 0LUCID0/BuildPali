package dev.buildpali.ai.platform.fabric.v1_21_1.command.handlers;

import dev.buildpali.core.platform.fabric.v1_21_1.service.system.LocalizationService;
import com.mojang.brigadier.Command;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import dev.buildpali.ai.logic.pipeline.BuildModule;
import dev.buildpali.ai.logic.pipeline.PipelinePresets;
import net.minecraft.server.command.CommandManager;
import net.minecraft.server.command.ServerCommandSource;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

/**
 * Command registrations and handlers for /bp ai pipeline subcommands.
 */
public final class PipelineSubCommandHandler {

    private static final int DEFAULT_RECURSIVE_CYCLES = 5;
    private static final Pattern COMMA_PATTERN = Pattern.compile(",");

    private PipelineSubCommandHandler() {}

    public static void attach(LiteralArgumentBuilder<ServerCommandSource> aiNode) {
        aiNode.then(CommandManager.literal("pipeline")
                .executes(ctx -> {
                    sendPipelineHelp(ctx.getSource());
                    return Command.SINGLE_SUCCESS;
                })
                .then(CommandManager.literal("list").executes(PipelineSubCommandHandler::executePipelineList))
                .then(CommandManager.literal("run")
                        .then(CommandManager.argument("preset", StringArgumentType.word())
                                .suggests((c, b) -> { for (String n : PipelinePresets.names()) b.suggest(n); return b.buildFuture(); })
                                .then(CommandManager.argument("goal", StringArgumentType.greedyString())
                                        .executes(ctx -> executePipelineRun(ctx,
                                                StringArgumentType.getString(ctx, "preset"),
                                                StringArgumentType.getString(ctx, "goal"))))))
                .then(CommandManager.literal("rununtil")
                        .then(CommandManager.argument("preset", StringArgumentType.word())
                                .suggests((c, b) -> { for (String n : PipelinePresets.names()) b.suggest(n); return b.buildFuture(); })
                                // maxCycles before goal (see ModuleCommands.attach)
                                .then(CommandManager.argument("cycles", IntegerArgumentType.integer(1, 20))
                                        .then(CommandManager.argument("goal", StringArgumentType.greedyString())
                                                .executes(ctx -> executePipelineRunUntil(ctx,
                                                        StringArgumentType.getString(ctx, "preset"),
                                                        StringArgumentType.getString(ctx, "goal"),
                                                        IntegerArgumentType.getInteger(ctx, "cycles")))))
                                .then(CommandManager.argument("goal", StringArgumentType.greedyString())
                                        .executes(ctx -> executePipelineRunUntil(ctx,
                                                StringArgumentType.getString(ctx, "preset"),
                                                StringArgumentType.getString(ctx, "goal"),
                                                DEFAULT_RECURSIVE_CYCLES)))))
                .then(CommandManager.literal("define")
                        .then(CommandManager.argument("name", StringArgumentType.word())
                                .then(CommandManager.argument("csv", StringArgumentType.greedyString())
                                        .executes(ctx -> executePipelineDefine(ctx,
                                                StringArgumentType.getString(ctx, "name"),
                                                StringArgumentType.getString(ctx, "csv")))))));
    }

    public static void sendPipelineHelp(ServerCommandSource src) {
        src.sendFeedback(() -> LocalizationService.translated("ai.pipeline.usage.header"), false);
        src.sendFeedback(() -> LocalizationService.translated("ai.pipeline.usage.list"), false);
        src.sendFeedback(() -> LocalizationService.translated("ai.pipeline.usage.run"), false);
        src.sendFeedback(() -> LocalizationService.translated("ai.pipeline.usage.run_until"), false);
        src.sendFeedback(() -> LocalizationService.translated("ai.pipeline.usage.define"), false);
    }

    public static int executePipelineList(CommandContext<ServerCommandSource> ctx) {
        ServerCommandSource src = ctx.getSource();
        src.sendFeedback(() -> LocalizationService.translated("ai.pipeline.list_header", PipelinePresets.names().size()), false);
        for (String name : PipelinePresets.names()) {
            src.sendFeedback(() -> LocalizationService.translated("ai.pipeline.list_entry", name, PipelinePresets.get(name)), false);
        }
        return Command.SINGLE_SUCCESS;
    }

    public static int executePipelineRun(CommandContext<ServerCommandSource> ctx, String preset, String goal) {
        ServerCommandSource src = ctx.getSource();
        List<BuildModule> modules = PipelinePresets.resolve(preset);
        if (modules.isEmpty()) {
            src.sendError(LocalizationService.translated("ai.pipeline.unknown_preset", preset));
            return 0;
        }
        ModulePipelineExecutor.executePipelineCore(src, modules, goal, "pipeline:" + preset, 1);
        return Command.SINGLE_SUCCESS;
    }

    public static int executePipelineRunUntil(CommandContext<ServerCommandSource> ctx,
                                             String preset,
                                             String goal,
                                             int maxCycles) {
        ServerCommandSource src = ctx.getSource();
        List<BuildModule> modules = PipelinePresets.resolve(preset);
        if (modules.isEmpty()) {
            src.sendError(LocalizationService.translated("ai.pipeline.unknown_preset", preset));
            return 0;
        }
        ModulePipelineExecutor.executePipelineCore(src, modules, goal,
                "pipeline:" + preset + ":run-until", Math.max(1, maxCycles));
        return Command.SINGLE_SUCCESS;
    }

    public static int executePipelineDefine(CommandContext<ServerCommandSource> ctx, String name, String csv) {
        List<String> ids = new ArrayList<>();
        for (String part : COMMA_PATTERN.split(csv)) {
            String trimmed = part.trim();
            if (!trimmed.isEmpty()) ids.add(trimmed);
        }
        PipelinePresets.define(name, ids);
        ctx.getSource().sendFeedback(() -> LocalizationService.translated("ai.pipeline.registered", name, ids), false);
        return Command.SINGLE_SUCCESS;
    }
}
