package dev.buildpali.ai.logic.pipeline;

import java.util.*;

/**
 * 시나리오별 모듈 조합. 기본 프리셋: house, tower, garden, road, redstone, village, city, settlement, complex.
 */
public final class PipelinePresets {

    private static final Map<String, List<String>> PRESETS = new LinkedHashMap<>();

    static {
        PRESETS.put("house",      Arrays.asList("terrain", "building", "interior", "decoration", "validation"));
        PRESETS.put("tower",      Arrays.asList("terrain", "building", "decoration", "validation"));
        PRESETS.put("garden",     Arrays.asList("terrain", "nature", "decoration", "validation"));
        PRESETS.put("road",       Arrays.asList("terrain", "road", "validation"));
        PRESETS.put("redstone",   Arrays.asList("redstone", "validation"));
        PRESETS.put("village",    Arrays.asList("terrain", "road", "plotLayout", "building", "interior", "decoration", "nature", "validation"));
        PRESETS.put("settlement", Arrays.asList("terrain", "road", "plotLayout", "building", "interior", "decoration", "nature", "validation"));
        PRESETS.put("district",   Arrays.asList("road", "plotLayout", "building", "interior", "decoration", "nature", "validation"));
        PRESETS.put("city",       Arrays.asList("terrain", "road", "plotLayout", "building", "interior", "decoration", "nature", "validation"));
        PRESETS.put("complex",    new ArrayList<>(ModuleRegistry.ids()));
    }

    private PipelinePresets() {}

    public static synchronized void define(String name, List<String> moduleIds) {
        if (name == null || moduleIds == null) return;
        PRESETS.put(name.toLowerCase(Locale.ROOT), new ArrayList<>(moduleIds));
    }

    public static List<String> get(String name) {
        if (name == null) return Collections.emptyList();
        List<String> v = PRESETS.get(name.toLowerCase(Locale.ROOT));
        return v == null ? Collections.<String>emptyList() : Collections.unmodifiableList(v);
    }

    public static Set<String> names() {
        return Collections.unmodifiableSet(PRESETS.keySet());
    }

    public static List<BuildModule> resolve(String name) {
        List<BuildModule> out = new ArrayList<>();
        for (String id : get(name)) {
            BuildModule m = ModuleRegistry.get(id);
            if (m != null) out.add(m);
        }
        return out;
    }
}
