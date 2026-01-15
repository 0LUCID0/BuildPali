package dev.buildpali.api.command.alias;

import java.util.Map;

/**
 * SPI for loading/saving alias definitions.
 * 
 * A platform/core implementation will provide:
 *   - JSON-based alias storage
 *   - optional per-player or per-world profiles
 */
public interface CommandAliasStore {

    /**
     * Load alias definitions for a given profile.
     *
     * @param profileId profile name (e.g. "global", "player:<uuid>")
     * @return map(aliasName → CommandAliasDefinition)
     */
    Map<String, CommandAliasDefinition> loadAliases(String profileId);

    /**
     * Save alias definitions for a given profile.
     *
     * @param profileId profile name
     * @param aliases   full alias map to persist
     */
    void saveAliases(String profileId, Map<String, CommandAliasDefinition> aliases);
}