package dev.buildpali.core.logic.edit.pattern;

import dev.buildpali.api.edit.pattern.Pattern;
import dev.buildpali.api.edit.pattern.PatternRegistry;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

/**
 * Implementation of PatternRegistry.
 */
public class PatternRegistryImpl implements PatternRegistry {

    private final Map<String, Pattern> patternsById = new HashMap<>();

    public PatternRegistryImpl() {
        // Register built-in patterns
        registerDefaults();
    }

    private void registerDefaults() {
        // TODO: Register default patterns
    }

    @Override
    public synchronized void register(Pattern pattern) {
        Objects.requireNonNull(pattern, "pattern");
        patternsById.put(pattern.getId(), pattern);
    }

    @Override
    public synchronized void unregister(String id) {
        Objects.requireNonNull(id, "id");
        patternsById.remove(id);
    }

    @Override
    public synchronized Optional<Pattern> get(String id) {
        Objects.requireNonNull(id, "id");
        return Optional.ofNullable(patternsById.get(id));
    }

    @Override
    public synchronized java.util.Collection<Pattern> getAll() {
        return java.util.Collections.unmodifiableList(new ArrayList<>(patternsById.values()));
    }
}
