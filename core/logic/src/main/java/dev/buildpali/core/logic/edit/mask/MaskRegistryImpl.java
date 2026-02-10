package dev.buildpali.core.logic.edit.mask;

import dev.buildpali.api.edit.mask.Mask;
import dev.buildpali.api.edit.mask.MaskRegistry;
import dev.buildpali.core.logic.registry.AbstractStringRegistry;
import java.util.Collection;
import java.util.Objects;
import java.util.Optional;

/**
 * Implementation of MaskRegistry.
 */
public class MaskRegistryImpl extends AbstractStringRegistry<Mask> implements MaskRegistry {

    public MaskRegistryImpl() {
        // Register built-in masks
        registerDefaults();
    }

    private void registerDefaults() {
        register(new AllMask());
    }

    @Override
    public synchronized void register(Mask mask) {
        Objects.requireNonNull(mask, "mask");
        put(mask.getId(), mask);
    }

    @Override
    public synchronized void unregister(String id) {
        Objects.requireNonNull(id, "id");
        remove(id);
    }

    @Override
    public synchronized Optional<Mask> get(String id) {
        Objects.requireNonNull(id, "id");
        return Optional.ofNullable(getValue(id));
    }

    @Override
    public synchronized Collection<Mask> getAll() {
        return java.util.Collections.unmodifiableList((java.util.List<? extends Mask>) valuesSnapshot());
    }
}
