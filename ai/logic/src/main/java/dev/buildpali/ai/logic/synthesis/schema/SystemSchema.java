package dev.buildpali.ai.logic.synthesis.schema;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;

/** Root of a synthesized system that joins its spatial, logic, data and mod parts and converts to and from JSON. */
public final class SystemSchema {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

    private final String name;
    private final SpatialSchema spatial;
    private final LogicSchema logic;
    private final DataSchema data;
    private final ModSchema mod;

    public SystemSchema(String name, SpatialSchema spatial, LogicSchema logic, DataSchema data, ModSchema mod) {
        this.name = name != null ? name : "UnnamedSystem";
        this.spatial = spatial;
        this.logic = logic;
        this.data = data;
        this.mod = mod;
    }

    public String getName() { return name; }
    public SpatialSchema getSpatial() { return spatial; }
    public LogicSchema getLogic() { return logic; }
    public DataSchema getData() { return data; }
    public ModSchema getMod() { return mod; }

    public String toJson() {
        return GSON.toJson(this);
    }

    public static SystemSchema fromJson(String json) {
        return GSON.fromJson(json, SystemSchema.class);
    }
}
