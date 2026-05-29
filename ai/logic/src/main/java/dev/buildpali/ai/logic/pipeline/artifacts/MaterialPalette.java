package dev.buildpali.ai.logic.pipeline.artifacts;

import dev.buildpali.ai.logic.pipeline.ModuleArtifact;

import java.util.*;

/**
 * 재료 팔레트(주재료, 부재료, 장식재). 모든 모듈이 자유롭게 참조 가능.
 */
public final class MaterialPalette extends ModuleArtifact {

    public static final String KEY = "material.palette";

    private final String primary;
    private final String secondary;
    private final List<String> accents;

    public MaterialPalette(String primary, String secondary, List<String> accents) {
        super(KEY, build(primary, secondary, accents));
        this.primary = primary == null ? "" : primary;
        this.secondary = secondary == null ? "" : secondary;
        this.accents = accents == null ? Collections.<String>emptyList()
                : Collections.unmodifiableList(new ArrayList<>(accents));
    }

    private static Map<String, Object> build(String p, String s, List<String> a) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("primary", p == null ? "" : p);
        m.put("secondary", s == null ? "" : s);
        m.put("accents", a == null ? Collections.<String>emptyList() : new ArrayList<>(a));
        return m;
    }

    public String primary() { return primary; }
    public String secondary() { return secondary; }
    public List<String> accents() { return accents; }
}

