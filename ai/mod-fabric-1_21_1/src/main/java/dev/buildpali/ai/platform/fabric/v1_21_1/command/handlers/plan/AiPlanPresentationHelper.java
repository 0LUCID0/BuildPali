package dev.buildpali.ai.platform.fabric.v1_21_1.command.handlers.plan;

import dev.buildpali.core.platform.fabric.v1_21_1.service.system.LocalizationService;
import dev.buildpali.ai.platform.fabric.v1_21_1.ai.AiConfig;
import dev.buildpali.ai.platform.fabric.v1_21_1.ai.AiRuntime;
import dev.buildpali.ai.platform.fabric.v1_21_1.ai.PlanState;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.MutableText;
import net.minecraft.text.Text;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Helper for formatting and displaying plan messages, summaries, and step parsing.
 */
public final class AiPlanPresentationHelper {
    private AiPlanPresentationHelper() {}

    private static final java.util.regex.Pattern KO_PLAN_REPLACE_PATTERN =
            java.util.regex.Pattern.compile(",\\s*\\d+-\\d+\\s*단계\\s*계획");
    private static final java.util.regex.Pattern EN_PLAN_REPLACE_PATTERN =
            java.util.regex.Pattern.compile(",\\s*\\d+-\\d+\\s*step\\s*plan");
    private static final java.util.regex.Pattern NEWLINE_PATTERN =
            java.util.regex.Pattern.compile("\\r?\\n");
    private static final java.util.regex.Pattern PLAN_STEP_HEADER_PATTERN =
            java.util.regex.Pattern.compile("^(PHASE|단계|Step)\\s*\\d+.*");
    private static final java.util.regex.Pattern PLAN_NUMBERED_ITEM_PATTERN =
            java.util.regex.Pattern.compile("^\\d+[\\.\\)].*");
    private static final java.util.regex.Pattern PLAN_STEP_HEADER_REPLACE_PATTERN =
            java.util.regex.Pattern.compile("^(PHASE|단계|Step)\\s*\\d+[:\\-\\.]?\\s*");

    public static MutableText apiMissing(AiConfig cfg, AiRuntime r) {
        return LocalizationService.translated(
                cfg.isUseLocalLlm() ? "ai.common.api_local_missing" : "ai.common.api_openai_missing",
                r.getLoader().getConfigPath().toString());
    }

    public static String extractGoalFromPrompt(String prompt) {
        String cleaned = prompt.trim();
        cleaned = KO_PLAN_REPLACE_PATTERN.matcher(cleaned).replaceAll("");
        cleaned = EN_PLAN_REPLACE_PATTERN.matcher(cleaned).replaceAll("");

        int dashIdx = cleaned.indexOf(" - ");
        if (dashIdx >= 0) {
            return cleaned.substring(0, dashIdx).trim();
        }
        return cleaned.trim();
    }

    public static List<String> parsePlanIntoSteps(String planText) {
        List<String> steps = new ArrayList<>();
        if (planText == null || planText.isBlank()) {
            return steps;
        }

        String[] lines = NEWLINE_PATTERN.split(planText);
        StringBuilder currentStep = new StringBuilder();

        for (String line : lines) {
            String trimmed = line.trim();
            if (trimmed.isEmpty()) continue;

            if (PLAN_STEP_HEADER_PATTERN.matcher(trimmed).matches() ||
                PLAN_NUMBERED_ITEM_PATTERN.matcher(trimmed).matches()) {

                if (currentStep.length() > 0) {
                    steps.add(currentStep.toString().trim());
                    currentStep = new StringBuilder();
                }

                currentStep.append(PLAN_STEP_HEADER_REPLACE_PATTERN.matcher(trimmed).replaceFirst(""));
            } else if (trimmed.startsWith("MATERIALS") || trimmed.startsWith("재료")) {
                break;
            } else if (currentStep.length() > 0 && trimmed.startsWith("-")) {
                currentStep.append(" ").append(trimmed.substring(1).trim());
            }
        }

        if (currentStep.length() > 0) {
            steps.add(currentStep.toString().trim());
        }

        return steps;
    }

    public static String buildPlanStartPrompt(String goal, String localeCode) {
        String language = localeCode != null && localeCode.toLowerCase(Locale.ROOT).startsWith("ko") ? "Korean" : "English";
        return "Create a detailed Minecraft build plan for the goal below. "
                + "Return a numbered list of 10-100 steps depending on complexity. "
                + "For simple structures use 10-30 steps, for complex structures use 30-100 steps. "
                + "End with a short materials list. "
                + "Output plain text only and respond in " + language + ".\n"
                + "Goal: " + goal;
    }

    public static void sendPlanSummary(ServerCommandSource source, PlanState state, Text header) {
        ServerPlayerEntity player = source.getPlayer();
        if (player == null) return;

        player.sendMessage(LocalizationService.translated("ai.plan.summary.header", header), false);
        player.sendMessage(LocalizationService.translated("ai.plan.summary.goal", state.getGoal()), false);
        player.sendMessage(LocalizationService.translated("ai.plan.summary.status",
                state.getStatus(), state.getRevision(), state.getLastEditedByName()), false);
        String planText = state.getPlanText();
        if (planText == null || planText.isBlank()) {
            player.sendMessage(LocalizationService.translated("ai.plan.summary.empty"), false);
            return;
        }
        for (String line : NEWLINE_PATTERN.split(planText)) {
            String trimmed = line.trim();
            if (trimmed.isEmpty()) continue;
            player.sendMessage(LocalizationService.translated("ai.plan.summary.header", trimmed), false);
        }
    }

    public static void sendLargePlanIntro(ServerPlayerEntity player, String goal, List<String> steps) {
        player.sendMessage(LocalizationService.translated("ai.plan.next.divider"), false);
        player.sendMessage(LocalizationService.translated("ai.plan.large.intro.header"), false);
        player.sendMessage(LocalizationService.translated("ai.plan.next.divider"), false);
        player.sendMessage(LocalizationService.translated("ai.plan.status.goal", goal), false);
        player.sendMessage(LocalizationService.translated("ai.plan.large.intro.total", steps.size()), false);
        player.sendMessage(Text.literal(""), false);

        for (int i = 0; i < Math.min(steps.size(), 3); i++) {
            String s = steps.get(i);
            String shortened = s.length() > 60 ? s.substring(0, 57) + "..." : s;
            player.sendMessage(LocalizationService.translated("ai.plan.large.intro.step", (i + 1), shortened), false);
        }
        if (steps.size() > 3) {
            player.sendMessage(LocalizationService.translated("ai.plan.large.intro.more", steps.size() - 3), false);
        }

        player.sendMessage(Text.literal(""), false);
        player.sendMessage(LocalizationService.translated("ai.plan.large.intro.next_cmds"), false);
        player.sendMessage(LocalizationService.translated("ai.plan.large.intro.cmd_exec"), false);
        player.sendMessage(LocalizationService.translated("ai.plan.large.intro.cmd_next"), false);
        player.sendMessage(LocalizationService.translated("ai.plan.large.intro.cmd_status"), false);
        player.sendMessage(LocalizationService.translated("ai.plan.next.divider"), false);
    }
}