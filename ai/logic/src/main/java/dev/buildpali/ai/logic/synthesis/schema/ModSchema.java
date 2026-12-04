package dev.buildpali.ai.logic.synthesis.schema;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Mod part of a synthesized system: required mods and, per mod, what to do when it is missing (for example ISOLATE). */
public final class ModSchema {
    private final List<String> requiredMods;
    private final Map<String, String> isolationFallbacks;

    public ModSchema(List<String> requiredMods, Map<String, String> isolationFallbacks) {
        this.requiredMods = requiredMods != null ? requiredMods : new ArrayList<String>();
        this.isolationFallbacks = isolationFallbacks != null ? isolationFallbacks : new HashMap<String, String>();
    }

    public List<String> getRequiredMods() { return requiredMods; }
    public Map<String, String> getIsolationFallbacks() { return isolationFallbacks; }
}
