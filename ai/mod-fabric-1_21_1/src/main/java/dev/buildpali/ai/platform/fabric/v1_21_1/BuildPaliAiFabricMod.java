package dev.buildpali.ai.platform.fabric.v1_21_1;
import dev.buildpali.api.platform.PermissionUtil;
import dev.buildpali.core.platform.fabric.v1_21_1.service.system.LocalizationService;
import dev.buildpali.ai.logic.pipeline.PromptLoader;
import dev.buildpali.core.platform.fabric.v1_21_1.command.categories.HelpRegistry;
import dev.buildpali.core.platform.fabric.v1_21_1.command.categories.HelpRegistry.CategoryHelp;
import dev.buildpali.ai.platform.fabric.v1_21_1.command.AiCommands;
import dev.buildpali.ai.platform.fabric.v1_21_1.command.support.AiObjectInference;
import dev.buildpali.ai.platform.fabric.v1_21_1.command.support.LocalModelCache;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.server.network.ServerPlayerEntity;


import dev.buildpali.ai.platform.fabric.v1_21_1.ai.AiRuntime;
import dev.buildpali.ai.platform.fabric.v1_21_1.ai.BpCommandReference;
import dev.buildpali.ai.platform.fabric.v1_21_1.ai.BpCommandSet;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;

/**
 * Fabric entrypoint for BuildPali AI module (1.21.1).
 * Registers /bp ai commands separately from core mod.
 */
public class BuildPaliAiFabricMod implements ModInitializer {

    private static final org.slf4j.Logger LOG = org.slf4j.LoggerFactory.getLogger("buildpali-ai");

    private static final String DIR_BUILDPALI = "buildpali";
    private static final String DIR_AI = "ai";
    private static final String DIR_PROMPTS = "prompts";
    private static AiRuntime aiRuntime;

    public static AiRuntime getRuntime() {
        return aiRuntime;
    }

    @Override
    public void onInitialize() {
        // 1. 사용자 프롬프트 오버라이드 디렉토리: <gameDir>/buildpali/ai/prompts/
        try {
            Path promptsDir = FabricLoader.getInstance()
                    .getGameDir().resolve(DIR_BUILDPALI).resolve(DIR_AI).resolve(DIR_PROMPTS);
            Files.createDirectories(promptsDir);

            PromptLoader.setOverrideDir(promptsDir);
        } catch (Exception e) {
            LOG.warn("The prompt override folder is off", e);
        }

        // 2. AiRuntime 초기화 (config 디렉토리 기반)
        try {
            Path configDir = FabricLoader.getInstance().getConfigDir();
            aiRuntime = new AiRuntime(configDir);
        } catch (Throwable e) {
            LOG.error("AI runtime failed to start; /bp ai is off", e);
            aiRuntime = null;
        }

        // 3. 커맨드 등록 (/bp ai ...)
        if (aiRuntime != null) {
            CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) -> {
                AiCommands.register(dispatcher);
            });

            // Learn the real `bp` subcommand set once the full tree is built (start + after /reload),
            // so AI output is validated against actual commands instead of a hard-coded list, and the model
            // (system prompt and MCP command.list) is told the commands that exist.
            ServerLifecycleEvents.SERVER_STARTED.register(server -> {
                learnCommands(server.getCommandManager().getDispatcher());
                aiRuntime.setServer(server);
                aiRuntime.getMcpService().setCommandLineRunner(
                        new dev.buildpali.ai.platform.fabric.v1_21_1.mcp.FabricMcpCommandRunner(server));
            });
            ServerLifecycleEvents.SERVER_STOPPING.register(server -> {
                aiRuntime.getMcpService().setCommandLineRunner(null);
                aiRuntime.shutdown();
            });
            ServerLifecycleEvents.END_DATA_PACK_RELOAD.register((server, resourceManager, success) ->
                    learnCommands(server.getCommandManager().getDispatcher()));

            registerHelpCategory();
        } else {
            LOG.debug("/bp ai not registered (no runtime)");
        }

        // 4. 플레이어 접속 시 가이드 메시지 (로컬 LLM 목록 포함 - 예외 완전 차단)
        if (aiRuntime != null) {
            ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> {
                try {
                    if (handler == null || server == null) return;
                    ServerPlayerEntity player = handler.getPlayer();
                    if (player == null) return;
                    String uuid = player.getUuidAsString();
                    if (uuid == null || !PermissionUtil.hasPermission(player.getCommandSource(), "buildpali.ai", 2)) return;
                    if (!aiRuntime.markJoinGuideShown(uuid)) return;

                    server.execute(() -> {
                        try {
                            player.sendMessage(
                                LocalizationService.translated("ai.join.guide"),
                                false
                            );
                        } catch (Throwable ignored) {}

                        // 비동기 로컬 모델 목록 초기 로드 (Ollama)
                        CompletableFuture.runAsync(() -> {
                            try {
                                List<String> models = LocalModelCache.refreshLocalModelCache();
                                if (models != null && !models.isEmpty()) {
                                    String summary = String.join(", ", models.subList(0, Math.min(3, models.size())))
                                        + (models.size() > 3 ? " +" + (models.size() - 3) : "");
                                    server.execute(() -> {
                                        try {
                                            player.sendMessage(
                                                LocalizationService.translated("ai.join.local_models", models.size(), summary),
                                                false
                                            );
                                        } catch (Throwable ignored) {}
                                    });
                                }
                            } catch (Throwable ignored) {}
                        });
                    });
                } catch (Throwable ignored) {}
            });

            ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> {
                try {
                    if (handler == null) return;
                    ServerPlayerEntity player = handler.getPlayer();
                    if (player == null) return;
                    AiObjectInference.invalidatePlayer(player.getUuidAsString());
                } catch (Throwable ignored) {}
            });
        }

        LOG.info("BuildPali AI ready (runtime {})", aiRuntime != null ? "on" : "off");
    }

    /** Reads the live command tree into the subcommand filter, the prompt reference and MCP {@code command.list}. */
    private static void learnCommands(com.mojang.brigadier.CommandDispatcher<net.minecraft.server.command.ServerCommandSource> dispatcher) {
        BpCommandSet.learnFrom(dispatcher);
        BpCommandReference.learnFrom(dispatcher);
        if (aiRuntime != null) aiRuntime.getMcpService().exposeCommands(BpCommandReference.specs());
        LOG.debug("Learned {} build commands for the AI", BpCommandReference.lines().size());
    }

    /** The AI part of /bp help. */
    private static void registerHelpCategory() {
        String[][] cmds = {
            {"chat <message>", "help.cmd.ai.chat"},
            {"agent <prompt>", "help.cmd.ai.agent"},
            {"approve", "help.cmd.ai.approve"},
            {"reject", "help.cmd.ai.reject"},
            {"status", "help.cmd.ai.status"},
            {"reload", "help.cmd.ai.reload"},
            {"reset", "help.cmd.ai.reset"},
            {"history <undo|redo|list|clear>", "help.cmd.ai.history"},
            {"evaluate [scores]", "help.cmd.ai.evaluate"},
            {"colorvariance", "help.cmd.ai.colorvariance"},
            {"analyzetree", "help.cmd.ai.analyzetree"},
            {"config [setting] [value]", "help.cmd.ai.config"},
        };
        String[][] planCmds = {
            {"plan start <goal>", "help.cmd.ai.plan.start"},
            {"plan large <goal>", "help.cmd.ai.plan.large"},
            {"plan refine <note>", "help.cmd.ai.plan.refine"},
            {"plan finalize", "help.cmd.ai.plan.finalize"},
            {"plan execute", "help.cmd.ai.plan.execute"},
            {"plan next", "help.cmd.ai.plan.next"},
            {"plan status", "help.cmd.ai.plan.status"},
            {"plan feedback <message>", "help.cmd.ai.plan.feedback"},
            {"plan auto [on|off]", "help.cmd.ai.plan.auto"},
        };
        // module, pipeline, prompts and mcp, one line per typable path
        String[][][] subs = {
            {{"module", "help.category.ai.module.desc", "/bp ai module list", "/bp ai module run building a stone cottage"},
                {"module list", "help.cmd.ai.module.list"},
                {"module info <id>", "help.cmd.ai.module.info"},
                {"module run <id> <goal>", "help.cmd.ai.module.run"},
                {"module rununtil <id> [cycles] <goal>", "help.cmd.ai.module.rununtil"}},
            {{"pipeline", "help.category.ai.pipeline.desc", "/bp ai pipeline list", "/bp ai pipeline run house a small farmhouse"},
                {"pipeline list", "help.cmd.ai.pipeline.list"},
                {"pipeline run <preset> <goal>", "help.cmd.ai.pipeline.run"},
                {"pipeline rununtil <preset> [cycles] <goal>", "help.cmd.ai.pipeline.rununtil"},
                {"pipeline define <name> <csv>", "help.cmd.ai.pipeline.define"}},
            {{"prompts", "help.category.ai.prompts.desc", "/bp ai prompts list", "/bp ai prompts show building"},
                {"prompts list", "help.cmd.ai.prompts.list"},
                {"prompts reload", "help.cmd.ai.prompts.reload"},
                {"prompts show <id>", "help.cmd.ai.prompts.show"},
                {"prompts reset <id>", "help.cmd.ai.prompts.reset"}},
            {{"mcp", "help.category.ai.mcp.desc", "/bp ai mcp status", "/bp ai mcp start"},
                {"mcp status", "help.cmd.ai.mcp.status"},
                {"mcp start [port]", "help.cmd.ai.mcp.start"},
                {"mcp stop", "help.cmd.ai.mcp.stop"},
                {"mcp key add <name> [look|propose|selection|owner]", "help.cmd.ai.mcp.key.add"},
                {"mcp key list", "help.cmd.ai.mcp.key.list"},
                {"mcp key level <name> <level>", "help.cmd.ai.mcp.key.level"},
                {"mcp key remove <name>", "help.cmd.ai.mcp.key.remove"},
                {"mcp undo <name> [times]", "help.cmd.ai.mcp.undo"},
                {"mcp proposals", "help.cmd.ai.mcp.proposals"},
                {"mcp approve <id>", "help.cmd.ai.mcp.approve"},
                {"mcp apply <id>", "help.cmd.ai.mcp.apply"},
                {"mcp reject <id>", "help.cmd.ai.mcp.reject"},
                {"mcp trace [on|off]", "help.cmd.ai.mcp.trace"}},
        };
        var category = CategoryHelp.builder().desc("help.category.ai.desc")
            .example("/bp ai chat hello", "/bp ai agent build a small house");
        for (String[] cmd : cmds) category.cmd(cmd[0], cmd[1]);

        var plan = CategoryHelp.builder().desc("help.category.ai.plan.desc")
            .example("/bp ai plan start build a wall", "/bp ai plan status");
        for (String[] cmd : planCmds) plan.cmd(cmd[0], cmd[1]);
        category.sub("plan", plan.build());

        for (String[][] sub : subs) {
            var part = CategoryHelp.builder().desc(sub[0][1]).example(sub[0][2], sub[0][3]);
            for (int i = 1; i < sub.length; i++) part.cmd(sub[i][0], sub[i][1]);
            category.sub(sub[0][0], part.build());
        }
        HelpRegistry.registerCategory("ai", category.build(), true);
        HelpRegistry.flow("ai").related("selection", "edit");
    }
}
