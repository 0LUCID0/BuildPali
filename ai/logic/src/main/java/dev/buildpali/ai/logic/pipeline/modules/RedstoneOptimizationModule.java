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
        super("redstone", "Redstone Optimization", "Circuit analysis/compression/signal path optimization",
                Collections.<String>emptySet(),
                new LinkedHashSet<>(Collections.singletonList("redstone.circuit.plan")),
                DEFAULT);
    }

    @Override
    public String buildSystemPrompt(BuildContext ctx) {
        StringBuilder sb = new StringBuilder();
        sb.append("You are the BuildPali 'Redstone Optimization' module.\n");
        sb.append("Role: Restructure redstone circuits to be more compact while maintaining functionality.\n");
        sb.append("Core Goals:\n");
        sb.append("  - Reduce long redstone dust runs\n");
        sb.append("  - Use repeater/comparator/observer/piston to reduce footprint\n");
        sb.append("  - Reduce torch towers and unnecessary wiring\n");
        sb.append("  - Balance signal stability and maintainability\n");
        sb.append("Output Rules:\n");
        sb.append("  - Output only BuildPali commands (@offset format)\n");
        sb.append("  - First line: compact circuit summary\n");
        sb.append("  - Suggest only commands that achieve the same function in a smaller footprint\n");
        sb.append("  - Never output /bp ai commands\n");
        return sb.toString();
    }

    @Override
    public String buildUserPrompt(BuildContext ctx) {
        StringBuilder sb = new StringBuilder(super.buildUserPrompt(ctx));
        if (!ctx.environmentSummary().isEmpty()) {
            sb.append("\nRedstone Analysis Summary:\n");
            sb.append(ctx.environmentSummary()).append('\n');
        }
        sb.append("\nOptimization Priorities:\n");
        sb.append("  1) Preserve functionality\n");
        sb.append("  2) Minimize footprint\n");
        sb.append("  3) Simplify signal paths\n");
        sb.append("  4) Improve maintainability\n");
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
        int nl = rawResponse.indexOf('\n');
        int cr = rawResponse.indexOf('\r');
        int end = rawResponse.length();
        if (nl >= 0 && (cr < 0 || nl < cr)) end = nl;
        else if (cr >= 0) end = cr;
        String first = rawResponse.substring(0, end).trim();
        return first.length() > 200 ? first.substring(0, 200) : first;
    }

    private static final String DEFAULT = "You are the BuildPali 'Redstone Optimization' module.\n"
            + "Role: Analyze redstone circuits and output only BuildPali commands that maintain function while reducing wiring/block count.\n"
            + "Guidelines:\n"
            + "  - Break long redstone dust chains with repeater/observer\n"
            + "  - Use torch-based inverters only when necessary\n"
            + "  - Prefer vertical compression for comparator/hopper loops\n"
            + "  - Rearrange to achieve the same function in a smaller footprint when possible\n"
            + "  - First line: circuit summary; then one command per line\n";
}
