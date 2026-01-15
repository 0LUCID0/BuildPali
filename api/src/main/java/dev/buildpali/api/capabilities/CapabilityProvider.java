package dev.buildpali.api.capabilities;

import dev.buildpali.api.annotations.SPI;
import dev.buildpali.api.world.WorldView;

/**
 * SPI interface for querying editing capabilities of a given world.
 */
@SPI
public interface CapabilityProvider {

    /**
     * Returns supported editing capabilities for the given world.
     *
     * @param world target world view
     * @return EditCapabilities (immutable)
     */
    EditCapabilities getCapabilities(WorldView world);
}