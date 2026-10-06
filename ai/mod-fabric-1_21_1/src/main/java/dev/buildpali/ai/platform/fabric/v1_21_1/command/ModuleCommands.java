package dev.buildpali.ai.platform.fabric.v1_21_1.command;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import dev.buildpali.ai.logic.pipeline.BuildModule;
import dev.buildpali.ai.logic.pipeline.ModuleRegistry;
import dev.buildpali.ai.platform.fabric.v1_21_1.command.handlers.ModulePipelineExecutor;
import dev.buildpali.ai.platform.fabric.v1_21_1.command.handlers.PipelineSubCommandHandler;
import dev.buildpali.ai.platform.fabric.v1_21_1.command.handlers.PromptsSubCommandHandler;
import net.minecraft.server.command.CommandManager;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.text.Text;

import java.util.Collections;
import java.util.List;

/**
 * /bp ai module ... 와 /bp ai pipeline ... 명령을 등록한다.
 *
 * <p>기존 /bp ai agent 등은 그대로 유지되며, 본 어댑터는 ai/logic의
 * {@link dev.buildpali.ai.logic.pipeline.BuildPipeline} 오케스트레이터를 호출한다.
 */
public final class ModuleCommands {

    private static final int DEFAULT_RECURSIVE_CYCLES = 5;

    private ModuleCommands() {}

    /** AiCommands.register 내부에서 호출하여 ai 노드에 서브커맨드를 추가. */
    public static void attach(LiteralArgumentBuilder<ServerCommandSource> aiNode) {

        // /bp ai module list
        // /bp ai module info <id>
        // /bp ai module run <id> <subGoal>
        aiNode.then(CommandManager.literal("module")
                .executes(ctx -> {
                    sendModuleHelp(ctx.getSource());
                    return Command.SINGLE_SUCCESS;
                })
                .then(CommandManager.literal("list").executes(ModuleCommands::executeModuleList))
                .then(CommandManager.literal("info")
                        .then(CommandManager.argument("id", StringArgumentType.word())
                                .suggests((c, b) -> { for (String id : ModuleRegistry.ids()) b.suggest(id); return b.buildFuture(); })
                                .executes(ctx -> executeModuleInfo(ctx, StringArgumentType.getString(ctx, "id")))))
                .then(CommandManager.literal("run")
                        .then(CommandManager.argument("id", StringArgumentType.word())
                                .suggests((c, b) -> { for (String id : ModuleRegistry.ids()) b.suggest(id); return b.buildFuture(); })
                                .then(CommandManager.argument("goal", StringArgumentType.greedyString())
                                        .executes(ctx -> executeModuleRun(ctx,
                                                StringArgumentType.getString(ctx, "id"),
                                                StringArgumentType.getString(ctx, "goal"))))))
                .then(CommandManager.literal("run-until")
                        .then(CommandManager.argument("id", StringArgumentType.word())
                                .suggests((c, b) -> { for (String id : ModuleRegistry.ids()) b.suggest(id); return b.buildFuture(); })
                                // maxCycles before goal: Brigadier keeps the first branch that reads the whole line, so a greedy
                                // goal registered first took "3 build ..." whole and maxCycles was never used
                                .then(CommandManager.argument("maxCycles", IntegerArgumentType.integer(1, 20))
                                        .then(CommandManager.argument("goal", StringArgumentType.greedyString())
                                                .executes(ctx -> executeModuleRunUntil(ctx,
                                                        StringArgumentType.getString(ctx, "id"),
                                                        StringArgumentType.getString(ctx, "goal"),
                                                        IntegerArgumentType.getInteger(ctx, "maxCycles")))))
                                .then(CommandManager.argument("goal", StringArgumentType.greedyString())
                                        .executes(ctx -> executeModuleRunUntil(ctx,
                                                StringArgumentType.getString(ctx, "id"),
                                                StringArgumentType.getString(ctx, "goal"),
                                                DEFAULT_RECURSIVE_CYCLES))))));

        // /bp ai pipeline ...
        PipelineSubCommandHandler.attach(aiNode);

        // /bp ai prompts [list | reload | show <id> | reset <id>]
        aiNode.then(CommandManager.literal("prompts")
                .executes(ctx -> {
                    sendPromptsHelp(ctx.getSource());
                    return Command.SINGLE_SUCCESS;
                })
                .then(CommandManager.literal("list").executes(ModuleCommands::executePromptsList))
                .then(CommandManager.literal("reload").executes(ModuleCommands::executePromptsReload))
                .then(CommandManager.literal("show")
                        .then(CommandManager.argument("id", StringArgumentType.word())
                                .suggests((c, b) -> { for (String id : ModuleRegistry.ids()) b.suggest(id); return b.buildFuture(); })
                                .executes(ctx -> executePromptsShow(ctx, StringArgumentType.getString(ctx, "id")))))
                .then(CommandManager.literal("reset")
                        .then(CommandManager.argument("id", StringArgumentType.word())
                                .suggests((c, b) -> { for (String id : ModuleRegistry.ids()) b.suggest(id); return b.buildFuture(); })
                                .executes(ctx -> executePromptsReset(ctx, StringArgumentType.getString(ctx, "id"))))));
    }

    // ------------------------------------------------------------------
    // help & module commands
    // ------------------------------------------------------------------

    public static void sendModuleHelp(ServerCommandSource src) {
        src.sendFeedback(() -> Text.translatable("ai.module.usage.header"), false);
        src.sendFeedback(() -> Text.translatable("ai.module.usage.list"), false);
        src.sendFeedback(() -> Text.translatable("ai.module.usage.info"), false);
        src.sendFeedback(() -> Text.translatable("ai.module.usage.run"), false);
        src.sendFeedback(() -> Text.translatable("ai.module.usage.run_until"), false);
    }

    public static int executeModuleList(CommandContext<ServerCommandSource> ctx) {
        ServerCommandSource src = ctx.getSource();
        src.sendFeedback(() -> Text.translatable("ai.module.list_header", ModuleRegistry.all().size()), false);
        for (BuildModule m : ModuleRegistry.all()) {
            src.sendFeedback(() -> Text.translatable("ai.module.list_entry", m.id(), m.displayName(), m.description()), false);
        }
        return Command.SINGLE_SUCCESS;
    }

    public static int executeModuleInfo(CommandContext<ServerCommandSource> ctx, String id) {
        ServerCommandSource src = ctx.getSource();
        BuildModule m = ModuleRegistry.get(id);
        if (m == null) {
            src.sendError(Text.translatable("ai.prompts.unknown_module", id));
            return 0;
        }
        src.sendFeedback(() -> Text.translatable("ai.module.detail_header", m.id(), m.displayName()), false);
        if (!m.description().isEmpty()) {
            src.sendFeedback(() -> Text.translatable("ai.module.detail_desc", m.description()), false);
        }
        src.sendFeedback(() -> Text.translatable("ai.module.detail_inputs", m.requiredArtifacts()), false);
        src.sendFeedback(() -> Text.translatable("ai.module.detail_outputs", m.producedArtifacts()), false);
        return Command.SINGLE_SUCCESS;
    }

    public static int executeModuleRun(CommandContext<ServerCommandSource> ctx, String id, String goal) {
        ServerCommandSource src = ctx.getSource();
        BuildModule m = ModuleRegistry.get(id);
        if (m == null) {
            src.sendError(Text.translatable("ai.prompts.unknown_module", id));
            return 0;
        }
        ModulePipelineExecutor.executePipelineCore(src, Collections.singletonList(m), goal, "module:" + id, 1);
        return Command.SINGLE_SUCCESS;
    }

    public static int executeModuleRunUntil(CommandContext<ServerCommandSource> ctx,
                                           String id,
                                           String goal,
                                           int maxCycles) {
        ServerCommandSource src = ctx.getSource();
        BuildModule m = ModuleRegistry.get(id);
        if (m == null) {
            src.sendError(Text.translatable("ai.prompts.unknown_module", id));
            return 0;
        }
        ModulePipelineExecutor.executePipelineCore(src, Collections.singletonList(m), goal,
                "module:" + id + ":run-until", Math.max(1, maxCycles));
        return Command.SINGLE_SUCCESS;
    }

    // ------------------------------------------------------------------
    // Backward-compatibility delegations
    // ------------------------------------------------------------------

    public static void sendPipelineHelp(ServerCommandSource src) {
        PipelineSubCommandHandler.sendPipelineHelp(src);
    }

    public static void sendPromptsHelp(ServerCommandSource src) {
        PromptsSubCommandHandler.sendPromptsHelp(src);
    }

    public static int executePromptsList(CommandContext<ServerCommandSource> ctx) {
        return PromptsSubCommandHandler.executePromptsList(ctx);
    }

    public static int executePromptsReload(CommandContext<ServerCommandSource> ctx) {
        return PromptsSubCommandHandler.executePromptsReload(ctx);
    }

    public static int executePromptsShow(CommandContext<ServerCommandSource> ctx, String id) {
        return PromptsSubCommandHandler.executePromptsShow(ctx, id);
    }

    public static int executePromptsReset(CommandContext<ServerCommandSource> ctx, String id) {
        return PromptsSubCommandHandler.executePromptsReset(ctx, id);
    }

    public static int executePipelineList(CommandContext<ServerCommandSource> ctx) {
        return PipelineSubCommandHandler.executePipelineList(ctx);
    }

    public static int executePipelineRun(CommandContext<ServerCommandSource> ctx, String preset, String goal) {
        return PipelineSubCommandHandler.executePipelineRun(ctx, preset, goal);
    }

    public static int executePipelineRunUntil(CommandContext<ServerCommandSource> ctx, String preset, String goal, int maxCycles) {
        return PipelineSubCommandHandler.executePipelineRunUntil(ctx, preset, goal, maxCycles);
    }

    public static int executePipelineDefine(CommandContext<ServerCommandSource> ctx, String name, String csv) {
        return PipelineSubCommandHandler.executePipelineDefine(ctx, name, csv);
    }

    public static void executePipelineCore(ServerCommandSource src, List<BuildModule> modules, String goal, String label, int maxCycles) {
        ModulePipelineExecutor.executePipelineCore(src, modules, goal, label, maxCycles);
    }
}
