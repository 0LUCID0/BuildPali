package dev.buildpali.api.materials;

import dev.buildpali.api.annotations.SPI;

import java.io.IOException;
import java.util.Map;

/**
 * SPI for loading legacy id:meta -> canonical mappings.
 */
@SPI
public interface LegacyMappingStore {
    /**
     * Load mapping table (legacyKey -> canonicalId). Never returns null; return empty map when none.
     */
    Map<String, String> loadLegacyMappings() throws IOException;
}

