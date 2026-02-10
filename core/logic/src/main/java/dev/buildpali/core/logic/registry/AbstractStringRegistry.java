package dev.buildpali.core.logic.registry;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/**
 * Base registry implementation for string-keyed registries.
 * Provides common map handling and snapshot helpers.
 */
public abstract class AbstractStringRegistry<V> {

    private final Map<String, V> entries;

    protected AbstractStringRegistry() {
        this(new HashMap<>());
    }

    protected AbstractStringRegistry(Map<String, V> entries) {
        this.entries = entries;
    }

    protected synchronized void put(String key, V value) {
        entries.put(key, value);
    }

    protected synchronized V remove(String key) {
        return entries.remove(key);
    }

    protected synchronized V getValue(String key) {
        return entries.get(key);
    }

    protected synchronized boolean containsKey(String key) {
        return entries.containsKey(key);
    }

    protected synchronized Collection<V> valuesSnapshot() {
        return new ArrayList<>(entries.values());
    }

    protected synchronized Set<String> keysSnapshot() {
        return new HashSet<>(entries.keySet());
    }
}