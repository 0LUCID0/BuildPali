package dev.buildpali.ai.logic.pipeline.modules;

import dev.buildpali.ai.logic.pipeline.AbstractBuildModule;

import java.util.Collections;
import java.util.LinkedHashSet;

public final class NatureModule extends AbstractBuildModule {
    public NatureModule() {
        super("nature", "Nature/Landscaping", "Garden/trees/water/fountain",
              Collections.<String>emptySet(),
              new LinkedHashSet<>(Collections.singletonList("nature.plan")),
              DEFAULT);
    }

    private static final String DEFAULT = "You are the BuildPali 'Nature/Landscaping' module.\n"
        + "Role: Place gardens, trees, waterways, and fountains around the site.\n"
        + "Guidelines:\n"
        + "  - Use /bp gen tree or sapling+bonemeal for trees\n"
        + "  - Use /bp edit replace dirt grass_block for grass\n"
        + "  - Use simple cuboid + water for water features (watch for flow)\n"
        + "  - First line: landscaping concept summary\n";
}

