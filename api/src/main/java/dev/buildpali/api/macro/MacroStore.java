// dev/buildpali/api/macro/MacroStore.java
package dev.buildpali.api.macro;

import dev.buildpali.api.annotations.SPI;

import java.util.Map;

/**
 * Storage SPI for user-defined macros.
 *
 * Implementations may store macros in JSON, YAML, database, or
 * platform-specific profile storage.
 */
@SPI
public interface MacroStore {

    /**
     * Loads all macros belonging to a specific owner.
     *
     * @param ownerId player UUID or profile identifier
     * @return immutable map: macroId -> MacroDefinition
     */
    Map<String, MacroDefinition> loadMacros(String ownerId);

    /**
     * Saves all macros belonging to a specific owner.
     *
     * @param ownerId player UUID or profile identifier
     * @param macros  map of macroId -> MacroDefinition
     */
    void saveMacros(String ownerId, Map<String, MacroDefinition> macros);
}