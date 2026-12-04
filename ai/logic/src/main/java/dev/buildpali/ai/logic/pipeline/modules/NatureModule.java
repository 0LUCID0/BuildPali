package dev.buildpali.ai.logic.pipeline.modules;

import dev.buildpali.ai.logic.pipeline.AbstractBuildModule;

import java.util.Collections;
import java.util.LinkedHashSet;

/** Pipeline module that prompts the AI for gardens, trees, water and paths around the site; needs no earlier artifact. */
public final class NatureModule extends AbstractBuildModule {
    public NatureModule() {
        super("nature", "Nature/Landscaping", "Garden/trees/water/fountain",
              Collections.<String>emptySet(),
              new LinkedHashSet<>(Collections.singletonList("nature.plan")),
              DEFAULT);
    }

    private static final String DEFAULT = "You are the BuildPali 'Nature/Landscaping' module.\n"
        + "Role: Shape gardens, flora, water features, pathways, and organic terrain details around the site.\n"
        + "Rules:\n"
        + "  - Choose biome-appropriate or theme-appropriate flora, foliage, and terrain accents freely using commands or tool calls (sculpt_terrain, paint_surface, place_blocks, synthesize_parametric_form)\n"
        + "  - Output commands or tool calls only\n";
}

