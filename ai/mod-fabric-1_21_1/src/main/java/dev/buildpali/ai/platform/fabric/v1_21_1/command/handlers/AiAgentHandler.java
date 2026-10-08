package dev.buildpali.ai.platform.fabric.v1_21_1.command.handlers;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.context.CommandContext;
import dev.buildpali.ai.platform.fabric.v1_21_1.BuildPaliAiFabricMod;
import dev.buildpali.ai.platform.fabric.v1_21_1.ai.*;
import dev.buildpali.ai.platform.fabric.v1_21_1.command.support.AiCommandRunner;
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

import java.util.List;
import java.util.concurrent.CompletableFuture;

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
    private static boolean effectiveAutoExecute(ServerCommandSource source, AiConfig cfg) {
        if (!cfg.isAutoExecute()) {
            return false;
        }
        if (PermissionUtil.hasPermission(source, PERM_AUTO_EXECUTE, 2)) {
            return true;
        }
        source.sendFeedback(() -> Text.translatable("ai.agent.autoexec_denied"), false);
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
            source.sendError(Text.translatable("ai.common.players_only"));
            return 0;
        }
        List<WorldObjectScanner.DetectedObject> objects = WorldObjectScanner.scan(player.getServerWorld(), player.getBlockPos());
        if (objects.isEmpty()) {
            source.sendFeedback(() -> Text.translatable("ai.scan.none"), false);
            return Command.SINGLE_SUCCESS;
        }
        source.sendFeedback(() -> Text.translatable("ai.scan.header", objects.size()), false);
        BlockPos from = player.getBlockPos();
        int i = 1;
        for (WorldObjectScanner.DetectedObject o : objects) {
            final int idx = i++;
            final String line = o.describe(from);
            source.sendFeedback(() -> Text.translatable("ai.scan.entry", idx, line), false);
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
            source.sendError(Text.translatable("ai.common.players_only"));
            return 0;
        }

        AiRuntime r = rt();
        AiConfig cfg = r.getConfig();
        if (!cfg.hasApiKey()) {
            source.sendError(Text.translatable(
                    cfg.isUseLocalLlm() ? "ai.common.api_local_missing" : "ai.common.api_openai_missing",
                    r.getLoader().getConfigPath().toString()));
            return 0;
        }

        BlockPos from = player.getBlockPos();
        List<WorldObjectScanner.DetectedObject> objects = WorldObjectScanner.scan(player.getServerWorld(), from);
        if (objects.isEmpty()) {
            source.sendFeedback(() -> Text.translatable("ai.scan.none"), false);
            return Command.SINGLE_SUCCESS;
        }

        String playerId = player.getUuidAsString();
        String worldKey = player.getServerWorld().getRegistryKey().getValue().toString();
        String localeCode = AiContextSupport.getPlayerLocaleCode(player);
        source.sendFeedback(() -> Text.translatable("ai.objectify.progress", objects.size()), false);

        var server = source.getServer();
        CompletableFuture.runAsync(() -> {
            try {
                List<AiObjectInference.LabeledObject> labelled =
                        AiObjectInference.label(r.getService(), cfg, objects, from, localeCode);
                AiObjectInference.remember(playerId, worldKey, labelled, from);
                server.execute(() -> {
                    source.sendFeedback(() -> Text.translatable("ai.objectify.header", labelled.size()), false);
                    int i = 1;
                    for (AiObjectInference.LabeledObject lo : labelled) {
                        final int idx = i++;
                        final String line = lo.describe(from);
                        source.sendFeedback(() -> Text.translatable("ai.scan.entry", idx, line), false);
                    }
                });
            } catch (Exception e) {
                server.execute(() -> source.sendError(Text.translatable("ai.common.failed", e.getMessage())));
            }
        });
        return Command.SINGLE_SUCCESS;
    }

    /** Registers the player's current selection as a named object in the AI's memory (manual objectification). */
    public static int objectAdd(CommandContext<ServerCommandSource> ctx, String name) {
        ServerCommandSource source = ctx.getSource();
        ServerPlayerEntity player = source.getPlayer();
        if (player == null) {
            source.sendError(Text.translatable("ai.common.players_only"));
            return 0;
        }
        final String label = name == null ? "" : name.trim();
        if (label.isEmpty()) {
            source.sendError(Text.translatable("ai.object.name_required"));
            return 0;
        }
        int[] b = AiContextSupport.getSelectionBounds(player);
        if (b == null || b.length != 6) {
            source.sendError(Text.translatable("ai.object.no_selection"));
            return 0;
        }
        WorldObjectScanner.DetectedObject obj =
                WorldObjectScanner.fromRegion(player.getServerWorld(), b[0], b[1], b[2], b[3], b[4], b[5]);
        if (obj == null) {
            source.sendError(Text.translatable("ai.object.region_invalid"));
            return 0;
        }
        BlockPos from = player.getBlockPos();
        String worldKey = player.getServerWorld().getRegistryKey().getValue().toString();
        AiObjectInference.add(player.getUuidAsString(), worldKey,
                new AiObjectInference.LabeledObject(obj, label), from);
        final String line = obj.describe(from);
        source.sendFeedback(() -> Text.translatable("ai.object.added", label, line), false);
        return Command.SINGLE_SUCCESS;
    }

    /** Removes remembered objects matching the given name from the AI's memory. */
    public static int objectRemove(CommandContext<ServerCommandSource> ctx, String name) {
        ServerCommandSource source = ctx.getSource();
        ServerPlayerEntity player = source.getPlayer();
        if (player == null) {
            source.sendError(Text.translatable("ai.common.players_only"));
            return 0;
        }
        final String label = name == null ? "" : name.trim();
        if (label.isEmpty()) {
            source.sendError(Text.translatable("ai.object.name_required"));
            return 0;
        }
        int removed = AiObjectInference.remove(player.getUuidAsString(), label);
        if (removed == 0) {
            source.sendFeedback(() -> Text.translatable("ai.object.remove_none", label), false);
            return 0;
        }
        source.sendFeedback(() -> Text.translatable("ai.object.removed", removed, label), false);
        return Command.SINGLE_SUCCESS;
    }

    /** Lists the objects currently remembered for the player (manual + inferred). */
    public static int objectList(CommandContext<ServerCommandSource> ctx) {
        ServerCommandSource source = ctx.getSource();
        ServerPlayerEntity player = source.getPlayer();
        if (player == null) {
            source.sendError(Text.translatable("ai.common.players_only"));
            return 0;
        }
        List<String> lines = AiObjectInference.recent(player.getUuidAsString());
        if (lines.isEmpty()) {
            source.sendFeedback(() -> Text.translatable("ai.object.list_none"), false);
            return Command.SINGLE_SUCCESS;
        }
        source.sendFeedback(() -> Text.translatable("ai.object.list_header", lines.size()), false);
        int i = 1;
        for (String line : lines) {
            final int idx = i++;
            source.sendFeedback(() -> Text.translatable("ai.scan.entry", idx, line), false);
        }
        return Command.SINGLE_SUCCESS;
    }

    public static int approve(CommandContext<ServerCommandSource> ctx) {        ServerCommandSource source = ctx.getSource();
        ServerPlayerEntity player = source.getPlayer();
        if (player == null) {
            source.sendError(Text.translatable("ai.common.players_only"));
            return 0;
        }
        AiRuntime r = rt();
        List<String> cmds = r.consumePending(player.getUuidAsString());
        if (cmds == null || cmds.isEmpty()) {
            source.sendFeedback(() -> Text.translatable("ai.approve.none"), false);
            return 0;
        }
        AiContextSupport.runCommands(source, cmds, player.getUuidAsString());
        source.sendFeedback(() -> Text.translatable("ai.approve.executed", cmds.size()), false);
        return Command.SINGLE_SUCCESS;
    }

    public static int chat(CommandContext<ServerCommandSource> ctx, String message) {
        ServerCommandSource source = ctx.getSource();
        ServerPlayerEntity player = source.getPlayer();
        if (player == null) {
            source.sendError(Text.translatable("ai.common.players_only"));
            return 0;
        }
        AiRuntime r = rt();
        AiConfig cfg = r.getConfig();

        if (!cfg.hasApiKey()) {
            source.sendError(Text.translatable(
                    cfg.isUseLocalLlm() ? "ai.common.api_local_missing" : "ai.common.api_openai_missing",
                    r.getLoader().getConfigPath().toString()));
            return 0;
        }

        AiSession session = r.getSession(player.getUuidAsString());
        session.addUserMessage(message);

        String context = AiContextSupport.buildContext(source);
        String localeCode = AiContextSupport.getPlayerLocaleCode(player);
        source.sendFeedback(() -> Text.translatable("ai.chat.progress"), false);

        var server = source.getServer();
        CompletableFuture.runAsync(() -> {
            try {
                AiResponse res = r.getService().chatConversation(cfg, session.snapshot(), message, context, localeCode);
                session.addAssistantMessage(res.rawMessage());

                server.execute(() -> AiContextSupport.handleChatResponse(source, res.rawMessage()));
            } catch (Exception e) {
                server.execute(() -> source.sendError(Text.translatable("ai.common.failed", e.getMessage())));
            }
        });

        return Command.SINGLE_SUCCESS;
    }

    public static int agent(CommandContext<ServerCommandSource> ctx, String prompt) {
        ServerCommandSource source = ctx.getSource();
        ServerPlayerEntity player = source.getPlayer();
        if (player == null) {
            source.sendError(Text.translatable("ai.common.players_only"));
            return 0;
        }
        String playerId = player.getUuidAsString();

        ClarificationManager.clearSuggestions(playerId);
        return agentWithPrompt(ctx, prompt);
    }

    public static int select(CommandContext<ServerCommandSource> ctx, int choice) {
        ServerCommandSource source = ctx.getSource();
        ServerPlayerEntity player = source.getPlayer();
        if (player == null) {
            source.sendError(Text.translatable("ai.common.players_only"));
            return 0;
        }
        String playerId = player.getUuidAsString();

        if (!ClarificationManager.hasPendingSuggestions(playerId)) {
            source.sendError(Text.translatable("ai.select.no_suggestions"));
            return 0;
        }

        PromptClarification.Suggestion suggestion = ClarificationManager.getSuggestion(playerId, choice);
        if (suggestion == null) {
            source.sendError(Text.translatable("ai.select.invalid"));
            return 0;
        }

        ClarificationManager.clearSuggestions(playerId);
        player.sendMessage(Text.translatable("ai.select.chosen", suggestion.getTitle()), false);
        player.sendMessage(Text.translatable("ai.select.desc", suggestion.getDescription()), false);

        String refinedPrompt = suggestion.getRefinedPrompt();
        if (refinedPrompt.startsWith(PromptClarification.LARGE_PLAN_MARKER)) {
            String cleanPrompt = refinedPrompt.substring(PromptClarification.LARGE_PLAN_MARKER.length()).trim();
            String goal = AiPlanHandler.extractGoalFromPrompt(cleanPrompt);
            player.sendMessage(Text.translatable("ai.select.large_plan"), false);
            return AiPlanHandler.executeLargeDirectly(ctx, goal);
        }

        return agentWithPrompt(ctx, refinedPrompt);
    }

    public static int agentWithPrompt(CommandContext<ServerCommandSource> ctx, String prompt) {
        ServerCommandSource source = ctx.getSource();
        ServerPlayerEntity player = source.getPlayer();
        if (player == null) {
            source.sendError(Text.translatable("ai.common.players_only"));
            return 0;
        }

        String playerId = player.getUuidAsString();
        AiRuntime r = rt();
        AiConfig cfg = r.getConfig();

        if (!cfg.hasApiKey()) {
            source.sendError(Text.translatable(
                    cfg.isUseLocalLlm() ? "ai.common.api_local_missing" : "ai.common.api_openai_missing",
                    r.getLoader().getConfigPath().toString()));
            return 0;
        }

        AiSession session = r.getSession(playerId);
        session.clear();
        session.addUserMessage(prompt);

        String context = AiContextSupport.buildContext(source);

        int[] resolvedAnchor = AiContextSupport.resolveAnchor(source);
        if (resolvedAnchor != null) {
            boolean shouldBeAerial = AiContextSupport.isAerialStructure(prompt);
            final int[] initialAnchor = AiContextSupport.adjustAnchorForStructureType(source, resolvedAnchor, shouldBeAerial, prompt);

            String anchorString = initialAnchor[0] + "," + initialAnchor[1] + "," + initialAnchor[2];
            AiContextSupport.initialAnchorStrings.put(playerId, anchorString);
            LOG.debug("Initial anchor stored for player {}: {}", playerId, anchorString);
            source.sendFeedback(() -> Text.translatable("ai.agent.anchor_set",
                    initialAnchor[0], initialAnchor[1], initialAnchor[2]), false);
        } else {
            LOG.warn("Failed to resolve initial anchor for player {}", playerId);
        }

        source.sendFeedback(() -> Text.translatable("ai.agent.planning"), false);

        var server = source.getServer();
        CompletableFuture.runAsync(() -> {
            try {
                AiResponse res = r.getService().chat(cfg, session.snapshot(), prompt, context);
                session.addAssistantMessage(res.rawMessage());
                List<String> cmds = res.commands();

                server.execute(() -> {
                    if (cmds == null || cmds.isEmpty()) {
                        source.sendFeedback(() -> Text.translatable("ai.agent.no_commands"), false);
                        return;
                    }

                    AiContextSupport.sendAiChatMessage(source, res.rawMessage());

                    LOG.debug("AI agent generated {} commands", cmds.size());
                    for (int i = 0; i < cmds.size(); i++) {
                        LOG.debug("Command {}: {}", i + 1, cmds.get(i));
                    }

                    AiCommandRunner.executeCommandsSequentially(source, cmds, playerId, r, effectiveAutoExecute(source, cfg));
                });
            } catch (Exception e) {
                server.execute(() -> source.sendError(Text.translatable("ai.common.failed", e.getMessage())));
            }
        });

        return Command.SINGLE_SUCCESS;
    }
}


