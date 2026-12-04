package dev.buildpali.ai.logic.pipeline.modules;

import dev.buildpali.ai.logic.pipeline.AbstractBuildModule;

import java.util.Collections;
import java.util.LinkedHashSet;

/** Pipeline module that prompts the AI to fit floors, stairs, doors, windows and lighting into a placed building footprint. */
public final class InteriorModule extends AbstractBuildModule {
    public InteriorModule() {
        super("interior", "Interior", "Flooring/stairs/doors/windows",
              new LinkedHashSet<>(Collections.singletonList("building.footprint")),
              new LinkedHashSet<>(Collections.singletonList("interior.plan")),
              DEFAULT);
    }

    private static final String DEFAULT = "You are the BuildPali 'Interior' module.\n"
        + "Role: Design and place room partitions, flooring, stairs, doors, windows, lighting, and furnishings matching the structure.\n"
        + "Rules:\n"
        + "  - Use BuildPali commands or tool calls (partition_floorplan_graph, calculate_stairwell_void, solve_lighting_distribution, place_opening, place_blocks)\n"
        + "  - Choose materials and BlockState orientations (facing, half, open) freely to match the architectural theme\n"
        + "  - Output commands or tool calls only\n";
}

