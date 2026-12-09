package dev.buildpali.ai.logic.pipeline.modules;

import dev.buildpali.ai.logic.analysis.StructuralIntegrityValidator;
import dev.buildpali.ai.logic.analysis.aesthetics.AestheticEvaluator;
import dev.buildpali.ai.logic.analysis.aesthetics.AestheticReport;
import dev.buildpali.ai.logic.simulation.VirtualVoxelWorld;
import dev.buildpali.ai.logic.pipeline.AbstractBuildModule;
import dev.buildpali.ai.logic.pipeline.BuildContext;
import dev.buildpali.ai.logic.pipeline.ModuleArtifact;
import dev.buildpali.ai.logic.pipeline.ModuleResult;

import java.util.*;
import dev.buildpali.ai.logic.design.StructuralAutoRepairEngine;

/**
 * 검증 모듈: LLM 호출 없이 누적된 명령 및 물리적 구조 무결성(Structural Integrity)을 검사한다.
 * (BuildPipeline.execute 도중에도 chat은 호출되지만, 시스템 프롬프트가 비어 있으면
 *  플랫폼 어댑터에서 호출을 건너뛰는 것이 권장된다. 현재 구현은 안전한 no-op 응답으로 처리.)
 */
public final class ValidationModule extends AbstractBuildModule {
    public ValidationModule() {
        super("validation", "Command & Structural Validation", "AI command and structural integrity validation",
              Collections.<String>emptySet(),
              new LinkedHashSet<>(Arrays.asList("validation.report", "structural.report", "aesthetics.report")),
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

        // 물리적 구조 무결성 검증 (부유 블록, 지지 없는 과도한 캔틸레버 검사)
        StructuralIntegrityValidator validator = new StructuralIntegrityValidator();
        StructuralIntegrityValidator.ValidationReport structuralReport =
                validator.validateCommands(extractedCommands, ctx.anchorX(), ctx.anchorY(), ctx.anchorZ(), ctx.groundLevel());

        Map<String, Object> structuralData = new LinkedHashMap<>();
        structuralData.put("passed", structuralReport.isPassed());
        structuralData.put("totalBlocks", structuralReport.getTotalBlocks());
        structuralData.put("issueCount", structuralReport.getIssues().size());
        structuralData.put("feedbackPrompt", structuralReport.toAgentFeedbackPrompt());

        List<String> autoHealCommands = Collections.emptyList();
        if (!structuralReport.isPassed()) {
            StructuralAutoRepairEngine repairEngine = new StructuralAutoRepairEngine();
            StructuralAutoRepairEngine.RepairPlan plan = repairEngine.generateRepairPlan(structuralReport, ctx.groundLevel());
            if (plan.isRepaired() && !plan.getCommands().isEmpty()) {
                autoHealCommands = plan.getCommands();
                structuralData.put("repaired", true);
                structuralData.put("repairSummary", plan.getSummary());
                structuralData.put("repairCommandsCount", autoHealCommands.size());
            }
        }

        VirtualVoxelWorld simulated = new VirtualVoxelWorld();
        simulated.executeCommands(extractedCommands);
        if (!autoHealCommands.isEmpty()) {
            simulated.executeCommands(autoHealCommands);
        }
        AestheticReport aestheticReport = new AestheticEvaluator().evaluate(simulated.getRawVoxels());
        Map<String, Object> aestheticsData = new LinkedHashMap<>();
        aestheticsData.put("skippedPreviewCommands", simulated.skippedCommandCount());
        aestheticsData.put("evaluated", aestheticReport.isEvaluated());
        aestheticsData.put("overallScore", aestheticReport.overallScore());
        aestheticsData.put("meetsTarget", aestheticReport.meetsTarget());
        aestheticsData.put("issueCount", aestheticReport.issues().size());
        aestheticsData.put("feedback", aestheticReport.toAgentFeedback());

        ModuleResult.Builder b = ModuleResult.builder(id())
                .rawResponse("")
                .commands(autoHealCommands)
                .artifact("validation.report", new ModuleArtifact("validation.report", data))
                .artifact("structural.report", new ModuleArtifact("structural.report", structuralData))
                .artifact("aesthetics.report", new ModuleArtifact("aesthetics.report", aestheticsData));

        if (simulated.skippedCommandCount() > 0) {
            b.note("Partial preview: skipped " + simulated.skippedCommandCount() + " commands when evaluating geometry.");
        }
        if (aestheticReport.isEvaluated()) {
            b.note(String.format(Locale.ROOT, "Aesthetic score: %d/100 (%s, %d issues).",
                    aestheticReport.overallScore(),
                    aestheticReport.meetsTarget() ? "PASS" : "NEEDS REVISION",
                    aestheticReport.issues().size()));
        }

        if (totalCmds == 0) {
            b.note("[WARN] Accumulated commands count is 0. Check the previous module response.");
        } else if (!structuralReport.isPassed()) {
            if (!autoHealCommands.isEmpty()) {
                b.note("Auto-repair applied: Synthesized " + autoHealCommands.size() + " load-bearing support blocks to resolve " + structuralReport.getIssues().size() + " structural flaws.");
            } else {
                b.note("[WARN] Structural validation warning: " + structuralReport.getIssues().size() + " stability flaws detected.");
            }
        } else {
            b.note(String.format(Locale.ROOT, "Validation passed: %d commands total, structural integrity verified.", totalCmds));
        }
        return b.build();
    }
}
