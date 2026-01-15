package dev.buildpali.api.edit.pattern;

import java.util.Collection;
import java.util.Optional;

import dev.buildpali.api.annotations.SPI;

/**
 * Registry for managing all Pattern implementations.
 *
 * This SPI is implemented by the Core module. It maintains a mapping between
 * pattern identifiers and their corresponding Pattern instances. Platforms
 * must not provide implementations of this interface.
 *
 * Returned collections should be immutable snapshots to ensure thread safety.
 */
@SPI
public interface PatternRegistry {

    /**
     * Registers a pattern. If a pattern with the same identifier already
     * exists, the implementation may replace it or reject the registration.
     *
     * @param pattern the pattern instance to register
     */
    void register(Pattern pattern);

    /**
     * Unregisters a pattern by identifier. If no matching pattern exists,
     * the call has no effect.
     *
     * @param id unique pattern identifier
     */
    void unregister(String id);

    /**
     * Retrieves a pattern by its identifier.
     *
     * @param id the pattern id
     * @return an Optional containing the pattern if found, otherwise empty
     */
    Optional<Pattern> get(String id);

    /**
     * Returns an immutable snapshot of all registered patterns.
     *
     * @return collection of all registered patterns
     */
    Collection<Pattern> getAll();
}