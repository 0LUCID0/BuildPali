// dev/buildpali/api/materials/MaterialMappingStore.java
package dev.buildpali.api.materials;

import dev.buildpali.api.annotations.SPI;

import java.io.IOException;
import java.util.Collection;

/**
 * Service provider interface for loading and optionally persisting
 * {@link MaterialMapping}s.
 *
 * Typical implementations:
 *  • JSON file in the config directory
 *  • Built-in defaults + user overrides
 *  • Remote/source-controlled mapping repository
 */
@SPI
public interface MaterialMappingStore {

    /**
     * Load all available material mappings.
     *
     * Implementations should:
     *  • Never return {@code null}
     *  • Return an empty collection if no mappings are configured
     *  • Merge built-in defaults and user-defined mappings as appropriate
     *
     * @return collection of {@link MaterialMapping} instances
     * @throws IOException if loading fails due to I/O or parse errors
     */
    Collection<MaterialMapping> loadMappings() throws IOException;

    /**
     * Persist the given set of mappings, if supported.
     *
     * Implementations that do not support persistence may:
     *  • throw {@link UnsupportedOperationException}, or
     *  • be documented to be write-only no-op and simply return.
     *
     * @param mappings mappings to save; never {@code null}
     * @throws IOException if saving fails due to I/O or serialization errors
     */
    default void saveMappings(Collection<MaterialMapping> mappings) throws IOException {
        throw new UnsupportedOperationException("Saving material mappings is not supported by this implementation");
    }
}