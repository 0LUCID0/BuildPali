package dev.buildpali.core.logic.clipboard;

import dev.buildpali.api.world.Block;

import java.util.Collections;
import java.util.HashMap;
import java.util.Map;

/**
 * A block as a file holds it: id, properties and, for a block entity, its data as SNBT text (see
 * {@link Block#getDataKey()}). What format readers put in a clipboard; the platform turns it into game blocks on paste.
 */
public final class StoredBlock implements Block {
    private final String id;
    private final Map<String, String> properties;
    private final String data;

    public StoredBlock(String id, Map<String, String> properties, String data) {
        this.id = id;
        this.properties = properties == null ? Collections.<String, String>emptyMap() : properties;
        this.data = data;
    }

    public StoredBlock(String id) {
        this(id, null, null);
    }

    /** "minecraft:oak_stairs[facing=east,half=bottom]" as id + properties, with optional block-entity SNBT. */
    public static StoredBlock parse(String state, String data) {
        int open = state.indexOf('[');
        if (open < 0 || !state.endsWith("]")) return new StoredBlock(state, null, data);
        Map<String, String> props = new HashMap<>();
        String body = state.substring(open + 1, state.length() - 1);
        if (!body.isEmpty()) {
            for (String kv : body.split(",")) {
                int eq = kv.indexOf('=');
                if (eq > 0) props.put(kv.substring(0, eq).trim(), kv.substring(eq + 1).trim());
            }
        }
        return new StoredBlock(state.substring(0, open), props, data);
    }

    @Override public String getId() { return id; }
    @Override public Map<String, String> getProperties() { return properties; }
    @Override public String getDataKey() { return data; }

    @Override
    public Block withProperty(String name, String value) {
        Map<String, String> next = new HashMap<>(properties);
        next.put(name, value);
        return new StoredBlock(id, next, data);
    }
}
