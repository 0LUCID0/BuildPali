package dev.buildpali.ai.logic.pipeline;
import java.util.Collections;


import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

/**
 * 모듈 시퀀스를 LLM과 함께 실행하는 오케스트레이터.
 * 각 모듈의 산출 아티팩트는 다음 모듈의 BuildContext에 자동으로 누적된다.
 */
public final class BuildPipeline {

    /**
     * 반복 실행 중 종료 여부를 판정한다.
     */
    public interface GoalReachedEvaluator {
        boolean isGoalReached(BuildContext latestContext, Run cycleRun, int iterationIndex);
    }

    public static final class Run {
        public final List<ModuleResult> results = new ArrayList<>();
        public final List<String> commands = new ArrayList<>();
        public final Map<String, ModuleArtifact> artifacts = new LinkedHashMap<>();
        public boolean cancelled;
        public String failureReason = "";
    }

    /**
     * 파이프라인 반복 실행 결과(여러 cycle의 누적).
     */
    public static final class RecursiveRun {
        public final List<Run> cycles = new ArrayList<>();
        public final List<ModuleResult> results = new ArrayList<>();
        public final List<String> commands = new ArrayList<>();
        public final Map<String, ModuleArtifact> artifacts = new LinkedHashMap<>();
        public boolean goalReached;
        public int iterations;
        public String stopReason = "";
    }

    private final List<BuildModule> modules;
    private final ChatFn chat;
    private Consumer<BuildModule> onModuleStart;
    private Consumer<ModuleResult> onModuleEnd;
    private Consumer<String> onError;

    public BuildPipeline(List<BuildModule> modules, ChatFn chat) {
        this.modules = modules == null ? new ArrayList<BuildModule>() : new ArrayList<>(modules);
        this.chat = chat;
    }

    public BuildPipeline onModuleStart(Consumer<BuildModule> c) { this.onModuleStart = c; return this; }
    public BuildPipeline onModuleEnd(Consumer<ModuleResult> c) { this.onModuleEnd = c; return this; }
    public BuildPipeline onError(Consumer<String> c) { this.onError = c; return this; }

    public List<BuildModule> modules() { return Collections.unmodifiableList(modules); }

    public Run execute(BuildContext initial) {
        Run run = new Run();
        BuildContext ctx = initial == null ? BuildContext.builder().build() : initial;

        for (BuildModule m : modules) {
            if (onModuleStart != null) {
                try { onModuleStart.accept(m); } catch (Exception ignored) {}
            }
            ModuleResult result;
            try {
                String sys = m.buildSystemPrompt(ctx);
                String usr = m.buildUserPrompt(ctx);
                ChatFn.ChatResult cr = chat.call(sys, usr, ctx.environmentSummary());
                result = m.parseResponse(cr.rawResponse, cr.extractedCommands, ctx);
            } catch (Exception e) {
                String msg = "module " + m.id() + " failed: " + e.getMessage();
                if (onError != null) {
                    try { onError.accept(msg); } catch (Exception ignored) {}
                }
                result = ModuleResult.failure(m.id(), msg);
            }

            run.results.add(result);
            run.commands.addAll(result.commands());
            run.artifacts.putAll(result.artifacts());
            ctx = ctx.withMergedArtifacts(result.artifacts());

            if (onModuleEnd != null) {
                try { onModuleEnd.accept(result); } catch (Exception ignored) {}
            }

            if (!result.success()) {
                run.cancelled = true;
                run.failureReason = result.errorMessage();
                break;
            }
        }
        return run;
    }

    /**
     * 목표 달성 조건을 만족할 때까지 파이프라인을 반복 실행한다.
     *
     * <p>각 cycle 종료 후 산출 아티팩트를 다음 cycle 컨텍스트로 누적한다.</p>
     */
    public RecursiveRun executeRecursively(BuildContext initial,
                                          int maxIterations,
                                          GoalReachedEvaluator evaluator) {
        RecursiveRun recursive = new RecursiveRun();
        int safeMax = maxIterations <= 0 ? 1 : maxIterations;

        BuildContext ctx = initial == null ? BuildContext.builder().build() : initial;
        for (int i = 1; i <= safeMax; i++) {
            Run cycle = execute(ctx);
            recursive.cycles.add(cycle);
            recursive.results.addAll(cycle.results);
            recursive.commands.addAll(cycle.commands);
            recursive.artifacts.putAll(cycle.artifacts);
            recursive.iterations = i;

            ctx = ctx.withMergedArtifacts(cycle.artifacts);

            if (cycle.cancelled) {
                recursive.goalReached = false;
                recursive.stopReason = cycle.failureReason == null || cycle.failureReason.isEmpty()
                        ? "cancelled"
                        : cycle.failureReason;
                break;
            }

            boolean reached = evaluator != null && evaluator.isGoalReached(ctx, cycle, i);
            if (reached) {
                recursive.goalReached = true;
                recursive.stopReason = "goal-reached";
                break;
            }

            if (i == safeMax) {
                recursive.goalReached = false;
                recursive.stopReason = "max-iterations";
            }
        }
        return recursive;
    }
}

