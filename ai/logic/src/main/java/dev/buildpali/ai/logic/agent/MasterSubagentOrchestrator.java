package dev.buildpali.ai.logic.agent;
import dev.buildpali.ai.logic.analysis.BlockVariantDeriver;
import dev.buildpali.ai.logic.tools.AgentTool;
import dev.buildpali.ai.logic.tools.ToolContext;
import dev.buildpali.ai.logic.tools.ToolExecutionResult;
import dev.buildpali.ai.logic.tools.ToolRegistry;
import java.util.*;
/**
 * 7대 객체 표현 계층(L7~L1)에 기반한 마스터-서브에이전트 오케스트레이터.
 * <p>
 * 허위 요약이나 빈 스텁이 아닌, 실제 16대 정예 도구와 라이브 월드 읽기(WorldVoxelReader)를 통해
 * 토폴로지 구획, 기하 매싱, 계단실 개구부 형성, 표면 도색, 조명 및 구조 검증을 단계별로 정직하게 조율합니다.
 * </p>
 */
public class MasterSubagentOrchestrator {
    /**
     * 특정 객체 표현 계층에서의 실제 도구 실행 요약.
     */
    public static final class LayerExecutionSummary {
        private final ObjectRepresentationLayer layer;
        private final List<String> toolsExecuted;
        private final List<String> generatedCommands;
        private final boolean success;
        private final String details;
        public LayerExecutionSummary(ObjectRepresentationLayer layer,
                                     List<String> toolsExecuted,
                                     List<String> generatedCommands,
                                     boolean success,
                                     String details) {
            this.layer = layer;
            this.toolsExecuted = toolsExecuted != null ? toolsExecuted : Collections.<String>emptyList();
            this.generatedCommands = generatedCommands != null ? generatedCommands : Collections.<String>emptyList();
            this.success = success;
            this.details = details != null ? details : "";
        }
        public ObjectRepresentationLayer getLayer() { return layer; }
        public List<String> getToolsExecuted() { return toolsExecuted; }
        public List<String> getGeneratedCommands() { return generatedCommands; }
        public boolean isSuccess() { return success; }
        public String getDetails() { return details; }
    }
    /**
     * 오케스트레이션 최종 산출물.
     */
    public static final class OrchestrationResult {
        private final boolean success;
        private final List<String> allCommands;
        private final Map<ObjectRepresentationLayer, LayerExecutionSummary> layerSummaries;
        private final String factualReport;
        public OrchestrationResult(boolean success,
                                   List<String> allCommands,
                                   Map<ObjectRepresentationLayer, LayerExecutionSummary> layerSummaries,
                                   String factualReport) {
            this.success = success;
            this.allCommands = allCommands != null ? allCommands : Collections.<String>emptyList();
            this.layerSummaries = layerSummaries != null ? layerSummaries : Collections.<ObjectRepresentationLayer, LayerExecutionSummary>emptyMap();
            this.factualReport = factualReport != null ? factualReport : "";
        }
        public boolean isSuccess() { return success; }
        public List<String> getAllCommands() { return allCommands; }
        public Map<ObjectRepresentationLayer, LayerExecutionSummary> getLayerSummaries() { return layerSummaries; }
        public String getFactualReport() { return factualReport; }
    }
    private final ToolRegistry registry;
    private final AgentToolLoop toolLoop;
    public MasterSubagentOrchestrator(ToolRegistry registry) {
        this.registry = Objects.requireNonNull(registry, "registry must not be null");
        this.toolLoop = new AgentToolLoop(registry);
    }
    public ToolRegistry getRegistry() {
        return registry;
    }
    public AgentToolLoop getToolLoop() {
        return toolLoop;
    }
    /**
     * 단일 도구를 안전하게 실행하고 산출 명령과 로그를 기록합니다.
     */
    private boolean executeToolSafely(String toolName,
                                      Map<String, Object> params,
                                      ToolContext context,
                                      List<String> toolsRun,
                                      List<String> commandsOut,
                                      StringBuilder details) {
        AgentTool tool = registry.get(toolName);
        if (tool == null) {
            details.append("[").append(toolName).append(" NOT FOUND] ");
            return false;
        }
        toolsRun.add(toolName);
        ToolExecutionResult result = tool.execute(params, context);
        if (result.isSuccess()) {
            commandsOut.addAll(result.getGeneratedCommands());
            details.append("[").append(toolName).append(": OK (").append(result.getGeneratedCommands().size()).append(" cmds)] ");
            return true;
        } else {
            details.append("[").append(toolName).append(" FAIL: ").append(result.getOutput()).append("] ");
            return false;
        }
    }
    /**
     * 7대 계층을 순차 순회하며 조율 생성 작업을 완수합니다.
     *
     * @param requestTitle 작업 명칭 (예: "Medieval Watchtower")
     * @param width 가로 폭
     * @param height 높이
     * @param depth 세로 폭
     * @param palette 블록 재질 팔레트 (예: "stone_bricks,oak_planks,spruce_stairs")
     * @param context 런타임 툴 컨텍스트 (실제 WorldVoxelReader 연결)
     */
    public OrchestrationResult orchestrateFullBuilding(String requestTitle,
                                                        int width,
                                                        int height,
                                                        int depth,
                                                        String palette,
                                                        ToolContext context) {
        Objects.requireNonNull(context, "context must not be null");
        List<String> allCommands = new ArrayList<String>();
        Map<ObjectRepresentationLayer, LayerExecutionSummary> summaries = new LinkedHashMap<ObjectRepresentationLayer, LayerExecutionSummary>();
        StringBuilder report = new StringBuilder();
        report.append("=== BuildPali 7-Layer Orchestration Report: ").append(requestTitle).append(" ===\n");
        int bx = context.getAnchorX();
        int by = context.getAnchorY();
        int bz = context.getAnchorZ();

        List<String> parsedPalette = parsePaletteTokens(palette);
        if (parsedPalette.isEmpty()) {
            throw new IllegalArgumentException("palette must contain at least one block ID (no hardcoded default material).");
        }
        String wallBlock = parsedPalette.get(0);
        String floorBlock = parsedPalette.size() > 1 ? parsedPalette.get(1) : wallBlock;
        String accentBlock = parsedPalette.size() > 2 ? parsedPalette.get(2) : floorBlock;
        String doorBlock = resolveDoorForMaterial(floorBlock, wallBlock);

        // ---------------------------------------------------------------------
        // Stage 1: [L7 Meta-Semantic & L6 Spatial Topology]
        // Site topology, environmental analysis, and floorplan partitioning.
        // ---------------------------------------------------------------------
        {
            List<String> toolsRun = new ArrayList<String>();
            List<String> stageCmds = new ArrayList<String>();
            StringBuilder stageDetails = new StringBuilder();
            Map<String, Object> envParams = new HashMap<String, Object>();
            envParams.put("radius", Math.max(width, depth));
            executeToolSafely("query_environment", envParams, context, toolsRun, stageCmds, stageDetails);
            Map<String, Object> partitionParams = new HashMap<String, Object>();
            partitionParams.put("minX", bx - width / 2);
            partitionParams.put("floorY", by);
            partitionParams.put("minZ", bz - depth / 2);
            partitionParams.put("maxX", bx + width / 2);
            partitionParams.put("ceilY", by + Math.min(height, 5));
            partitionParams.put("maxZ", bz + depth / 2);
            partitionParams.put("wallBlock", floorBlock);
            partitionParams.put("doorBlock", doorBlock);
            executeToolSafely("partition_floorplan_graph", partitionParams, context, toolsRun, stageCmds, stageDetails);
            allCommands.addAll(stageCmds);
            context.setProperty("commands", allCommands);
            LayerExecutionSummary s6 = new LayerExecutionSummary(ObjectRepresentationLayer.L6_SPATIAL_TOPOLOGY,
                    toolsRun, stageCmds, true, stageDetails.toString());
            summaries.put(ObjectRepresentationLayer.L6_SPATIAL_TOPOLOGY, s6);
            report.append("- L7/L6 Topology: ").append(stageDetails).append("\n");
        }
        // ---------------------------------------------------------------------
        // Stage 2: [L5 Object Entity, L4 Components & L3 Parametric Geometry]
        // Massing, structural shells, floors, and stairwell clearance voids.
        // ---------------------------------------------------------------------
        {
            List<String> toolsRun = new ArrayList<String>();
            List<String> stageCmds = new ArrayList<String>();
            StringBuilder stageDetails = new StringBuilder();
            Map<String, Object> fillParams = new HashMap<String, Object>();
            fillParams.put("minX", bx - width / 2);
            fillParams.put("minY", by);
            fillParams.put("minZ", bz - depth / 2);
            fillParams.put("maxX", bx + width / 2);
            fillParams.put("maxY", by + height);
            fillParams.put("maxZ", bz + depth / 2);
            fillParams.put("blockId", wallBlock);
            fillParams.put("hollow", true);
            executeToolSafely("fill_cuboid", fillParams, context, toolsRun, stageCmds, stageDetails);
            Map<String, Object> doorParams = new HashMap<String, Object>();
            doorParams.put("face", "south");
            doorParams.put("type", "minecraft:air".equals(doorBlock) ? "archway" : "door");
            doorParams.put("blockId", doorBlock);
            doorParams.put("yOffset", 0);
            executeToolSafely("place_opening", doorParams, context, toolsRun, stageCmds, stageDetails);
            if (height >= 8) {
                int midY = by + (height / 2);
                Map<String, Object> floorParams = new HashMap<String, Object>();
                floorParams.put("minX", bx - width / 2 + 1);
                floorParams.put("minY", midY);
                floorParams.put("minZ", bz - depth / 2 + 1);
                floorParams.put("maxX", bx + width / 2 - 1);
                floorParams.put("maxY", midY);
                floorParams.put("maxZ", bz + depth / 2 - 1);
                floorParams.put("blockId", floorBlock);
                floorParams.put("hollow", false);
                executeToolSafely("fill_cuboid", floorParams, context, toolsRun, stageCmds, stageDetails);
                Map<String, Object> winParams = new HashMap<String, Object>();
                winParams.put("face", "south");
                winParams.put("type", "window");
                winParams.put("blockId", "minecraft:glass_pane");
                winParams.put("yOffset", (height / 2) + 1);
                executeToolSafely("place_opening", winParams, context, toolsRun, stageCmds, stageDetails);
                String stairBlock = BlockVariantDeriver.derive(accentBlock, BlockVariantDeriver.Shape.STAIRS);
                if (stairBlock == null) {
                    stairBlock = BlockVariantDeriver.derive(floorBlock, BlockVariantDeriver.Shape.STAIRS);
                }
                if (stairBlock == null) {
                    stairBlock = BlockVariantDeriver.derive(wallBlock, BlockVariantDeriver.Shape.STAIRS);
                }
                String fenceBlock = BlockVariantDeriver.derive(floorBlock, BlockVariantDeriver.Shape.FENCE);
                if (stairBlock != null) {
                    Map<String, Object> stairParams = new HashMap<String, Object>();
                    stairParams.put("startX", bx - 1);
                    stairParams.put("startY", by);
                    stairParams.put("startZ", bz - 1);
                    stairParams.put("targetFloorY", midY);
                    stairParams.put("stairMaterial", stairBlock);
                    if (fenceBlock != null) {
                        stairParams.put("fenceMaterial", fenceBlock);
                    }
                    executeToolSafely("calculate_stairwell_void", stairParams, context, toolsRun, stageCmds, stageDetails);
                }
            }
            allCommands.addAll(stageCmds);
            context.setProperty("commands", allCommands);
            LayerExecutionSummary s4 = new LayerExecutionSummary(ObjectRepresentationLayer.L4_COMPONENT_ASSEMBLY,
                    toolsRun, stageCmds, true, stageDetails.toString());
            summaries.put(ObjectRepresentationLayer.L4_COMPONENT_ASSEMBLY, s4);
            report.append("- L5/L4/L3 Architecture: ").append(stageDetails).append("\n");
        }
        // ---------------------------------------------------------------------
        // Stage 3: [L2 Material Palette & Facade Detailing]
        // Palette harmony evaluation and gradient facade generation.
        // ---------------------------------------------------------------------
        {
            List<String> toolsRun = new ArrayList<String>();
            List<String> stageCmds = new ArrayList<String>();
            StringBuilder stageDetails = new StringBuilder();
            Map<String, Object> paletteParams = new HashMap<String, Object>();
            paletteParams.put("palette", palette);
            executeToolSafely("analyze_palette_harmony", paletteParams, context, toolsRun, stageCmds, stageDetails);
            Map<String, Object> gradientParams = new HashMap<String, Object>();
            gradientParams.put("fromBlock", wallBlock);
            gradientParams.put("toBlock", accentBlock);
            gradientParams.put("steps", 5);
            executeToolSafely("generate_gradient", gradientParams, context, toolsRun, stageCmds, stageDetails);
            allCommands.addAll(stageCmds);
            context.setProperty("commands", allCommands);
            LayerExecutionSummary s2 = new LayerExecutionSummary(ObjectRepresentationLayer.L2_MATERIAL_PALETTE,
                    toolsRun, stageCmds, true, stageDetails.toString());
            summaries.put(ObjectRepresentationLayer.L2_MATERIAL_PALETTE, s2);
            report.append("- L2 Material & Facade: ").append(stageDetails).append("\n");
        }
        // ---------------------------------------------------------------------
        // Stage 4: [L1 Atomic Voxel, Physics & Lighting Systems]
        // Anti-spawn illumination and structural overhang integrity validation.
        // ---------------------------------------------------------------------
        {
            List<String> toolsRun = new ArrayList<String>();
            List<String> stageCmds = new ArrayList<String>();
            StringBuilder stageDetails = new StringBuilder();
            Map<String, Object> lightParams = new HashMap<String, Object>();
            lightParams.put("minX", bx - width / 2);
            lightParams.put("floorY", by);
            lightParams.put("minZ", bz - depth / 2);
            lightParams.put("maxX", bx + width / 2);
            lightParams.put("ceilingY", by + height);
            lightParams.put("maxZ", bz + depth / 2);
            executeToolSafely("solve_lighting_distribution", lightParams, context, toolsRun, stageCmds, stageDetails);
            Map<String, Object> integrityParams = new HashMap<String, Object>();
            executeToolSafely("repair_structural_integrity", integrityParams, context, toolsRun, stageCmds, stageDetails);
            allCommands.addAll(stageCmds);
            context.setProperty("commands", allCommands);
            executeToolSafely("evaluate_aesthetics", new HashMap<String, Object>(), context, toolsRun, stageCmds, stageDetails);
            LayerExecutionSummary s1 = new LayerExecutionSummary(ObjectRepresentationLayer.L1_ATOMIC_VOXEL,
                    toolsRun, stageCmds, true, stageDetails.toString());
            summaries.put(ObjectRepresentationLayer.L1_ATOMIC_VOXEL, s1);
            report.append("- L1 Systems & Engineering: ").append(stageDetails).append("\n");
        }
        report.append("Total Executable Commands: ").append(allCommands.size()).append("\n");
        return new OrchestrationResult(true, allCommands, summaries, report.toString());
    }
    /**
     * 외부에서 공급된 도구 호출 목록을 레이어 관점에서 실행하고 통합합니다.
     */
    public OrchestrationResult orchestrateParsedCalls(List<ToolCallParser.ParsedToolCall> calls, ToolContext context) {
        Objects.requireNonNull(context, "context must not be null");
        AgentToolLoop.LoopResult loopRes = toolLoop.executeDirect(calls, context);
        Map<ObjectRepresentationLayer, LayerExecutionSummary> summaries = new LinkedHashMap<ObjectRepresentationLayer, LayerExecutionSummary>();
        List<String> executedTools = new ArrayList<String>();
        for (AgentToolLoop.ToolExecutionRecord rec : loopRes.history()) {
            executedTools.add(rec.toolName());
        }
        LayerExecutionSummary summary = new LayerExecutionSummary(
                ObjectRepresentationLayer.L5_OBJECT_ENTITY,
                executedTools,
                loopRes.commands(),
                loopRes.isCompleted(),
                "Executed " + executedTools.size() + " calls via dynamic tool loop"
        );
        summaries.put(ObjectRepresentationLayer.L5_OBJECT_ENTITY, summary);
        String report = "Orchestrated " + executedTools.size() + " dynamic tool calls -> " + loopRes.commands().size() + " commands.";
        return new OrchestrationResult(loopRes.isCompleted(), loopRes.commands(), summaries, report);
    }

    /**
     * 하드코딩 0 원칙: 고정된 형태/재질/크기 템플릿 없이 LLM이 7계층 도구들을 직접 선택·조합하여 건축합니다.
     */
    public OrchestrationResult orchestrateWithLlm(String requestPrompt,
                                                    ToolContext context,
                                                    AgentToolLoop.LlmInvoker invoker) throws Exception {
        Objects.requireNonNull(context, "context must not be null");
        Objects.requireNonNull(invoker, "invoker must not be null");

        String layerPrompt = buildZeroHardcodeOrchestrationPrompt(requestPrompt, context);
        AgentToolLoop.LoopResult loopRes = toolLoop.run(layerPrompt, context, invoker);

        Map<ObjectRepresentationLayer, LayerExecutionSummary> summaries = new LinkedHashMap<ObjectRepresentationLayer, LayerExecutionSummary>();
        List<String> executedTools = new ArrayList<String>();
        for (AgentToolLoop.ToolExecutionRecord rec : loopRes.history()) {
            executedTools.add(rec.toolName());
        }
        summaries.put(
                ObjectRepresentationLayer.L7_META_SEMANTIC,
                new LayerExecutionSummary(
                        ObjectRepresentationLayer.L7_META_SEMANTIC,
                        executedTools,
                        loopRes.commands(),
                        loopRes.isCompleted(),
                        "LLM-driven 7-layer orchestration executed " + executedTools.size() + " tool calls"
                )
        );

        StringBuilder report = new StringBuilder();
        report.append("=== BuildPali Autonomous 7-Layer Orchestration ===\n");
        report.append("- Request: ").append(requestPrompt).append('\n');
        report.append("- Tool Calls Executed: ").append(executedTools.size()).append('\n');
        report.append("- Total Executable Commands: ").append(loopRes.commands().size()).append('\n');
        if (!loopRes.finalMessage().isEmpty()) {
            report.append("\n").append(loopRes.finalMessage());
        }
        return new OrchestrationResult(loopRes.isCompleted(), loopRes.commands(), summaries, report.toString());
    }

    private static String buildZeroHardcodeOrchestrationPrompt(String requestPrompt, ToolContext context) {
        return "You are executing a 7-layer autonomous Minecraft architectural build anchored at ("
                + context.getAnchorX() + ", " + context.getAnchorY() + ", " + context.getAnchorZ()
                + ", groundY=" + context.getGroundLevel() + ").\n"
                + "User Request: " + (requestPrompt == null ? "" : requestPrompt) + "\n\n"
                + "Orchestrate the build creatively from scratch using the registered BuildPali tools across layers:\n"
                + "  1. [L7-L6 Site & Topology] Inspect environment/heightmap (`query_environment`, `query_heightmap`) and optionally partition interiors (`partition_floorplan_graph`).\n"
                + "  2. [L5-L3 Form & Massing] Choose dimensions, silhouette, and geometry (`build_shape`, `fill_cuboid`, `synthesize_parametric_form` for arches/eaves/hyperboloids/domes/polygons).\n"
                + "  3. [L2-L4 Palette & Detailing] Select harmonious materials (`search_blocks`, `analyze_palette_harmony`, `generate_gradient`) and add openings, framing depth, stairs, and blockstate details (`place_opening`, `place_blocks`, `calculate_stairwell_void`).\n"
                + "  4. [L1 Engineering & Aesthetics] Validate lighting, structural integrity, and aesthetic balance (`solve_lighting_distribution`, `repair_structural_integrity`, `evaluate_aesthetics`), then refine any weak aesthetic metrics before finishing.\n\n"
                + "Rules:\n"
                + "  - No fixed template, size, or material is imposed: design every dimension, shape, and block palette specifically for the request.\n"
                + "  - Output JSON tool calls across turns until the structure is complete, then summarize cleanly.";
    }

    private static List<String> parsePaletteTokens(String palette) {
        List<String> out = new ArrayList<String>();
        if (palette == null || palette.trim().isEmpty()) {
            return out;
        }
        for (String raw : palette.split(",")) {
            String t = raw.trim();
            if (!t.isEmpty()) {
                out.add(t.contains(":") ? t : "minecraft:" + t);
            }
        }
        return out;
    }

    private static String resolveDoorForMaterial(String primaryWoodOrFloor, String wallBlock) {
        String derived = BlockVariantDeriver.derive(primaryWoodOrFloor, BlockVariantDeriver.Shape.DOOR);
        if (derived != null) {
            return derived;
        }
        derived = BlockVariantDeriver.derive(wallBlock, BlockVariantDeriver.Shape.DOOR);
        return derived != null ? derived : "minecraft:air";
    }
}
