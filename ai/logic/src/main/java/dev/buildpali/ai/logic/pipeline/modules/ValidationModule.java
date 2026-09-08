package dev.buildpali.ai.logic.pipeline.modules;

import dev.buildpali.ai.logic.pipeline.AbstractBuildModule;
import dev.buildpali.ai.logic.pipeline.BuildContext;
import dev.buildpali.ai.logic.pipeline.ModuleArtifact;
import dev.buildpali.ai.logic.pipeline.ModuleResult;

import java.util.*;

/**
 * 검증 모듈: LLM 호출 없이 누적된 명령을 검사한다.
 * (BuildPipeline.execute 도중에도 chat은 호출되지만, 시스템 프롬프트가 비어 있으면
 *  플랫폼 어댑터에서 호출을 건너뛰는 것이 권장된다. 현재 구현은 안전한 no-op 응답으로 처리.)
 */
public final class ValidationModule extends AbstractBuildModule {
    public ValidationModule() {
        super("validation", "Command Validation", "AI command post-processing/validation",
              Collections.<String>emptySet(),
              new LinkedHashSet<>(Collections.singletonList("validation.report")),
              "");
    }

    @Override
    public String buildSystemPrompt(BuildContext ctx) {
        // 빈 시스템 프롬프트 → 플랫폼 어댑터가 LLM 호출을 스킵하도록 신호.
        return "";
    }

    @Override
    public String buildUserPrompt(BuildContext ctx) {
        return "";
    }

    @Override
    public ModuleResult parseResponse(String rawResponse, List<String> extractedCommands, BuildContext ctx) {
        // 누적 아티팩트에서 모듈별 명령 수를 합산
        int totalCmds = 0;
        Map<String, Object> data = new LinkedHashMap<>();
        for (Map.Entry<String, ModuleArtifact> e : ctx.artifacts().entrySet()) {
            Object n = e.getValue().data().get("commandCount");
            if (n instanceof Number) totalCmds += ((Number) n).intValue();
        }
        data.put("totalCommandCount", totalCmds);
        data.put("artifactKeys", new ArrayList<>(ctx.artifacts().keySet()));

        ModuleResult.Builder b = ModuleResult.builder(id())
                .rawResponse("")
                .commands(Collections.<String>emptyList())
                .artifact("validation.report", new ModuleArtifact("validation.report", data));

        if (totalCmds == 0) {
            b.note("⚠ Accumulated commands count is 0. Check the previous module response.");
        } else {
            b.note(String.format(Locale.ROOT, "Validation passed: collected %d commands total.", totalCmds));
        }
        return b.build();
    }
}

