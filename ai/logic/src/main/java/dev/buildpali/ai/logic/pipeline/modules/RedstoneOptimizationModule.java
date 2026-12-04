package dev.buildpali.ai.logic.pipeline.modules;

import dev.buildpali.ai.logic.interaction.InteractionTier;
import dev.buildpali.ai.logic.interaction.VersionLogicMatrix;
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

/** Pipeline module that prompts the AI to build compact redstone logic using parts the target Minecraft version offers. */
public final class RedstoneOptimizationModule extends AbstractBuildModule {

    public RedstoneOptimizationModule() {
        super("redstone", "Redstone & Interactive Logic Optimization", "Circuit analysis/compression/version-specific interactive logic",
                Collections.<String>emptySet(),
                new LinkedHashSet<>(Collections.singletonList("redstone.circuit.plan")),
                "");
    }

    @Override
    public String buildSystemPrompt(BuildContext ctx) {
        String version = (ctx.registryQuery() != null) ? ctx.registryQuery().getGameVersion() : "1.21.1";
        StringBuilder sb = new StringBuilder();
        sb.append("You are the BuildPali 'Redstone & Interactive Logic Optimization' module.\n");
        sb.append("Role: Design or restructure interactive logic (doors, triggers, traps, elevators, toggles) to be compact, reliable, and version-optimized.\n");
        sb.append("Current Minecraft Environment: Version ").append(version).append("\n\n");
        sb.append("Version-Specific Interactive Features available:\n");
        for (String cap : VersionLogicMatrix.getRedstoneCapabilities(version)) {
            sb.append("  • ").append(cap).append('\n');
        }
        sb.append("\nCore Goals:\n");
        sb.append("  - Utilize modern compact components (e.g. 1.21+ copper_bulb for 1-block T-flip-flops, 1.20+ chiseled_bookshelf for secret passcodes, 1.16+ target blocks for signal redirection)\n");
        sb.append("  - Reduce long dust runs, avoid bulky repeater ladders, and conceal wiring inside 1-block wall cavities\n");
        sb.append("  - Balance signal stability and maintainability\n");
        sb.append("Output Rules:\n");
        sb.append("  - Output only BuildPali commands (@offset format) or Tool Calls (e.g. place_blocks, query_interactive_logic)\n");
        sb.append("  - First line: compact circuit summary\n");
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
        String version = (ctx.registryQuery() != null) ? ctx.registryQuery().getGameVersion() : "1.21.1";
        sb.append("\nInteractive Design Guidance:\n");
        sb.append(VersionLogicMatrix.recommendArchitecture(InteractionTier.REDSTONE_SURVIVAL, ctx.goal(), version));
        sb.append("\nOptimization Priorities:\n");
        sb.append("  1) Preserve functionality\n");
        sb.append("  2) Minimize footprint & hide wiring\n");
        sb.append("  3) Leverage version-specific primitives\n");
        sb.append("  4) Simplify signal paths\n");
        return sb.toString();
    }

    @Override
    public ModuleResult parseResponse(String rawResponse, List<String> extractedCommands, BuildContext ctx) {
        ModuleResult base = super.parseResponse(rawResponse, extractedCommands, ctx);
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("commandCount", base.commands().size());
        data.put("rawResponseLength", rawResponse == null ? 0 : rawResponse.length());

        ModuleResult.Builder b = ModuleResult.builder(id())
                .rawResponse(rawResponse)
                .commands(base.commands())
                .artifact("redstone.circuit.plan", new ModuleArtifact("redstone.circuit.plan", data));

        for (String note : base.notes()) {
            b.note(note);
        }
        if (base.notes().isEmpty()) {
            b.note(String.format(Locale.ROOT, "Redstone optimization completed: %d commands", base.commands().size()));
        }
        return b.build();
    }
}
