package dev.buildpali.ai.logic.pipeline;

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

    public static final class Run {
        public final List<ModuleResult> results = new ArrayList<>();
        public final List<String> commands = new ArrayList<>();
        public final Map<String, ModuleArtifact> artifacts = new LinkedHashMap<>();
        public boolean cancelled;
        public String failureReason = "";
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

    public List<BuildModule> modules() { return java.util.Collections.unmodifiableList(modules); }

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
}

