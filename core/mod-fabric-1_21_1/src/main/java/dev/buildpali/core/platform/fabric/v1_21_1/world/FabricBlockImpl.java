package dev.buildpali.core.platform.fabric.v1_21_1.world;

import dev.buildpali.api.world.Block;

import java.util.Collections;
import java.util.HashMap;
import java.util.Map;

/**
 * Simple Block implementation for Fabric
 */
public class FabricBlockImpl implements Block {
    private final String id;
    private final Map<String, String> properties;

    public FabricBlockImpl(String id) {
        this.id = id;
        this.properties = Collections.emptyMap();
    }

    public FabricBlockImpl(String id, Map<String, String> properties) {
        this.id = id;
        this.properties = properties != null ? new HashMap<>(properties) : Collections.emptyMap();
    }

    @Override
    public String getId() {
        return id;
    }

    @Override
    public Map<String, String> getProperties() {
        return Collections.unmodifiableMap(properties);
    }

    @Override
    public Block withProperty(String name, String value) {
        Map<String, String> newProps = new HashMap<>(properties);
        newProps.put(name, value);
        return new FabricBlockImpl(id, newProps);
    }

    @Override
    public boolean equals(Object obj) {
        if (this == obj) return true;
        if (!(obj instanceof Block)) return false;
        return id.equals(((Block) obj).getId());
    }

    @Override
    public int hashCode() {
        return id.hashCode();
    }

    @Override
    public String toString() {
        return id;
    }
}

