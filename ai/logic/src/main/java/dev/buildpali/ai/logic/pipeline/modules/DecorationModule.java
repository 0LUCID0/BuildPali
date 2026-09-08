package dev.buildpali.ai.logic.pipeline.modules;

import dev.buildpali.ai.logic.pipeline.AbstractBuildModule;

import java.util.Collections;
import java.util.LinkedHashSet;

public final class DecorationModule extends AbstractBuildModule {
    public DecorationModule() {
        super("decoration", "Decoration", "Lighting/furniture/signs/fences",
              Collections.<String>emptySet(),
              new LinkedHashSet<>(Collections.singletonList("decoration.plan")),
              DEFAULT);
    }

    private static final String DEFAULT = "You are the BuildPali 'Decoration' module.\n"
        + "Role: Place decorative elements (lighting, flowerpots, fences, signs) on the exterior/interior.\n"
        + "Guidelines:\n"
        + "  - Place lighting (lantern/torch/sea_lantern) at regular intervals\n"
        + "  - Furniture uses stairs/slabs/carpets combinations\n"
        + "  - First line: decoration concept summary\n";
}

