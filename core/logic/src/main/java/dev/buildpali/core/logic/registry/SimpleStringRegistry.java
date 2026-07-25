package dev.buildpali.core.logic.registry;
import java.util.Collections;


import java.util.Collection;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * Simple concrete registry exposing public operations.
 */
public class SimpleStringRegistry<V> extends AbstractStringRegistry<V> {

    public SimpleStringRegistry() {
        super();
    }

    public SimpleStringRegistry(Map<String, V> entries) {
        super(entries);
    }

    public synchronized void register(String key, V value) {
        put(key, value);
    }

    public synchronized V unregister(String key) {
        return remove(key);
    }

    public synchronized V get(String key) {
        return getValue(key);
    }

    public synchronized Optional<V> getOptional(String key) {
        return Optional.ofNullable(getValue(key));
    }

    public synchronized V getOrDefault(String key, V defaultValue) {
        V value = getValue(key);
        return value != null ? value : defaultValue;
    }

    public synchronized boolean contains(String key) {
        return containsKey(key);
    }

    public synchronized Collection<V> values() {
        return Collections.unmodifiableCollection(valuesSnapshot());
    }

    public synchronized Set<String> keys() {
        return Collections.unmodifiableSet(keysSnapshot());
    }
}