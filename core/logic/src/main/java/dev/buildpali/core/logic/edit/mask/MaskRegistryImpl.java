package dev.buildpali.core.logic.edit.mask;

import dev.buildpali.api.edit.mask.Mask;
import dev.buildpali.api.edit.mask.MaskRegistry;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Collection;

/**
 * Implementation of MaskRegistry.
 */
public class MaskRegistryImpl implements MaskRegistry {

    private final Map<String, Mask> masksById = new HashMap<>();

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
        masksById.put(mask.getId(), mask);
    }

    @Override
    public synchronized void unregister(String id) {
        Objects.requireNonNull(id, "id");
        masksById.remove(id);
    }

    @Override
    public synchronized Optional<Mask> get(String id) {
        Objects.requireNonNull(id, "id");
        return Optional.ofNullable(masksById.get(id));
    }

    @Override
    public synchronized Collection<Mask> getAll() {
        return java.util.Collections.unmodifiableList(new ArrayList<>(masksById.values()));
    }
}
