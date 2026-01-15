package dev.buildpali.api.edit.mask;

import java.util.Collection;
import java.util.Optional;

import dev.buildpali.api.annotations.SPI;

/**
 * Registry for managing all Mask implementations.
 *
 * This interface is part of the public SPI and must be implemented by
 * the Core module. It allows registering, unregistering, and retrieving
 * mask implementations by their unique identifiers.
 *
 * All returned collections should be immutable snapshots to guarantee
 * thread-safety and predictable behavior.
 */
@SPI
public interface MaskRegistry {

    /**
     * Registers a mask implementation.
     * If a mask with the same id already exists, the implementation may
     * choose to overwrite it or reject the registration.
     *
     * @param mask the mask instance to register
     */
    void register(Mask mask);

    /**
     * Unregisters a mask by its identifier.
     * If no matching mask exists, this operation has no effect.
     *
     * @param id unique mask identifier
     */
    void unregister(String id);

    /**
     * Retrieves a registered mask by id.
     *
     * @param id the unique identifier of the mask
     * @return an Optional containing the mask if found, otherwise empty
     */
    Optional<Mask> get(String id);

    /**
     * Returns an immutable snapshot of all registered masks.
     *
     * @return collection of all registered mask instances
     */
    Collection<Mask> getAll();
}