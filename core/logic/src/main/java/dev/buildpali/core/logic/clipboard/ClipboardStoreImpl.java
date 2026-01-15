package dev.buildpali.core.logic.clipboard;

import dev.buildpali.api.clipboard.ClipboardStore;
import dev.buildpali.api.clipboard.ClipboardData;
import dev.buildpali.api.annotations.SPI;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;

/**
 * SPI implementation of ClipboardStore.
 * Manages in-memory clipboard storage and retrieval.
 */
@SPI
public class ClipboardStoreImpl implements ClipboardStore {

    private final Map<String, ClipboardData> clipboards = new HashMap<>();

    @Override
    public void save(String name, ClipboardData data) {
        Objects.requireNonNull(name, "name cannot be null");
        Objects.requireNonNull(data, "data cannot be null");
        clipboards.put(name, data);
    }

    @Override
    public ClipboardData load(String name) {
        Objects.requireNonNull(name, "name cannot be null");
        return clipboards.get(name);
    }

    @Override
    public boolean exists(String name) {
        Objects.requireNonNull(name, "name cannot be null");
        return clipboards.containsKey(name);
    }

    @Override
    public void delete(String name) {
        Objects.requireNonNull(name, "name cannot be null");
        clipboards.remove(name);
    }

    /**
     * Get count of stored clipboards.
     */
    public int size() {
        return clipboards.size();
    }
}
