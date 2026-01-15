package dev.buildpali.api.edit.brush;

import java.util.Collection;
import java.util.Optional;

import dev.buildpali.api.annotations.SPI;

/**
 * Registry for managing all Brush implementations available to the system.
 * 
 * This interface is part of the API Service Provider Interfaces (SPI)
 * and must be implemented by the Core module. Platform modules should not
 * implement this; instead, they should query the registry provided by Core.
 *
 * The registry is responsible for registering, unregistering, and exposing
 * brush implementations by their unique identifiers.
 */
@SPI
public interface BrushRegistry {

    /**
     * Registers a brush implementation.
     * If another brush with the same id already exists, it should be replaced
     * or rejected depending on the implementation policy.
     *
     * @param brush the brush instance to register
     */
    void register(Brush brush);

    /**
     * Unregisters a brush by its identifier.
     * If no such brush exists, the call has no effect.
     *
     * @param id the unique brush identifier
     */
    void unregister(String id);

    /**
     * Retrieves a registered brush by identifier.
     *
     * @param id the brush id
     * @return an Optional containing the brush if found, otherwise empty
     */
    Optional<Brush> get(String id);

    /**
     * Returns a collection of all registered brushes.
     * The returned collection should be an immutable snapshot.
     *
     * @return all brushes currently registered
     */
    Collection<Brush> getAll();
}