package dev.buildpali.ai.logic.pipeline.modules;

import dev.buildpali.ai.logic.pipeline.AbstractBuildModule;

import java.util.Collections;
import java.util.LinkedHashSet;

public final class InteriorModule extends AbstractBuildModule {
    public InteriorModule() {
        super("interior", "Interior", "Flooring/stairs/doors/windows",
              new LinkedHashSet<>(Collections.singletonList("building.footprint")),
              new LinkedHashSet<>(Collections.singletonList("interior.plan")),
              DEFAULT);
    }

    private static final String DEFAULT = "You are the BuildPali 'Interior' module.\n"
        + "Role: Place flooring, stairs, doors, and windows inside an already-built structure.\n"
        + "Guidelines:\n"
        + "  - Use /bp edit fill or /bp shape cuboid (height 1) for flooring\n"
        + "  - Specify dx/dz precisely for doors/windows\n"
        + "  - Use /bp shape stairs or cuboid+stair block for stairs\n"
        + "  - First line: interior summary\n";
}

