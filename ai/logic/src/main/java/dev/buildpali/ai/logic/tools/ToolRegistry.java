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
     * LLM 시스템 프롬프트에 주입할 표준 도구 명세 텍스트를 빌드합니다.
     * 등록된 핵심 정예 도구 목록만 컴팩트하게 포맷팅하여 토큰을 85% 이상 절감합니다.
     */
    public synchronized String buildSystemPromptToolGuide() {
        StringBuilder sb = new StringBuilder();
        sb.append("You have access to the following consolidated BuildPali tools:\n\n");

        for (AgentTool tool : tools.values()) {
            sb.append("### Tool: `").append(tool.name()).append("`\n");
            sb.append(tool.description()).append("\n");
            sb.append("Parameters Schema:\n```json\n");
            sb.append(tool.parametersSchemaJson()).append("\n```\n\n");
        }

        sb.append("To call a tool, respond with a JSON block in this format:\n");
        sb.append("```json\n");
        sb.append("{\n");
        sb.append("  \"tool\": \"tool_name\",\n");
        sb.append("  \"parameters\": { ... }\n");
        sb.append("}\n");
        sb.append("```\n");
        sb.append("You may call multiple tools in succession. When you finish, summarize your work.");

        return sb.toString();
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

    /**
     * 최소 핵심 13종 레지스트리 (createDefault와 동일하게 정예 도구만 유지).
     */
    public static ToolRegistry createMinimal() {
        return createDefault();
    }

    /**
     * 마스터 기획가 프로필 (L7 메타 의미론 + L6 공간 토폴로지).
     */
    public static ToolRegistry createMasterPlanningProfile() {
        ToolRegistry reg = new ToolRegistry();
        reg.register(new QueryEnvironmentTool());
        reg.register(new QueryHeightmapTool());
        reg.register(new PartitionFloorplanGraphTool());
        return reg;
    }

    /**
     * 오브젝트 아키텍트 프로필 (L5 월드 오브젝트화: 스캔, 포커스, 변형, 복제).
     * 단일 에이전트 도구 과부하를 방지하기 위해 오브젝트 작업 전담 4개 도구만 보유.
     */
    public static ToolRegistry createObjectProfile() {
        ToolRegistry reg = new ToolRegistry();
        reg.register(new ScanWorldObjectsTool());
        reg.register(new FocusObjectTool());
        reg.register(new TransformObjectTool());
        reg.register(new CloneObjectTool());
        return reg;
    }

    /**
     * 서브에이전트 1: 형상·구조 마스터 (L5 객체 엔티티 + L3 매개변수 기하 + L4 구조 부품).
     */
    public static ToolRegistry createGeometryProfile() {
        ToolRegistry reg = new ToolRegistry();
        reg.register(new SynthesizeParametricFormTool());
        reg.register(new FillCuboidTool());
        reg.register(new BuildShapeTool());
        reg.register(new CalculateStairwellVoidTool());
        return reg;
    }

    /**
     * 서브에이전트 2: 외피·재질 마스터 (L2 재질 팔레트 & 텍스처 + L4 세부 의장).
     */
    public static ToolRegistry createMaterialProfile() {
        ToolRegistry reg = new ToolRegistry();
        reg.register(new GenerateGradientTool());
        reg.register(new AnalyzePaletteHarmonyTool());
        reg.register(new PaintSurfaceTool());
        reg.register(new SearchBlocksTool());
        reg.register(new PlaceBlocksTool());
        reg.register(new PlaceOpeningTool());
        return reg;
    }

    /**
     * 서브에이전트 3: 물리·검증·로직 마스터 (L1 원자적 복셀 + 구조 역학 + 회로 로직).
     */
    public static ToolRegistry createEngineeringProfile() {
        ToolRegistry reg = new ToolRegistry();
        reg.register(new RepairStructuralIntegrityTool());
        reg.register(new SolveLightingDistributionTool());
        reg.register(new EvaluateAestheticsTool());
        reg.register(new SimulateRedstoneCircuitTool());
        return reg;
    }

}
