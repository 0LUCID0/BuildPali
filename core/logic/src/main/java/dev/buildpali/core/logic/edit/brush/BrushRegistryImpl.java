package dev.buildpali.core.logic.edit.brush;

import dev.buildpali.api.edit.brush.Brush;
import dev.buildpali.api.edit.brush.BrushRegistry;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

/**
 * Implementation of BrushRegistry.
 */
public class BrushRegistryImpl implements BrushRegistry {

    private final Map<String, Brush> brushesById = new HashMap<>();

    public BrushRegistryImpl() {
        // Register built-in brushes
        registerDefaults();
    }

    private void registerDefaults() {
        register(new SphereBrush("buildpali:sphere", 5));
    }

    @Override
    public synchronized void register(Brush brush) {
        Objects.requireNonNull(brush, "brush cannot be null");
        brushesById.put(brush.getId(), brush);
    }

    @Override
    public synchronized void unregister(String id) {
        Objects.requireNonNull(id, "id cannot be null");
        brushesById.remove(id);
    }

    @Override
    public synchronized Optional<Brush> get(String id) {
        Objects.requireNonNull(id, "id cannot be null");
        return Optional.ofNullable(brushesById.get(id));
    }

    @Override
    public synchronized Collection<Brush> getAll() {
        return java.util.Collections.unmodifiableList(new ArrayList<>(brushesById.values()));
    }
}
