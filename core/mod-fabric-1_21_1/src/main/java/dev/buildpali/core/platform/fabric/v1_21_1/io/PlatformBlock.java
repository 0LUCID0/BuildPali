package dev.buildpali.core.platform.fabric.v1_21_1.io;

import dev.buildpali.api.world.Block;

import java.util.Collections;
import java.util.Map;
import java.util.HashMap;

/**
 * Simple platform Block wrapper that carries a block id string and properties map into core logic.
 * Extended to optionally carry BlockEntity NBT as a map.
 */
public final class PlatformBlock implements Block {
    private final String id;
    private final Map<String, String> properties;
    private final Map<String, Object> nbt;

    public PlatformBlock(String id) { this(id, Collections.emptyMap(), null); }
    public PlatformBlock(String id, Map<String, String> properties) { this(id, properties, null); }
    public PlatformBlock(String id, Map<String, String> properties, Map<String, Object> nbt) {
        this.id = id == null ? "minecraft:air" : id;
        this.properties = properties == null ? Collections.emptyMap() : Collections.unmodifiableMap(new HashMap<>(properties));
        this.nbt = nbt == null ? null : Collections.unmodifiableMap(new HashMap<>(nbt));
    }

    @Override public String getId() { return id; }
    @Override public Map<String, String> getProperties() { return properties; }

    @Override
    public Block withProperty(String name, String value) {
        if (name == null) return this;
        Map<String, String> copy = new HashMap<>(properties);
        if (value == null) copy.remove(name); else copy.put(name, value);
        return new PlatformBlock(this.id, copy, this.nbt);
    }

    public Map<String, Object> getNbt() { return nbt; }

    public Block withNbt(Map<String, Object> nbtData) {
        return new PlatformBlock(this.id, this.properties, nbtData);
    }
}
