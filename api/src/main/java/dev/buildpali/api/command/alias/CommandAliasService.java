package dev.buildpali.api.command.alias;

import java.util.Map;

/**
 * Service responsible for:
 *   - Expanding user-defined aliases in a raw command line.
 *   - Per-player or global alias resolution.
 *   - Hot-reload of alias definitions from stores.
 */
public interface CommandAliasService {

    /**
     * Expand a raw command line using alias definitions.
     *
     * Example:
     *   rawLine: "rtw area1"
     *   alias: "rtw" -> "retexture red:wool white:concrete -seed random"
     *
     * @param rawLine  original user input
     * @param playerId nullable, may be null for console/global
     * @return expanded command line (never null)
     */
    String expand(String rawLine, String playerId);

    /**
     * Reload alias definitions from all backing stores.
     */
    void reload();

    /**
     * Get the alias map visible to a player.
     *
     * @param playerId maybe null for global context
     * @return map(aliasName → CommandAliasDefinition)
     */
    Map<String, CommandAliasDefinition> getAliases(String playerId);
}