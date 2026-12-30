package dev.buildpali.ai.logic.tools;

import java.util.*;

/**
 * BuildPali 에이전트 도구 레지스트리.
 * <p>
 * 7대 객체 표현 계층(L7~L1)에 기반한 16대 핵심 정예 도구만 기본 등록하여
 * 도구 팽창(Tool Sprawl)과 선택 혼란을 완전히 제거하고 토큰 효율을 극대화합니다.
 */
public class ToolRegistry {

    private final Map<String, AgentTool> tools = new LinkedHashMap<>();

    public ToolRegistry() {
    }

    public synchronized void register(AgentTool tool) {
        if (tool != null) {
            tools.put(tool.name().toLowerCase(Locale.ROOT), tool);
        }
    }

    public synchronized AgentTool get(String name) {
        if (name == null) return null;
        return tools.get(name.toLowerCase(Locale.ROOT));
    }

    public synchronized Collection<AgentTool> getAllTools() {
        return Collections.unmodifiableCollection(tools.values());
    }

    public synchronized int size() {
        return tools.size();
    }

    /**
     * OpenAI/Claude 네이티브 함수 호출(tools) API에 전달할 JSON 문자열을 생성합니다.
     */
    public synchronized String toOpenAiToolsJson() {
        StringBuilder sb = new StringBuilder("[");
        int count = 0;
        for (AgentTool tool : tools.values()) {
            if (count > 0) sb.append(",");
            sb.append("{\"type\":\"function\",\"function\":{");
            sb.append("\"name\":").append(toJsonString(tool.name())).append(",");
            sb.append("\"description\":").append(toJsonString(tool.description())).append(",");
            sb.append("\"parameters\":").append(tool.parametersSchemaJson());
            sb.append("}}");
            count++;
        }
        sb.append("]");
        return sb.toString();
    }

    private static String toJsonString(String s) {
        if (s == null) return "\"\"";
        return "\"" + s.replace("\\", "\\\\").replace("\"", "\\\"").replace("\n", "\\n").replace("\r", "\\r") + "\"";
    }

    /**
     * 7대 객체 계층을 완벽히 포괄하는 16대 정예 핵심 도구만 등록된 기본 레지스트리를 생성합니다.
     */
    public static ToolRegistry createDefault() {
        ToolRegistry reg = new ToolRegistry();
        // [L7 메타 의미론 & L6 공간 토폴로지]
        reg.register(new QueryEnvironmentTool());
        reg.register(new QueryHeightmapTool());
        reg.register(new PartitionFloorplanGraphTool());
        reg.register(new SculptTerrainTool());

        // [L5 월드 오브젝트화 & 객체 엔티티]
        reg.register(new ScanWorldObjectsTool());
        reg.register(new FocusObjectTool());
        reg.register(new TransformObjectTool());
        reg.register(new CloneObjectTool());

        // [L5 객체 엔티티 & L3 기하 곡면 & L4 구조 부품]
        reg.register(new SynthesizeParametricFormTool());
        reg.register(new FillCuboidTool());
        reg.register(new BuildShapeTool());
        reg.register(new CalculateStairwellVoidTool());

        // [L2 재질 팔레트 & L4 세부 의장]
        reg.register(new GenerateGradientTool());
        reg.register(new AnalyzePaletteHarmonyTool());
        reg.register(new PaintSurfaceTool());
        reg.register(new SearchBlocksTool());
        reg.register(new PlaceBlocksTool());
        reg.register(new PlaceOpeningTool());

        // [L1 원자 복셀 & 구조 역학 & 미적 평가 & 회로]
        reg.register(new RepairStructuralIntegrityTool());
        reg.register(new SolveLightingDistributionTool());
        reg.register(new EvaluateAestheticsTool());
        reg.register(new SimulateRedstoneCircuitTool());

        return reg;
    }
}
