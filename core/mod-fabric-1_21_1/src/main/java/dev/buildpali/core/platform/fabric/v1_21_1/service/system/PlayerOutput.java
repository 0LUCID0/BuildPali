package dev.buildpali.core.platform.fabric.v1_21_1.service.system;

import dev.buildpali.core.logic.command.OutputPolicy;
import dev.buildpali.core.platform.fabric.v1_21_1.BuildPaliCoreFabricMod;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.Text;

import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Applies each player's {@link OutputPolicy} across alias expansion hints, edit results, progress updates, and errors.
 */
public final class PlayerOutput {

    private record LastResult(String category, long timestampMs) {}

    private static final Map<String, OutputPolicy> POLICIES = new ConcurrentHashMap<>();
    private static final Map<String, Map<String, Integer>> ALIAS_COUNTS = new ConcurrentHashMap<>();
    private static final Map<String, Integer> CHAT_MILESTONES = new ConcurrentHashMap<>();
    private static final Map<String, LastResult> LAST_RESULTS = new ConcurrentHashMap<>();

    private PlayerOutput() {}

    /** Current output policy for {@code playerId}, or {@link OutputPolicy#DEFAULT} when unset. */
    public static OutputPolicy of(String playerId) {
        if (playerId == null) return OutputPolicy.DEFAULT;
        return POLICIES.getOrDefault(playerId, OutputPolicy.DEFAULT);
    }

    /** Updates {@code playerId}'s output policy (removes overrides when restored to {@link OutputPolicy#DEFAULT}). */
    public static void set(String playerId, OutputPolicy policy) {
        if (playerId == null) return;
        if (policy == null || policy.equals(OutputPolicy.DEFAULT)) {
            POLICIES.remove(playerId);
        } else {
            POLICIES.put(playerId, policy);
        }
    }

    /** Clears stored output overrides and per-alias hint counts for {@code playerId}. */
    public static void reset(String playerId) {
        if (playerId == null) return;
        POLICIES.remove(playerId);
        ALIAS_COUNTS.remove(playerId);
        LAST_RESULTS.remove(playerId);
    }

    /** Echoes the canonical command expanded from {@code aliasName} when allowed by the player's {@code output.alias_expand}. */
    public static void aliasExpanded(ServerCommandSource source, String aliasName, String canonicalCommand) {
        if (source == null || canonicalCommand == null) return;
        ServerPlayerEntity player = source.getPlayer();
        if (player == null) return;
        String playerId = player.getUuidAsString();
        OutputPolicy policy = of(playerId);
        String key = aliasName == null ? canonicalCommand : aliasName.toLowerCase(Locale.ROOT);
        Map<String, Integer> counts = ALIAS_COUNTS.computeIfAbsent(playerId, k -> new ConcurrentHashMap<>());
        int seen = counts.getOrDefault(key, 0);
        if (!policy.shouldShowAliasExpansion(seen)) return;
        counts.put(key, seen + 1);
        source.sendFeedback(() -> BuildPaliCoreFabricMod.msg("msg.output.alias_expanded", "command", canonicalCommand), false);
    }

    /** Delivers a completion summary (with optional verbose detail) to chat or action bar according to {@code output.result} and {@code output.coalesce}. */
    public static void result(ServerCommandSource source, String category, Text summary, Text verboseSuffix) {
        if (source == null || summary == null) return;
        ServerPlayerEntity player = source.getPlayer();
        if (player == null) {
            source.sendFeedback(() -> summary, false);
            return;
        }
        String playerId = player.getUuidAsString();
        OutputPolicy policy = of(playerId);
        if (policy.result() == OutputPolicy.ResultDetail.OFF) return;
        Text out = (policy.result() == OutputPolicy.ResultDetail.VERBOSE && verboseSuffix != null)
            ? summary.copy().append(verboseSuffix)
            : summary;
        long now = System.currentTimeMillis();
        LastResult prev = LAST_RESULTS.put(playerId, new LastResult(category, now));
        boolean coalesce = prev != null && policy.shouldCoalesce(category, now, prev.category(), prev.timestampMs());
        if (coalesce) {
            player.sendMessage(out, true);
        } else {
            source.sendFeedback(() -> out, false);
        }
    }

    /** Sends an asynchronous job lifecycle message (start, pause, resume, completion) under {@code output.progress}. */
    public static void progress(ServerPlayerEntity player, Text text, boolean milestone) {
        if (player == null || text == null) return;
        OutputPolicy.ProgressDisplay mode = of(player.getUuidAsString()).progress();
        if (mode == OutputPolicy.ProgressDisplay.OFF) return;
        if (mode == OutputPolicy.ProgressDisplay.ACTIONBAR) {
            player.sendMessage(text, true);
        } else if (milestone) {
            player.sendMessage(text, false);
        }
    }

    /** Sends a periodic progress update: every update on action bar, or 25%/50%/75% milestones when {@code output.progress=chat}. */
    public static void progressTick(ServerPlayerEntity player, String sessionId, double progressPercent, Text text) {
        if (player == null || text == null) return;
        OutputPolicy policy = of(player.getUuidAsString());
        OutputPolicy.ProgressDisplay mode = policy.progress();
        if (mode == OutputPolicy.ProgressDisplay.OFF) return;
        if (mode == OutputPolicy.ProgressDisplay.ACTIONBAR) {
            player.sendMessage(text, true);
            return;
        }
        if (sessionId == null) return;
        int last = CHAT_MILESTONES.getOrDefault(sessionId, 0);
        int crossed = policy.chatMilestone(progressPercent, last);
        if (crossed > 0) {
            CHAT_MILESTONES.put(sessionId, crossed);
            player.sendMessage(text, false);
        }
    }

    /** Clears progress state for {@code sessionId} and clears the action bar when {@code output.progress=actionbar}. */
    public static void clearProgress(ServerPlayerEntity player, String sessionId) {
        if (sessionId != null) {
            CHAT_MILESTONES.remove(sessionId);
        }
        if (player != null && of(player.getUuidAsString()).progress() == OutputPolicy.ProgressDisplay.ACTIONBAR) {
            player.sendMessage(BuildPaliCoreFabricMod.msg("actionbar.clear"), true);
        }
    }

    /** Sends an error message with an optional fix hint when {@code output.error_hints} is enabled. */
    public static void error(ServerCommandSource source, Text errorText, String fixHint) {
        if (source == null || errorText == null) return;
        ServerPlayerEntity player = source.getPlayer();
        boolean showHint = fixHint != null && !fixHint.isBlank()
            && (player == null || of(player.getUuidAsString()).errorHints());
        Text out = showHint
            ? errorText.copy().append(BuildPaliCoreFabricMod.msg("msg.output.error_hint", "hint", fixHint))
            : errorText;
        source.sendError(out);
    }
}
