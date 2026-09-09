package dev.buildpali.ai.logic.pipeline;

import java.util.*;

/**
 * 기본 모듈 구현 베이스: 프롬프트 로더 사용, 명령은 LLM이 추출한 그대로 통과시킴.
 * 산출 아티팩트는 기본 단일 키("&lt;id&gt;.summary")로 응답 첫 줄을 노트로 저장.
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
        sb.append("\nBased on the above, generate only BuildPali commands (@offset format) that fall within this module's responsibility.");
        return sb.toString();
    }

    @Override
    public ModuleResult parseResponse(String rawResponse, List<String> extractedCommands, BuildContext ctx) {
        ModuleResult.Builder b = ModuleResult.builder(id)
                .rawResponse(rawResponse)
                .commands(extractedCommands == null ? new ArrayList<String>() : new ArrayList<>(extractedCommands));

        // 기본 산출: 모듈 ID로 노트 한 줄 저장
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("commandCount", extractedCommands == null ? 0 : extractedCommands.size());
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

