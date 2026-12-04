package dev.buildpali.core.logic.edit.brush;
import java.util.Collections;
import java.util.List;


import dev.buildpali.api.edit.brush.Brush;
import dev.buildpali.api.edit.brush.BrushRegistry;
import dev.buildpali.core.logic.registry.AbstractStringRegistry;
import java.util.Collection;
import java.util.Objects;
import java.util.Optional;

/**
 * Thread-safe lookup of brushes by id, seeded with the built-in sphere brush.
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
        return Collections.unmodifiableList((List<? extends Brush>) valuesSnapshot());
    }
}
