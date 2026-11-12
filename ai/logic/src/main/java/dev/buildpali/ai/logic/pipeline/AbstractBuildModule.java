package dev.buildpali.ai.logic.pipeline;

import dev.buildpali.ai.logic.agent.ToolCallParser;
import dev.buildpali.ai.logic.pipeline.artifacts.TerrainProfile;
import dev.buildpali.ai.logic.tools.AgentTool;
import dev.buildpali.ai.logic.tools.ToolContext;
import dev.buildpali.ai.logic.tools.ToolExecutionResult;
import dev.buildpali.ai.logic.tools.ToolRegistry;

import java.util.*;

/**
 * 기본 모듈 구현 베이스: 프롬프트 로더 사용,
 * LLM의 직접 명령어 및 도구 호출(Tool Calls)을 파싱하여 실행합니다.
 * 하드코딩된 규칙 없이, LLM이 방출한 도구/명령어만을 정직하게 처리합니다.
 */
public abstract class AbstractBuildModule implements BuildModule {

    private final String id;
    private final String displayName;
    private final String description;
    private final Set<String> required;
    private final Set<String> produced;
    private final String defaultSystemPrompt;

    protected AbstractBuildModule(String id, String displayName, String description,
                                  Set<String> required, Set<String> produced,
                                  String defaultSystemPrompt) {
        this.id = id;
        this.displayName = displayName;
        this.description = description == null ? "" : description;
        this.required = required == null ? Collections.<String>emptySet() : required;
        this.produced = produced == null ? Collections.<String>emptySet() : produced;
        this.defaultSystemPrompt = defaultSystemPrompt == null ? "" : defaultSystemPrompt;
    }

    @Override public String id() { return id; }
    @Override public String displayName() { return displayName; }
    @Override public String description() { return description; }
    @Override public Set<String> requiredArtifacts() { return required; }
    @Override public Set<String> producedArtifacts() { return produced; }

    @Override
    public String buildSystemPrompt(BuildContext ctx) {
        return PromptLoader.load(id, defaultSystemPrompt);
    }

    @Override
    public String buildUserPrompt(BuildContext ctx) {
        StringBuilder sb = new StringBuilder();
        sb.append("[Module: ").append(displayName).append("]\n");
        if (!ctx.goal().isEmpty()) sb.append("Overall goal: ").append(ctx.goal()).append('\n');
        if (!ctx.subGoal().isEmpty()) sb.append("Current step goal: ").append(ctx.subGoal()).append('\n');
        sb.append("Anchor: x=").append(ctx.anchorX())
          .append(" y=").append(ctx.anchorY())
          .append(" z=").append(ctx.anchorZ())
          .append(" (groundY=").append(ctx.groundLevel()).append(")\n");
        if (!ctx.biome().isEmpty()) sb.append("Biome: ").append(ctx.biome()).append('\n');
        if (!ctx.userFeedback().isEmpty()) sb.append("Feedback: ").append(ctx.userFeedback()).append('\n');
        if (!ctx.artifacts().isEmpty()) {
            sb.append("Previous module outputs:\n");
            for (Map.Entry<String, ModuleArtifact> e : ctx.artifacts().entrySet()) {
                sb.append("  - ").append(e.getKey()).append(": ").append(e.getValue().summary()).append('\n');
            }
        }
        if (!ctx.environmentSummary().isEmpty()) {
            sb.append("\nEnvironment Summary:\n").append(ctx.environmentSummary()).append('\n');
        }
        sb.append("\nBased on the above, generate BuildPali commands (@offset format) or Tool Calls that fall within this module's responsibility.");
        return sb.toString();
    }

    @Override
    public ModuleResult parseResponse(String rawResponse, List<String> extractedCommands, BuildContext ctx) {
        List<String> commands = extractedCommands == null ? new ArrayList<String>() : new ArrayList<>(extractedCommands);

        // LLM이 도구(Tool Call) JSON을 응답한 경우 도구 실행하여 실제 명령어 수집 (하드코딩 0)
        if (rawResponse != null && !rawResponse.isEmpty()) {
            List<ToolCallParser.ParsedToolCall> toolCalls = ToolCallParser.parseToolCalls(rawResponse);
            if (!toolCalls.isEmpty()) {
                ToolRegistry registry = ToolRegistry.createDefault();
                ToolContext toolCtx = new ToolContext(ctx.anchorX(), ctx.anchorY(), ctx.anchorZ(), ctx.groundLevel());
                if (ctx.registryQuery() != null) {
                    toolCtx.setRegistryQuery(ctx.registryQuery());
                }
                if (ctx.textureQuery() != null) {
                    toolCtx.setTextureQuery(ctx.textureQuery());
                }
                TerrainProfile prevProfile = (TerrainProfile) ctx.getArtifact(TerrainProfile.KEY);
                if (prevProfile != null && prevProfile.heightmap() != null) {
                    toolCtx.setHeightmap(prevProfile.heightmap());
                }
                for (ToolCallParser.ParsedToolCall tc : toolCalls) {
                    AgentTool tool = registry.get(tc.toolName);
                    if (tool != null) {
                        ToolExecutionResult res = tool.execute(tc.parameters, toolCtx);
                        commands.addAll(res.getGeneratedCommands());
                    }
                }
            }
        }

        ModuleResult.Builder b = ModuleResult.builder(id)
                .rawResponse(rawResponse)
                .commands(commands);

        // 기본 산출: 모듈 ID로 노트 한 줄 저장
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("commandCount", commands.size());
        data.put("subGoal", ctx.subGoal());
        ModuleArtifact art = new ModuleArtifact(id + ".summary", data);
        for (String key : produced) {
            b.artifact(key, art);
        }
        if (produced.isEmpty()) {
            b.artifact(id + ".summary", art);
        }

        if (rawResponse != null && !rawResponse.isEmpty()) {
            int nl = rawResponse.indexOf('\n');
            int cr = rawResponse.indexOf('\r');
            int end = rawResponse.length();
            if (nl >= 0 && (cr < 0 || nl < cr)) end = nl;
            else if (cr >= 0) end = cr;
            String firstLine = rawResponse.substring(0, end).trim();
            if (!firstLine.isEmpty() && firstLine.length() < 200) {
                b.note(firstLine);
            }
        }
        return b.build();
    }
}
