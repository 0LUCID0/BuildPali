package dev.buildpali.ai.logic.pipeline.modules;

import dev.buildpali.ai.logic.pipeline.AbstractBuildModule;
import dev.buildpali.ai.logic.pipeline.BuildContext;
import dev.buildpali.ai.logic.pipeline.ModuleArtifact;
import dev.buildpali.ai.logic.pipeline.ModuleResult;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public final class RedstoneOptimizationModule extends AbstractBuildModule {

    public RedstoneOptimizationModule() {
        super("redstone", "레드스톤 최적화", "회로 분석/압축/신호 경로 최적화",
                Collections.<String>emptySet(),
                new LinkedHashSet<>(Collections.singletonList("redstone.circuit.plan")),
                DEFAULT);
    }

    @Override
    public String buildSystemPrompt(BuildContext ctx) {
        StringBuilder sb = new StringBuilder();
        sb.append("당신은 BuildPali의 '레드스톤 최적화' 모듈입니다.\n");
        sb.append("역할: 레드스톤 회로를 기능 유지 상태로 더 compact하게 재구성합니다.\n");
        sb.append("핵심 목표:\n");
        sb.append("  - 긴 redstone dust run을 줄이기\n");
        sb.append("  - repeater/comparator/observer/piston을 적절히 써서 면적 축소\n");
        sb.append("  - 토치 타워와 불필요한 배선을 줄이기\n");
        sb.append("  - 신호 안정성과 유지보수성을 함께 고려하기\n");
        sb.append("출력 규칙:\n");
        sb.append("  - BuildPali 명령(@offset 형식)만 출력\n");
        sb.append("  - 첫 줄은 compact 회로 요약\n");
        sb.append("  - 같은 기능을 더 작은 footprint로 만드는 명령만 제안\n");
        sb.append("  - 절대 /bp ai 명령을 출력하지 마세요\n");
        return sb.toString();
    }

    @Override
    public String buildUserPrompt(BuildContext ctx) {
        StringBuilder sb = new StringBuilder(super.buildUserPrompt(ctx));
        if (!ctx.environmentSummary().isEmpty()) {
            sb.append("\n레드스톤 분석 요약:\n");
            sb.append(ctx.environmentSummary()).append('\n');
        }
        sb.append("\n최적화 우선순위:\n");
        sb.append("  1) 기능 유지\n");
        sb.append("  2) footprint 최소화\n");
        sb.append("  3) 신호 경로 단순화\n");
        sb.append("  4) 유지보수성 향상\n");
        return sb.toString();
    }

    @Override
    public ModuleResult parseResponse(String rawResponse, List<String> extractedCommands, BuildContext ctx) {
        ModuleResult base = super.parseResponse(rawResponse, extractedCommands, ctx);
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("commandCount", Integer.valueOf(base.commands().size()));
        data.put("goal", ctx.goal());
        data.put("subGoal", ctx.subGoal());
        data.put("environmentSummary", ctx.environmentSummary());
        data.put("compactnessFocus", "minimize dust/repeater path length");
        data.put("signalFocus", "preserve functionality while shrinking footprint");

        ModuleArtifact artifact = new ModuleArtifact("redstone.circuit.plan", data);
        return ModuleResult.builder(id())
                .commands(base.commands())
                .rawResponse(rawResponse)
                .artifact("redstone.circuit.plan", artifact)
                .note("redstone optimization " + String.format(Locale.ROOT, "%d commands", base.commands().size()))
                .note(firstLine(rawResponse))
                .build();
    }

    private static String firstLine(String rawResponse) {
        if (rawResponse == null || rawResponse.isEmpty()) {
            return "";
        }
        String[] lines = rawResponse.split("\\r?\\n", 2);
        String first = lines.length > 0 ? lines[0].trim() : "";
        return first.length() > 200 ? first.substring(0, 200) : first;
    }

    private static final String DEFAULT = "당신은 BuildPali의 '레드스톤 최적화' 모듈입니다.\n"
            + "역할: 레드스톤 회로를 분석하여 기능은 유지하고 배선/블록 수는 줄이는 BuildPali 명령만 출력합니다.\n"
            + "지침:\n"
            + "  - 긴 redstone dust chain은 repeater/observer로 분절\n"
            + "  - 토치 기반 인버터는 필요한 경우에만 사용\n"
            + "  - comparator/hopper loop는 수직 압축 우선\n"
            + "  - 가능한 경우 동일 기능을 더 작은 footprint로 재배치\n"
            + "  - 첫 줄은 회로 요약, 이후 명령만 한 줄씩\n";
}
