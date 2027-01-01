package dev.buildpali.ai.platform.fabric.v1_21_1.command.handlers;

import dev.buildpali.core.platform.fabric.v1_21_1.service.system.LocalizationService;
import dev.buildpali.ai.platform.fabric.v1_21_1.command.support.AiErrorText;
import com.mojang.brigadier.Command;
import com.mojang.brigadier.context.CommandContext;
import dev.buildpali.ai.platform.fabric.v1_21_1.BuildPaliAiFabricMod;
import dev.buildpali.ai.platform.fabric.v1_21_1.ai.*;
import dev.buildpali.ai.platform.fabric.v1_21_1.command.support.AiCommandRunner;
import dev.buildpali.ai.platform.fabric.v1_21_1.network.AiChatEventBridge;
import dev.buildpali.ai.platform.fabric.v1_21_1.command.support.AiContextSupport;
import dev.buildpali.ai.platform.fabric.v1_21_1.command.support.AiObjectInference;
import dev.buildpali.ai.platform.fabric.v1_21_1.command.support.WorldObjectScanner;
import dev.buildpali.api.platform.PermissionUtil;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.util.math.BlockPos;
import net.minecraft.text.Text;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import net.fabricmc.loader.api.FabricLoader;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Base64;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import dev.buildpali.ai.logic.agent.AgentToolLoop;
import dev.buildpali.ai.logic.agent.MasterSubagentOrchestrator;
import dev.buildpali.ai.logic.agent.ToolCallParser;
import dev.buildpali.ai.logic.tools.ToolContext;
import dev.buildpali.ai.logic.tools.ToolRegistry;
import dev.buildpali.ai.platform.fabric.v1_21_1.command.support.FabricBlockRegistryQuery;
import dev.buildpali.ai.platform.fabric.v1_21_1.command.support.FabricWorldVoxelReader;
import java.util.ArrayList;
import java.util.Locale;
import dev.buildpali.ai.platform.fabric.v1_21_1.ai.AiService;

/** /bp ai 의 핵심 에이전트 핸들러 (i18n). */
public final class AiAgentHandler {
    private static final Logger LOG = LoggerFactory.getLogger(AiAgentHandler.class);

    private AiAgentHandler() {}

    /** Permission required for the AI to edit the world without asking first (op level 2 fallback). */
    private static final String PERM_AUTO_EXECUTE = "buildpali.ai.autoexecute";

    private static AiRuntime rt() {
        return BuildPaliAiFabricMod.getRuntime();
    }

    /**
     * The effective auto-execute decision: the config's auto mode only proceeds for a source that holds
     * {@code buildpali.ai.autoexecute} (op level 2 by default). Otherwise it falls back to ask/preview, so edit
     * authority is both configurable and permission-gated via the Fabric permissions API.
     */
    private static boolean effectiveAutoExecute(ServerCommandSource source, AiConfig cfg, boolean structured) {
        if (!cfg.isAutoExecute()) {
            return false;
        }
        if (PermissionUtil.hasPermission(source, PERM_AUTO_EXECUTE, 2)) {
            return true;
        }
        if (!structured) {
            source.sendFeedback(() -> LocalizationService.translated("ai.agent.autoexec_denied"), false);
        }
        return false;
    }

    /** status 는 {@link AiStatusHandler#executeStatus} 로 위임. */
    public static int status(CommandContext<ServerCommandSource> ctx) {
        return AiStatusHandler.executeStatus(ctx);
    }

    /** Recognises nearby block clusters as structures and lists them to the player (object-level world view). */
    public static int scan(CommandContext<ServerCommandSource> ctx) {
        ServerCommandSource source = ctx.getSource();
        ServerPlayerEntity player = source.getPlayer();
        if (player == null) {
            source.sendError(LocalizationService.translated("ai.common.players_only"));
            return 0;
        }
        List<WorldObjectScanner.DetectedObject> objects = WorldObjectScanner.scan(player.getServerWorld(), player.getBlockPos());
        if (objects.isEmpty()) {
            source.sendFeedback(() -> LocalizationService.translated("ai.scan.none"), false);
            return Command.SINGLE_SUCCESS;
        }
        source.sendFeedback(() -> LocalizationService.translated("ai.scan.header", objects.size()), false);
        BlockPos from = player.getBlockPos();
        int i = 1;
        for (WorldObjectScanner.DetectedObject o : objects) {
            final int idx = i++;
            final String line = o.describe(from);
            source.sendFeedback(() -> LocalizationService.translated("ai.scan.entry", idx, line), false);
        }
        return Command.SINGLE_SUCCESS;
    }

    /**
     * Model-based reasoning objectification: recognises nearby clusters geometrically, then asks the configured
     * model to infer a semantic label for each (house, tower, bridge…). Results are reported and cached so the
     * agent context can refer to structures by name. The model call runs off-thread.
     */
    public static int objectify(CommandContext<ServerCommandSource> ctx) {
        ServerCommandSource source = ctx.getSource();
        ServerPlayerEntity player = source.getPlayer();
        if (player == null) {
            source.sendError(LocalizationService.translated("ai.common.players_only"));
            return 0;
        }

        AiRuntime r = rt();
        AiConfig cfg = r.getConfig();
        if (!cfg.hasApiKey()) {
            source.sendError(LocalizationService.translated(
                    cfg.isUseLocalLlm() ? "ai.common.api_local_missing" : "ai.common.api_openai_missing",
                    r.getLoader().getConfigPath().toString()));
            return 0;
        }

        BlockPos from = player.getBlockPos();
        List<WorldObjectScanner.DetectedObject> objects = WorldObjectScanner.scan(player.getServerWorld(), from);
        if (objects.isEmpty()) {
            source.sendFeedback(() -> LocalizationService.translated("ai.scan.none"), false);
            return Command.SINGLE_SUCCESS;
        }

        String playerId = player.getUuidAsString();
        String worldKey = player.getServerWorld().getRegistryKey().getValue().toString();
        String localeCode = AiContextSupport.getPlayerLocaleCode(player);
        source.sendFeedback(() -> LocalizationService.translated("ai.objectify.progress", objects.size()), false);

        var server = source.getServer();
        CompletableFuture.runAsync(() -> {
            try {
                List<AiObjectInference.LabeledObject> labelled =
                        AiObjectInference.label(r.getService(), cfg, objects, from, localeCode);
                AiObjectInference.remember(playerId, worldKey, labelled, from);
                server.execute(() -> {
                    if (player.isDisconnected()) return;
                    source.sendFeedback(() -> LocalizationService.translated("ai.objectify.header", labelled.size()), false);
                    int i = 1;
                    for (AiObjectInference.LabeledObject lo : labelled) {
                        final int idx = i++;
                        final String line = lo.describe(from);
                        source.sendFeedback(() -> LocalizationService.translated("ai.scan.entry", idx, line), false);
                    }
                });
            } catch (Exception e) {
                server.execute(() -> {
                    if (player.isDisconnected()) return;
                    source.sendError(LocalizationService.translated("ai.common.failed", AiErrorText.of(e)));
                });
            }
        }).exceptionally(t -> {
            LOG.error("AI objectify async task failed unexpectedly", t);
            return null;
        });
        return Command.SINGLE_SUCCESS;
    }

    /** Registers the player's current selection as a named object in the AI's memory (manual objectification). */
    public static int objectAdd(CommandContext<ServerCommandSource> ctx, String name) {
        ServerCommandSource source = ctx.getSource();
        ServerPlayerEntity player = source.getPlayer();
        if (player == null) {
            source.sendError(LocalizationService.translated("ai.common.players_only"));
            return 0;
        }
        final String label = name == null ? "" : name.trim();
        if (label.isEmpty()) {
            source.sendError(LocalizationService.translated("ai.object.name_required"));
            return 0;
        }
        int[] b = AiContextSupport.getSelectionBounds(player);
        if (b == null || b.length != 6) {
            source.sendError(LocalizationService.translated("ai.object.no_selection"));
            return 0;
        }
        WorldObjectScanner.DetectedObject obj =
                WorldObjectScanner.fromRegion(player.getServerWorld(), b[0], b[1], b[2], b[3], b[4], b[5]);
        if (obj == null) {
            source.sendError(LocalizationService.translated("ai.object.region_invalid"));
            return 0;
        }
        BlockPos from = player.getBlockPos();
        String worldKey = player.getServerWorld().getRegistryKey().getValue().toString();
        AiObjectInference.add(player.getUuidAsString(), worldKey,
                new AiObjectInference.LabeledObject(obj, label), from);
        final String line = obj.describe(from);
        source.sendFeedback(() -> LocalizationService.translated("ai.object.added", label, line), false);
        return Command.SINGLE_SUCCESS;
    }

    /** Removes remembered objects matching the given name from the AI's memory. */
    public static int objectRemove(CommandContext<ServerCommandSource> ctx, String name) {
        ServerCommandSource source = ctx.getSource();
        ServerPlayerEntity player = source.getPlayer();
        if (player == null) {
            source.sendError(LocalizationService.translated("ai.common.players_only"));
            return 0;
        }
        final String label = name == null ? "" : name.trim();
        if (label.isEmpty()) {
            source.sendError(LocalizationService.translated("ai.object.name_required"));
            return 0;
        }
        int removed = AiObjectInference.remove(player.getUuidAsString(), label);
        if (removed == 0) {
            source.sendFeedback(() -> LocalizationService.translated("ai.object.remove_none", label), false);
            return 0;
        }
        source.sendFeedback(() -> LocalizationService.translated("ai.object.removed", removed, label), false);
        return Command.SINGLE_SUCCESS;
    }

    /** Lists the objects currently remembered for the player (manual + inferred). */
    public static int objectList(CommandContext<ServerCommandSource> ctx) {
        ServerCommandSource source = ctx.getSource();
        ServerPlayerEntity player = source.getPlayer();
        if (player == null) {
            source.sendError(LocalizationService.translated("ai.common.players_only"));
            return 0;
        }
        List<String> lines = AiObjectInference.recent(player.getUuidAsString());
        if (lines.isEmpty()) {
            source.sendFeedback(() -> LocalizationService.translated("ai.object.list_none"), false);
            return Command.SINGLE_SUCCESS;
        }
        source.sendFeedback(() -> LocalizationService.translated("ai.object.list_header", lines.size()), false);
        int i = 1;
        for (String line : lines) {
            final int idx = i++;
            source.sendFeedback(() -> LocalizationService.translated("ai.scan.entry", idx, line), false);
        }
        return Command.SINGLE_SUCCESS;
    }

    private static Text missingApiKeyText(AiConfig cfg, AiRuntime r) {
        return LocalizationService.translated(
                cfg.isUseLocalLlm() ? "ai.common.api_local_missing" : "ai.common.api_openai_missing",
                r.getLoader().getConfigPath().toString());
    }

    private static void dispatchAgentCompletion(ServerCommandSource source,
                                                ServerPlayerEntity player,
                                                String playerId,
                                                AiRuntime runtime,
                                                AiConfig cfg,
                                                String turnId,
                                                String jobId,
                                                List<String> cmds,
                                                String rawReply,
                                                boolean structured) {
        String prose = AiReplySanitizer.extractProse(rawReply);
        if (cmds == null || cmds.isEmpty()) {
            if (!prose.isEmpty()) {
                AiChatEventBridge.sendReply(player, turnId, prose, List.of(), false, "");
                if (!structured) {
                    AiContextSupport.sendAiChatMessage(source, prose);
                }
            } else {
                String noCmdMsg = LocalizationService.translated("ai.agent.no_commands").getString();
                AiChatEventBridge.sendReply(player, turnId, noCmdMsg, List.of(), false, "");
                if (!structured) {
                    source.sendFeedback(() -> LocalizationService.translated("ai.agent.no_commands"), false);
                }
            }
            return;
        }

        String displayReply = !prose.isEmpty()
                ? prose
                : LocalizationService.translated("ai.agent.plan_ready", cmds.size()).getString();
        boolean autoExec = effectiveAutoExecute(source, cfg, structured);
        AiChatEventBridge.sendReply(player, turnId, displayReply, cmds, !autoExec, jobId);
        if (!structured) {
            AiContextSupport.sendAiChatMessage(source, displayReply);
        }

        LOG.debug("AI agent generated {} commands", cmds.size());
        for (int i = 0; i < cmds.size(); i++) {
            LOG.debug("Command {}: {}", i + 1, cmds.get(i));
        }

        AiCommandRunner.executeCommandsSequentially(source, cmds, playerId, runtime, autoExec, turnId, jobId);
    }

    public static int approve(CommandContext<ServerCommandSource> ctx) {
        ServerCommandSource source = ctx.getSource();
        ServerPlayerEntity player = source.getPlayer();
        if (player == null) {
            source.sendError(LocalizationService.translated("ai.common.players_only"));
            return 0;
        }
        String playerId = player.getUuidAsString();
        AiRuntime r = rt();
        List<String> cmds = r.consumePending(playerId);
        String turnId = r.consumePendingTurnId(playerId);
        if (cmds == null || cmds.isEmpty()) {
            source.sendFeedback(() -> LocalizationService.translated("ai.approve.none"), false);
            return 0;
        }
        if (turnId == null || turnId.isBlank()) {
            turnId = AiChatEventBridge.newTurnId();
        }
        String jobId = "ai_approve_" + playerId + "_" + System.currentTimeMillis();
        AiCommandRunner.executeCommandsSequentially(source, cmds, playerId, r, true, turnId, jobId);
        if (!AiChatEventBridge.supportsStructured(player)) {
            source.sendFeedback(() -> LocalizationService.translated("ai.approve.executed", cmds.size()), false);
        }
        return Command.SINGLE_SUCCESS;
    }

    public static int chat(CommandContext<ServerCommandSource> ctx, String message) {
        ServerCommandSource source = ctx.getSource();
        ServerPlayerEntity player = source.getPlayer();
        if (player == null) {
            source.sendError(LocalizationService.translated("ai.common.players_only"));
            return 0;
        }
        AiRuntime r = rt();
        AiConfig cfg = r.getConfig();
        final String turnId = AiChatEventBridge.newTurnId();
        final boolean structured = AiChatEventBridge.supportsStructured(player);

        if (!cfg.hasApiKey()) {
            Text errText = missingApiKeyText(cfg, r);
            AiChatEventBridge.sendError(player, turnId, errText.getString());
            source.sendError(errText);
            return 0;
        }

        AiSession session = r.getSession(player.getUuidAsString());
        session.addUserMessage(message);

        String context = AiContextSupport.buildContext(source);
        String localeCode = AiContextSupport.getPlayerLocaleCode(player);
        AiChatEventBridge.sendStatus(player, turnId, LocalizationService.translated("ai.chat.progress").getString());
        if (!structured) {
            source.sendFeedback(() -> LocalizationService.translated("ai.chat.progress"), false);
        }

        var server = source.getServer();
        CompletableFuture.runAsync(() -> {
            try {
                AiResponse res = r.getService().chatConversation(cfg, session.snapshot(), message, context, localeCode);
                String raw = res.rawMessage() == null ? "" : res.rawMessage().trim();
                session.addAssistantMessage(raw);

                server.execute(() -> {
                    if (player.isDisconnected()) return;
                    String reply = raw.isEmpty() ? LocalizationService.translated("ai.chat.empty").getString() : raw;
                    AiChatEventBridge.sendReply(player, turnId, reply, List.of(), false, "");
                    AiContextSupport.handleChatResponse(source, raw);
                });
            } catch (Exception e) {
                server.execute(() -> {
                    if (player.isDisconnected()) return;
                    Text errText = LocalizationService.translated("ai.common.failed", AiErrorText.of(e));
                    AiChatEventBridge.sendError(player, turnId, errText.getString());
                    source.sendError(errText);
                });
            }
        }).exceptionally(t -> {
            LOG.error("AI chat async task failed unexpectedly", t);
            return null;
        });

        return Command.SINGLE_SUCCESS;
    }

    public static int agent(CommandContext<ServerCommandSource> ctx, String prompt) {
        ServerCommandSource source = ctx.getSource();
        ServerPlayerEntity player = source.getPlayer();
        if (player == null) {
            source.sendError(LocalizationService.translated("ai.common.players_only"));
            return 0;
        }
        return agentWithPrompt(ctx, prompt);
    }

    public static int agentWithPrompt(CommandContext<ServerCommandSource> ctx, String prompt) {
        ServerCommandSource source = ctx.getSource();
        ServerPlayerEntity player = source.getPlayer();
        if (player == null) {
            source.sendError(LocalizationService.translated("ai.common.players_only"));
            return 0;
        }

        String playerId = player.getUuidAsString();
        AiRuntime r = rt();
        AiConfig cfg = r.getConfig();
        final String turnId = AiChatEventBridge.newTurnId();
        final String jobId = "ai_agent_" + playerId + "_" + System.currentTimeMillis();
        final boolean structured = AiChatEventBridge.supportsStructured(player);

        if (!cfg.hasApiKey()) {
            Text errText = missingApiKeyText(cfg, r);
            AiChatEventBridge.sendError(player, turnId, errText.getString());
            source.sendError(errText);
            return 0;
        }

        String vlmImageBase64 = null;
        boolean isVisualRequest = prompt.contains("[Visual Critique:") ||
                                  prompt.contains("[VLM Reference Image:") ||
                                  prompt.toLowerCase(Locale.ROOT).matches(".*(사진|평가|피드백|비평|어때|보여줘|수정|개선|critique|look|fix|visual).*");
        if (isVisualRequest) {
            try {
                Path cachePath = FabricLoader.getInstance().getGameDir()
                        .resolve("buildpali").resolve("ai").resolve("vlm_cache").resolve("latest_reference.png");
                if (Files.exists(cachePath)) {
                    byte[] imgBytes = Files.readAllBytes(cachePath);
                    if (imgBytes.length > 0) {
                        vlmImageBase64 = Base64.getEncoder().encodeToString(imgBytes);
                        LOG.info("Attached VLM reference image ({} bytes) to agent request", imgBytes.length);
                    }
                }
            } catch (Throwable t) {
                LOG.warn("Failed to load cached VLM reference image", t);
            }
        }

        AiSession session = r.getSession(playerId);
        boolean isExplicitNew = prompt.startsWith("/new") || prompt.startsWith("/clear") || prompt.startsWith("reset") || prompt.startsWith("새로");
        if (isExplicitNew) {
            session.clear();
        } else if (session.size() > 8) {
            session.trim(6);
        }
        session.addUserMessage(prompt, vlmImageBase64);

        String context = AiContextSupport.buildContext(source);
        String localeCode = AiContextSupport.getPlayerLocaleCode(player);

        AiChatEventBridge.sendStatus(player, turnId, LocalizationService.translated("ai.agent.planning").getString());

        int[] resolvedAnchor = AiContextSupport.resolveAnchor(source);
        if (resolvedAnchor != null) {
            boolean shouldBeAerial = AiContextSupport.isAerialStructure(prompt);
            final int[] initialAnchor = AiContextSupport.adjustAnchorForStructureType(source, resolvedAnchor, shouldBeAerial, prompt);

            String anchorString = initialAnchor[0] + "," + initialAnchor[1] + "," + initialAnchor[2];
            AiContextSupport.initialAnchorStrings.put(playerId, anchorString);
            LOG.debug("Initial anchor stored for player {}: {}", playerId, anchorString);
            if (!structured) {
                source.sendFeedback(() -> LocalizationService.translated("ai.agent.anchor_set",
                        initialAnchor[0], initialAnchor[1], initialAnchor[2]), false);
            }
        } else {
            LOG.warn("Failed to resolve initial anchor for player {}", playerId);
        }

        if (!structured) {
            source.sendFeedback(() -> LocalizationService.translated("ai.agent.planning"), false);
        }

        var server = source.getServer();
        final String finalVlmImage = vlmImageBase64;
        final int gx = resolvedAnchor != null ? resolvedAnchor[0] : player.getBlockX();
        final int gy = resolvedAnchor != null ? resolvedAnchor[1] : player.getBlockY();
        final int gz = resolvedAnchor != null ? resolvedAnchor[2] : player.getBlockZ();
        final int groundLevel = AiContextSupport.detectGroundLevel(player.getServerWorld(), gx, gz);
        final ToolContext toolCtx = new ToolContext(gx, gy, gz, groundLevel);
        toolCtx.setWorldReader(new FabricWorldVoxelReader(player.getServerWorld()));
        toolCtx.setRegistryQuery(new FabricBlockRegistryQuery(player.getServerWorld().getBiome(player.getBlockPos()).getIdAsString()));
        CompletableFuture.runAsync(() -> {
            try {
                // Spatial anchor and ToolContext initialized on server thread above
                ToolRegistry toolReg = ToolRegistry.createDefault();
                AgentToolLoop loop = new AgentToolLoop(toolReg, 8);

                AgentToolLoop.LlmInvoker invoker = (currentPrompt, history) -> {
                    AiResponse turnRes = r.getService().chat(cfg, session.snapshot(), currentPrompt, context, localeCode, (history == null || history.isEmpty()) ? finalVlmImage : null);
                    session.addAssistantMessage(turnRes.rawMessage());
                    return turnRes.rawMessage();
                };

                AgentToolLoop.LoopResult loopRes = loop.run(prompt, toolCtx, invoker);
                List<String> cmds = new ArrayList<>(loopRes.commands());
                if (cmds.isEmpty()) {
                    cmds.addAll(AiService.extractCommands(loopRes.finalMessage()));
                }
                final String replyMessage = loopRes.finalMessage();

                server.execute(() -> {
                    if (player.isDisconnected()) return;
                    dispatchAgentCompletion(
                        source, player, playerId, r, cfg, turnId, jobId, cmds, replyMessage, structured);
                });
            } catch (Exception e) {
                server.execute(() -> {
                    if (player.isDisconnected()) return;
                    Text errText = LocalizationService.translated("ai.common.failed", AiErrorText.of(e));
                    AiChatEventBridge.sendError(player, turnId, errText.getString());
                    source.sendError(errText);
                });
            }
        }).exceptionally(t -> {
            LOG.error("AI agent async task failed unexpectedly", t);
            return null;
        });

        return Command.SINGLE_SUCCESS;
    }

    public static int orchestrate(CommandContext<ServerCommandSource> ctx, String prompt) {
        ServerCommandSource source = ctx.getSource();
        ServerPlayerEntity player = source.getPlayer();
        if (player == null) {
            source.sendError(LocalizationService.translated("ai.common.players_only"));
            return 0;
        }

        String playerId = player.getUuidAsString();
        AiRuntime r = rt();
        AiConfig cfg = r.getConfig();
        final String turnId = AiChatEventBridge.newTurnId();
        final String jobId = "ai_orch_" + playerId + "_" + System.currentTimeMillis();
        final boolean structured = AiChatEventBridge.supportsStructured(player);

        if (!cfg.hasApiKey()) {
            Text errText = missingApiKeyText(cfg, r);
            AiChatEventBridge.sendError(player, turnId, errText.getString());
            source.sendError(errText);
            return 0;
        }

        int[] resolvedAnchor = AiContextSupport.resolveAnchor(source);
        int gx = resolvedAnchor != null ? resolvedAnchor[0] : player.getBlockX();
        int gy = resolvedAnchor != null ? resolvedAnchor[1] : player.getBlockY();
        int gz = resolvedAnchor != null ? resolvedAnchor[2] : player.getBlockZ();
        int groundLevel = AiContextSupport.detectGroundLevel(player.getServerWorld(), gx, gz);

        ToolContext toolCtx = new ToolContext(gx, gy, gz, groundLevel);
        toolCtx.setWorldReader(new FabricWorldVoxelReader(player.getServerWorld()));
        toolCtx.setRegistryQuery(new FabricBlockRegistryQuery(player.getServerWorld().getBiome(player.getBlockPos()).getIdAsString()));

        String worldContext = AiContextSupport.buildContext(source);
        String localeCode = AiContextSupport.getPlayerLocaleCode(player);
        AiSession session = r.getSession(playerId);
        session.addUserMessage(prompt);

        ToolRegistry registry = ToolRegistry.createDefault();
        MasterSubagentOrchestrator orchestrator = new MasterSubagentOrchestrator(registry);

        Text startMsg = LocalizationService.translated("ai.orchestrate.start", prompt);
        AiChatEventBridge.sendStatus(player, turnId, startMsg.getString());
        if (!structured) {
            source.sendFeedback(() -> startMsg, false);
        }

        var server = source.getServer();
        CompletableFuture.runAsync(() -> {
            try {
                AgentToolLoop.LlmInvoker invoker = (currentPrompt, history) -> {
                    AiResponse turnRes = r.getService().chat(cfg, session.snapshot(), currentPrompt, worldContext, localeCode, null);
                    session.addAssistantMessage(turnRes.rawMessage());
                    return turnRes.rawMessage();
                };

                MasterSubagentOrchestrator.OrchestrationResult result = orchestrator.orchestrateWithLlm(
                        prompt, toolCtx, invoker
                );

                List<String> cmds = new ArrayList<>(result.getAllCommands());
                if (cmds.isEmpty()) {
                    cmds.addAll(AiService.extractCommands(result.getFactualReport()));
                }

                server.execute(() -> {
                    if (player.isDisconnected()) return;
                    dispatchAgentCompletion(
                        source, player, playerId, r, cfg, turnId, jobId, cmds, result.getFactualReport(), structured);
                });
            } catch (Exception e) {
                LOG.error("Master orchestration failed", e);
                server.execute(() -> {
                    if (player.isDisconnected()) return;
                    Text errText = LocalizationService.translated("ai.orchestrate.failed", AiErrorText.of(e));
                    AiChatEventBridge.sendError(player, turnId, errText.getString());
                    source.sendError(errText);
                });
            }
        }).exceptionally(t -> {
            LOG.error("AI orchestrate async task failed unexpectedly", t);
            return null;
        });

        return Command.SINGLE_SUCCESS;
    }
}
