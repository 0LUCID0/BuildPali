package dev.buildpali.core.logic.edit.brush;

import dev.buildpali.api.edit.brush.Brush;
import dev.buildpali.api.edit.brush.BrushRegistry;
import dev.buildpali.core.logic.registry.AbstractStringRegistry;
import java.util.Collection;
import java.util.Objects;
import java.util.Optional;

/**
 * Implementation of BrushRegistry.
 */
public class BrushRegistryImpl extends AbstractStringRegistry<Brush> implements BrushRegistry {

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
        put(brush.getId(), brush);
    }

    @Override
    public synchronized void unregister(String id) {
        Objects.requireNonNull(id, "id cannot be null");
        remove(id);
    }

    @Override
    public synchronized Optional<Brush> get(String id) {
        Objects.requireNonNull(id, "id cannot be null");
        return Optional.ofNullable(getValue(id));
    }

    @Override
    public synchronized Collection<Brush> getAll() {
        return java.util.Collections.unmodifiableList((java.util.List<? extends Brush>) valuesSnapshot());
    }
}
