package dev.buildpali.ai.platform.fabric.v1_21_1.command.support;

import java.util.ArrayList;
import java.util.List;

/**
 * Plan/멀티스텝 LLM 프롬프트 빌더 및 텍스트 파서.
 * <p>모두 외부 의존성 없이 순수 String 변환만 수행한다.
 * <p>원본 텍스트 블록은 의도적으로 LLM 동작에 영향을 주지 않도록 verbatim 유지된다.
 * <p>{@link dev.buildpali.ai.platform.fabric.v1_21_1.command.AiCommands}에서 분리됨.
 */
public final class AiPromptSupport {

    private static final java.util.regex.Pattern PLAN_STEP_HEADER_PATTERN =
            java.util.regex.Pattern.compile("^(PHASE|단계|Step)\\s*\\d+.*");
    private static final java.util.regex.Pattern PLAN_NUMBERED_ITEM_PATTERN =
            java.util.regex.Pattern.compile("^\\d+[.)].*");
    private static final java.util.regex.Pattern PLAN_STEP_HEADER_REPLACE_PATTERN =
            java.util.regex.Pattern.compile("^(PHASE|단계|Step)\\s*\\d+[-:.]?\\s*");
    private static final java.util.regex.Pattern PLAN_SECTION_NUMBER_PATTERN =
            java.util.regex.Pattern.compile("^(PHASE|단계|Step)\\s*(\\d+).*");
    private static final java.util.regex.Pattern NUMBERED_LINE_PATTERN =
            java.util.regex.Pattern.compile("^(\\d+)[.)].*");
    private static final java.util.regex.Pattern NEWLINE_PATTERN =
            java.util.regex.Pattern.compile("\\r?\\n");

    private static final String MATERIALS_HEADER_EN = "MATERIALS";
    private static final String MATERIALS_HEADER_KO = "재료";
    private static final String GOAL_HEADER_EN = "GOAL";
    private static final String GOAL_HEADER_KO = "목표";

    private static final int PLAN_START_MIN_STEPS = 10;
    private static final int PLAN_START_MAX_STEPS = 100;
    private static final int PLAN_START_SIMPLE_MAX_STEPS = 30;
    private static final int PLAN_START_COMPLEX_MIN_STEPS = 30;

    private static final int RELEVANT_PLAN_WINDOW_SIZE = 5;
    private static final int CONTEXT_KEEP_RECENT_LINES = 10;
    private static final int MAX_PLAN_LENGTH = 3000;
    private static final int MAX_CONTEXT_LENGTH = 2000;

    private static final int STEP_COMMANDS_MIN = 5;
    private static final int STEP_COMMANDS_MAX = 15;

    private static final String EMPTY_TEXT = "";

    private static final String CONTEXT_SUMMARY_PREFIX = "(Summary of previous ";
    private static final String CONTEXT_SUMMARY_SUFFIX = " steps omitted for brevity)\n\n";
    private static final String PLAN_TRUNCATION_NOTICE_TEMPLATE = "\n... (showing relevant section of %d total steps)";
    private static final String PREVIOUS_STEPS_CONTEXT_HEADER = "\n\nPREVIOUS STEPS CONTEXT:\n";
    private static final String USER_FEEDBACK_TEMPLATE = """


            ⭐ USER FEEDBACK (IMPORTANT!):
            The user has provided specific instructions for this step:
            %s
            Make sure to incorporate this feedback into your commands!
            """;

    private AiPromptSupport() {}

    public static String normalizePlanText(String raw) {
        if (raw == null) return EMPTY_TEXT;
        return raw.trim().replace("\r\n", "\n");
    }

    public static List<String> parsePlanIntoSteps(String planText) {
        List<String> steps = new ArrayList<>();
        if (planText == null || planText.isBlank()) return steps;

        String[] lines = NEWLINE_PATTERN.split(planText);
        StringBuilder currentStep = new StringBuilder();

        for (String line : lines) {
            String trimmed = line.trim();
            if (trimmed.isEmpty()) continue;

            if (PLAN_STEP_HEADER_PATTERN.matcher(trimmed).matches() ||
                PLAN_NUMBERED_ITEM_PATTERN.matcher(trimmed).matches()) {
                if (!currentStep.isEmpty()) {
                    steps.add(currentStep.toString().trim());
                    currentStep = new StringBuilder();
                }
                currentStep.append(PLAN_STEP_HEADER_REPLACE_PATTERN.matcher(trimmed).replaceFirst(""));
            } else if (trimmed.startsWith(MATERIALS_HEADER_EN) || trimmed.startsWith(MATERIALS_HEADER_KO)) {
                break;
            } else if (!currentStep.isEmpty() && trimmed.startsWith("-")) {
                currentStep.append(" ").append(trimmed.substring(1).trim());
            }
        }
        if (!currentStep.isEmpty()) steps.add(currentStep.toString().trim());
        return steps;
    }

    public static String buildPlanStartPrompt(String goal, String localeCode) {
        String language = AiLocaleSupport.resolvePromptLanguage(localeCode);
        return "Create a detailed Minecraft build plan for the goal below. "
                + "Return a numbered list of " + PLAN_START_MIN_STEPS + "-" + PLAN_START_MAX_STEPS + " steps depending on complexity. "
                + "For simple structures use " + PLAN_START_MIN_STEPS + "-" + PLAN_START_SIMPLE_MAX_STEPS
                + " steps, for complex structures use " + PLAN_START_COMPLEX_MIN_STEPS + "-" + PLAN_START_MAX_STEPS + " steps. "
                + "End with a short materials list. "
                + "Output plain text only and respond in " + language + ".\n"
                + "Goal: " + goal;
    }

    public static String buildPlanRefinePrompt(String goal, String currentPlan, String note, String localeCode) {
        String language = AiLocaleSupport.resolvePromptLanguage(localeCode);
        return "Revise the build plan using the change request. "
                + "Return the full revised plan as a numbered list, then a materials list. "
                + "Output plain text only and respond in " + language + ".\n"
                + "Goal: " + goal + "\n"
                + "Current plan:\n" + (currentPlan == null ? "" : currentPlan) + "\n"
                + "Change request: " + note;
    }

    public static String extractRelevantPlanSection(String fullPlan, int currentStep, int totalSteps) {
        if (fullPlan == null || fullPlan.isEmpty()) return fullPlan;

        String[] lines = NEWLINE_PATTERN.split(fullPlan);
        StringBuilder result = new StringBuilder();

        int startStep = Math.max(1, currentStep - RELEVANT_PLAN_WINDOW_SIZE);
        int endStep = Math.min(totalSteps, currentStep + RELEVANT_PLAN_WINDOW_SIZE);

        boolean inRelevantSection = false;
        int lineStepNum;

        for (String line : lines) {
            String trimmed = line.trim();
            java.util.regex.Matcher mSection = PLAN_SECTION_NUMBER_PATTERN.matcher(trimmed);
            if (mSection.matches()) {
                try {
                    lineStepNum = Integer.parseInt(mSection.group(2));
                    inRelevantSection = (lineStepNum >= startStep && lineStepNum <= endStep);
                } catch (NumberFormatException ignored) { }
            } else {
                java.util.regex.Matcher mNumbered = NUMBERED_LINE_PATTERN.matcher(trimmed);
                if (mNumbered.matches()) {
                    try {
                        lineStepNum = Integer.parseInt(mNumbered.group(1));
                        inRelevantSection = (lineStepNum >= startStep && lineStepNum <= endStep);
                    } catch (NumberFormatException ignored) { }
                }
            }
            if (trimmed.startsWith(MATERIALS_HEADER_EN) || trimmed.startsWith(MATERIALS_HEADER_KO) ||
                trimmed.startsWith(GOAL_HEADER_EN) || trimmed.startsWith(GOAL_HEADER_KO)) {
                inRelevantSection = true;
            }
            if (inRelevantSection) result.append(line).append("\n");
        }
        return result.toString();
    }

    public static String summarizePreviousContext(String fullContext, int currentStep) {
        if (fullContext == null || fullContext.isEmpty()) return fullContext;

        String[] lines = NEWLINE_PATTERN.split(fullContext);
        StringBuilder result = new StringBuilder();
        result.append(CONTEXT_SUMMARY_PREFIX)
                .append(Math.max(0, currentStep - CONTEXT_KEEP_RECENT_LINES))
                .append(CONTEXT_SUMMARY_SUFFIX);

        int startIndex = Math.max(0, lines.length - CONTEXT_KEEP_RECENT_LINES);
        for (int i = startIndex; i < lines.length; i++) {
            result.append(lines[i]).append("\n");
        }
        return result.toString();
    }

    // ------------------------------------------------------------------
    // 대용량 시스템 프롬프트 (verbatim — LLM 출력 품질 보존을 위해 원본 들여쓰기 유지)

    public static String buildPlanLargePrompt(String goal, String localeCode) {
        String language = AiLocaleSupport.resolvePromptLanguage(localeCode);
        return """
                You are creating a MULTI-STEP construction plan for a LARGE-SCALE Minecraft structure.
                This will be built in PHASES, so break it down into MAJOR STEPS that can be executed independently.

                COMPLEXITY SCALING:
                - Simple structures (small house, tower): 10-20 phases
                - Medium structures (castle, mansion): 20-40 phases
                - Large structures (village, fortress): 40-70 phases
                - Massive structures (city, kingdom, palace complex): 70-150 phases

                Each phase should be a complete, self-contained building task that can be executed in one go.

                PLANNING PHILOSOPHY:
                1. Foundation & Infrastructure (10-20%% of phases)
                   - Terrain preparation, foundations, main structure bases
                   - Road systems, pathways, walls

                2. Primary Structures (40-50%% of phases)
                   - Main buildings, towers, walls
                   - Each major building should be 3-10 phases (foundation, walls, interior, roof, details)

                3. Secondary Structures (20-30%% of phases)
                   - Supporting buildings, decorations
                   - Gardens, fountains, statues

                4. Details & Refinement (10-20%% of phases)
                   - Windows, doors, lighting
                   - Furniture, decorations, landscaping

                EXAMPLES OF PROPER BREAKDOWN:

                For "Medieval Village" (50-70 phases):
                - Phase 1-5: Town square and main road system
                - Phase 6-10: First house (foundation, walls, roof, interior, details)
                - Phase 11-15: Second house
                - Phase 16-20: Third house
                - Phase 21-23: Church (foundation, walls, tower)
                - Phase 24-26: Church (roof, interior, details)
                - Phase 27-30: Market stalls and fountain
                - Phase 31-60: More houses, blacksmith, farm buildings
                - Phase 61-70: Gardens, paths, decorations, lighting

                For "Castle Complex" (80-120 phases):
                - Phase 1-10: Outer walls and moat
                - Phase 11-15: Corner tower 1 (foundation to battlements)
                - Phase 16-20: Corner tower 2
                - Phase 21-25: Corner tower 3
                - Phase 26-30: Corner tower 4
                - Phase 31-40: Main keep (foundation, base, walls, floors)
                - Phase 41-50: Main keep (upper floors, roof, interior)
                - Phase 51-60: Great hall building
                - Phase 61-70: Barracks and armory
                - Phase 71-80: Stables and kitchens
                - Phase 81-90: Chapel and gardens
                - Phase 91-100: Gatehouse and drawbridge
                - Phase 101-120: Interior furnishings, banners, lighting, final details

                RETURN FORMAT (plain text only, in %s):

                PHASE 1: [Descriptive Phase Name]
                - What: Brief description of what to build
                - Where: Location relative to previous phases or spawn/anchor
                - Size: Key dimensions (e.g., 10x10x5 blocks)
                - Materials: Primary materials (e.g., stone bricks, oak wood, glass)

                PHASE 2: [Descriptive Phase Name]
                - What: [description]
                - Where: [location]
                - Size: [dimensions]
                - Materials: [materials]

                ... (continue for all phases)

                MATERIALS SUMMARY:
                Primary Materials:
                - [Material 1] - [estimated quantity/usage]
                - [Material 2] - [estimated quantity/usage]

                Secondary Materials:
                - [Decoration materials, torches, etc.]

                GOAL: %s

                CRITICAL RULES:
                - Each phase must be specific and actionable
                - Include spatial relationships (north of X, adjacent to Y, etc.)
                - Specify dimensions for every structure
                - Order phases logically (foundation → structure → details)
                - For buildings: foundation first, then walls, then interior, then roof, then details
                - Group related phases (all towers together, all houses together)
                - Be ambitious - create a complete, impressive structure worthy of Minecraft
                - Think like a real architect - plan systematically
                """.formatted(language, goal);
    }

    public static String buildStepExecutionPrompt(String goal, String overallPlan, String currentStepDesc,
                                                  int stepNum, int totalSteps, String previousContext,
                                                  String userFeedback, String localeCode) {
        String language = AiLocaleSupport.resolvePromptLanguage(localeCode);

        String planToUse = overallPlan;
        if (planToUse != null && planToUse.length() > MAX_PLAN_LENGTH) {
            planToUse = extractRelevantPlanSection(overallPlan, stepNum, totalSteps);
            planToUse += PLAN_TRUNCATION_NOTICE_TEMPLATE.formatted(totalSteps);
        }

        String contextToUse = previousContext;
        if (contextToUse != null && contextToUse.length() > MAX_CONTEXT_LENGTH) {
            contextToUse = summarizePreviousContext(previousContext, stepNum);
        }

        String contextInfo = contextToUse != null && !contextToUse.isEmpty()
            ? PREVIOUS_STEPS_CONTEXT_HEADER + contextToUse
            : EMPTY_TEXT;

        String feedbackInfo = userFeedback != null && !userFeedback.isEmpty()
            ? USER_FEEDBACK_TEMPLATE.formatted(userFeedback)
            : EMPTY_TEXT;

        return """
                You are executing STEP %d of %d in a multi-step construction plan.

                OVERALL GOAL: %s

                CURRENT STEP TO EXECUTE:
                %s

                FULL PLAN FOR REFERENCE:
                %s%s%s

                NOW: Generate BuildPali commands ONLY for this current step.
                - Focus ONLY on what this step describes
                - Use @offset format for all commands
                - Generate %d-%d commands for this step
                - Build systematically (foundation → structure → details)
                - Use appropriate materials for this phase
                - If user feedback is provided above, FOLLOW IT CAREFULLY

                Return ONLY the commands, one per line, no explanations.
                Respond in %s.
                """.formatted(stepNum, totalSteps, goal, currentStepDesc, planToUse, contextInfo, feedbackInfo,
                STEP_COMMANDS_MIN, STEP_COMMANDS_MAX, language);
    }
}

