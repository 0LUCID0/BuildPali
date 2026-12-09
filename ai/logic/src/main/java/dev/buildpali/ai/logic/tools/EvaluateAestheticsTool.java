package dev.buildpali.ai.logic.tools;

import dev.buildpali.ai.logic.analysis.aesthetics.AestheticCriteria;
import dev.buildpali.ai.logic.analysis.aesthetics.AestheticEvaluator;
import dev.buildpali.ai.logic.analysis.aesthetics.AestheticReport;
import dev.buildpali.ai.logic.simulation.VirtualVoxelWorld;
import dev.buildpali.ai.logic.tools.support.BuildContextInspector;

import java.util.Map;

/**
 * 현재까지 생성된 건축물의 복셀 배치를 정량 측정해 미적 점수와 개선 지점을 반환하는 평가 도구.
 * <p>
 * 하드코딩 0 원칙: 특정 양식이나 블록을 강요하지 않고 깊이감·실루엣·개구부·재질 구성·수직 위계·디테일 밀도를 측정해
 * 무엇이 부족하거나 과잉인지만 알려줍니다. 수정 설계와 블록 선택은 LLM이 직접 결정합니다.
 * </p>
 */
public class EvaluateAestheticsTool implements AgentTool {

    private final AestheticEvaluator evaluator = new AestheticEvaluator();

    @Override
    public String name() {
        return "evaluate_aesthetics";
    }

    @Override
    public String description() {
        return "Evaluates the current accumulated build across 9 aesthetic principles " +
                "(facade depth, opening ratio/rhythm, silhouette articulation, crown taper, " +
                "material family count, dominant share, vertical hierarchy, and block detail density). " +
                "Returns a 0-100 score and worst-first diagnostic hints without prescribing specific blocks.";
    }

    @Override
    public String parametersSchemaJson() {
        return "{\n" +
                "  \"type\": \"object\",\n" +
                "  \"properties\": {\n" +
                "    \"targetScore\": {\n" +
                "      \"type\": \"integer\",\n" +
                "      \"description\": \"Minimum target overall score 0-100 (default 75)\"\n" +
                "    },\n" +
                "    \"ignoreMetrics\": {\n" +
                "      \"type\": \"string\",\n" +
                "      \"description\": \"Optional comma-separated metrics to omit for intentional designs (e.g. 'CROWN_TAPER' for flat roofs, or 'OPENING_RATIO,OPENING_RHYTHM' for solid monuments)\"\n" +
                "    }\n" +
                "  }\n" +
                "}";
    }

    @Override
    public ToolExecutionResult execute(Map<String, Object> arguments, ToolContext context) {
        if (context == null) {
            return ToolExecutionResult.failure("Execution context is null.");
        }

        VirtualVoxelWorld world = BuildContextInspector.simulate(context);
        String coverage = world.skippedCommandCount() == 0 ? "" :
                "Partial preview: " + world.skippedCommandCount() + " commands were skipped. ";
        if (world.countNonAir() == 0) {
            return ToolExecutionResult.failure(coverage + "No placed blocks found in context. Build geometry before running evaluate_aesthetics.");
        }

        AestheticCriteria criteria = AestheticCriteria.defaults();
        if (arguments != null) {
            Object targetObj = arguments.get("targetScore");
            if (targetObj instanceof Number) {
                criteria.withTargetScore(((Number) targetObj).intValue());
            } else if (targetObj instanceof String) {
                try {
                    criteria.withTargetScore(Integer.parseInt(((String) targetObj).trim()));
                } catch (NumberFormatException ignored) {}
            }
            Object ignoreObj = arguments.get("ignoreMetrics");
            if (ignoreObj != null) {
                criteria.ignoreAll(ignoreObj.toString());
            }
        }

        AestheticReport report = evaluator.evaluate(world.getRawVoxels(), criteria);
        return ToolExecutionResult.success(coverage + report.toAgentFeedback());
    }
}
