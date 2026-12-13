package dev.buildpali.ai.platform.fabric.v1_21_1;
import dev.buildpali.ai.logic.bridge.AiAuditBridgeHandler;
import dev.buildpali.ai.logic.analysis.evaluation.PlatformScorerRegistry;
import dev.buildpali.ai.platform.fabric.v1_21_1.command.AiCommands;
import dev.buildpali.ai.platform.fabric.v1_21_1.command.support.AiObjectInference;
import dev.buildpali.ai.platform.fabric.v1_21_1.command.support.LocalModelCache;
import dev.buildpali.ai.platform.fabric.v1_21_1.network.FabricBuildScorer;
import java.lang.reflect.Method;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.Text;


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

            // PromptLoader는 선택적으로 연결한다. 클래스가 빠져도 모드 초기화는 계속 진행한다.
            try {
                Class<?> promptLoaderClass = Class.forName("dev.buildpali.ai.logic.pipeline.PromptLoader");
                Method setOverrideDir = promptLoaderClass.getMethod(
                        "setOverrideDir", Path.class);
                setOverrideDir.invoke(null, promptsDir);
            } catch (ClassNotFoundException | NoClassDefFoundError e) {
                LOG.debug("PromptLoader not found; prompt override off");
            }
        } catch (Exception ignored) {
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
                aiRuntime.setActiveWorld(server.getOverworld());
                aiRuntime.getMcpService().setCommandLineRunner(
                        new dev.buildpali.ai.platform.fabric.v1_21_1.mcp.FabricMcpCommandRunner(server));
            });
            ServerLifecycleEvents.SERVER_STOPPING.register(server -> {
                aiRuntime.getMcpService().setCommandLineRunner(null);
                aiRuntime.shutdown();
            });
            ServerLifecycleEvents.END_DATA_PACK_RELOAD.register((server, resourceManager, success) ->
                    learnCommands(server.getCommandManager().getDispatcher()));

            // 4. Register help dynamically via reflection (no compile-time dependency on core:mod-fabric)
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
                    if (uuid == null || !aiRuntime.markJoinGuideShown(uuid)) return;

                    server.execute(() -> {
                        try {
                            player.sendMessage(
                                Text.translatable("ai.join.guide"),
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
                                                Text.translatable("ai.join.local_models", models.size(), summary),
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

        // 5. Register Platform Scorer and register AI WebSocket packet handler using BridgeClientRegistry
        PlatformScorerRegistry.setScorer(
            new FabricBuildScorer()
        );
        AiAuditBridgeHandler.register();

        LOG.info("BuildPali AI ready (runtime {})", aiRuntime != null ? "on" : "off");
    }

    /** Reads the live command tree into the subcommand filter, the prompt reference and MCP {@code command.list}. */
    private static void learnCommands(com.mojang.brigadier.CommandDispatcher<net.minecraft.server.command.ServerCommandSource> dispatcher) {
        BpCommandSet.learnFrom(dispatcher);
        BpCommandReference.learnFrom(dispatcher);
        if (aiRuntime != null) aiRuntime.getMcpService().exposeCommands(BpCommandReference.specs());
        LOG.debug("Learned {} build commands for the AI", BpCommandReference.lines().size());
    }

    private void registerHelpCategory() {
        try {
            Class<?> hrClass = Class.forName("dev.buildpali.core.platform.fabric.v1_21_1.command.categories.HelpRegistry");
            Class<?> chClass = Class.forName("dev.buildpali.core.platform.fabric.v1_21_1.command.categories.HelpRegistry$CategoryHelp");
            Class<?> chBuilderClass = Class.forName("dev.buildpali.core.platform.fabric.v1_21_1.command.categories.HelpRegistry$CategoryHelp$Builder");

            // Build main AI category
            Object catBuilder = chClass.getMethod("builder").invoke(null);
            chBuilderClass.getMethod("desc", String.class).invoke(catBuilder, "help.category.ai.desc");
            chBuilderClass.getMethod("example", String[].class).invoke(catBuilder, (Object) new String[]{"/bp ai chat hello", "/bp ai agent build a small house"});

            var cmdMethod = chBuilderClass.getMethod("cmd", String.class, String.class);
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
            for (String[] cmd : cmds) {
                cmdMethod.invoke(catBuilder, cmd[0], cmd[1]);
            }

            // Build plan subcategory
            Object planBuilder = chClass.getMethod("builder").invoke(null);
            chBuilderClass.getMethod("desc", String.class).invoke(planBuilder, "help.category.ai.plan.desc");
            chBuilderClass.getMethod("example", String[].class).invoke(planBuilder, (Object) new String[]{"/bp ai plan start build a wall", "/bp ai plan status"});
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
            for (String[] cmd : planCmds) {
                cmdMethod.invoke(planBuilder, cmd[0], cmd[1]);
            }
            Object planHelp = chBuilderClass.getMethod("build").invoke(planBuilder);

            // .sub("plan", planHelp)
            chBuilderClass.getMethod("sub", String.class, chClass).invoke(catBuilder, "plan", planHelp);

            // module, pipeline and prompts subcategories, one line per typable path
            String[][][] subs = {
                {{"module", "help.category.ai.module.desc", "/bp ai module list", "/bp ai module run building a stone cottage"},
                    {"module list", "help.cmd.ai.module.list"},
                    {"module info <id>", "help.cmd.ai.module.info"},
                    {"module run <id> <goal>", "help.cmd.ai.module.run"},
                    {"module rununtil <id> [maxCycles] <goal>", "help.cmd.ai.module.rununtil"}},
                {{"pipeline", "help.category.ai.pipeline.desc", "/bp ai pipeline list", "/bp ai pipeline run house a small farmhouse"},
                    {"pipeline list", "help.cmd.ai.pipeline.list"},
                    {"pipeline run <preset> <goal>", "help.cmd.ai.pipeline.run"},
                    {"pipeline rununtil <preset> [maxCycles] <goal>", "help.cmd.ai.pipeline.rununtil"},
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
                    {"mcp proposals", "help.cmd.ai.mcp.proposals"},
                    {"mcp approve <id>", "help.cmd.ai.mcp.approve"},
                    {"mcp apply <id>", "help.cmd.ai.mcp.apply"},
                    {"mcp reject <id>", "help.cmd.ai.mcp.reject"},
                    {"mcp trace [on|off]", "help.cmd.ai.mcp.trace"}},
            };
            for (String[][] sub : subs) {
                Object subBuilder = chClass.getMethod("builder").invoke(null);
                chBuilderClass.getMethod("desc", String.class).invoke(subBuilder, sub[0][1]);
                chBuilderClass.getMethod("example", String[].class).invoke(subBuilder, (Object) new String[]{sub[0][2], sub[0][3]});
                for (int i = 1; i < sub.length; i++) {
                    cmdMethod.invoke(subBuilder, sub[i][0], sub[i][1]);
                }
                chBuilderClass.getMethod("sub", String.class, chClass)
                    .invoke(catBuilder, sub[0][0], chBuilderClass.getMethod("build").invoke(subBuilder));
            }

            Object categoryHelp = chBuilderClass.getMethod("build").invoke(catBuilder);

            // HelpRegistry.registerCategory("ai", categoryHelp, true)
            hrClass.getMethod("registerCategory", String.class, chClass, boolean.class)
                .invoke(null, "ai", categoryHelp, true);
            Object aiFlow = hrClass.getMethod("flow", String.class).invoke(null, "ai");
            aiFlow.getClass().getMethod("related", String[].class)
                .invoke(aiFlow, (Object) new String[]{"selection", "edit"});

        } catch (Throwable t) {
            LOG.debug("AI help not registered (core not available): {}", t.toString());
        }
    }
}
