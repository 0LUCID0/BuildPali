package dev.buildpali.ai.logic.pipeline;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.Locale;
import java.util.Set;


import dev.buildpali.ai.logic.pipeline.modules.*;

import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 기본 모듈을 보유하는 정적 등록소.
 * 외부 확장(SPI/플러그인)도 register로 추가 가능.
 */
public final class ModuleRegistry {

    private static final Map<String, BuildModule> MODULES = new LinkedHashMap<>();

    static {
        registerDefaults();
    }

    private ModuleRegistry() {}

    public static synchronized void registerDefaults() {
        register(new TerrainModule());
        register(new RoadModule());
        register(new PlotLayoutModule());
        register(new BuildingModule());
        register(new InteriorModule());
        register(new DecorationModule());
        register(new RedstoneOptimizationModule());
        register(new NatureModule());
        register(new ValidationModule());
    }

    public static synchronized void register(BuildModule module) {
        if (module == null || module.id() == null) return;
        MODULES.put(module.id().toLowerCase(Locale.ROOT), module);
    }

    public static synchronized BuildModule get(String id) {
        if (id == null) return null;
        return MODULES.get(id.toLowerCase(Locale.ROOT));
    }

    public static synchronized Collection<BuildModule> all() {
        return Collections.unmodifiableCollection(new ArrayList<>(MODULES.values()));
    }

    public static synchronized Set<String> ids() {
        return Collections.unmodifiableSet(new LinkedHashSet<>(MODULES.keySet()));
    }
}

