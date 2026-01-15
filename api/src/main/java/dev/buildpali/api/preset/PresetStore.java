// dev/buildpali/api/presets/PresetStore.java
package dev.buildpali.api.preset;

import dev.buildpali.api.annotations.SPI;

import java.util.Map;

/**
 * SPI for loading and saving presets (brush presets and command presets).
 *
 * Implementations may store presets in:
 *  - JSON files
 *  - database
 *  - platform-specific user storage
 *
 * The API is purposefully minimal and synchronous — callers will wrap this with async schedulers.
 */
@SPI
public interface PresetStore {

    /**
     * Load all brush presets for a specific owner.
     *
     * @param ownerId Player ID or null for global presets.
     * @return Map keyed by preset ID.
     */
    Map<String, BrushPreset> loadBrushPresets(String ownerId);

    /**
     * Persist brush presets for a specific owner.
     *
     * @param ownerId Player ID or null for global presets.
     * @param presets Map of presets to save.
     */
    void saveBrushPresets(String ownerId, Map<String, BrushPreset> presets);

    /**
     * Load all command presets for a specific owner.
     *
     * @param ownerId Player ID or null for global presets.
     * @return Map keyed by preset ID.
     */
    Map<String, CommandPreset> loadCommandPresets(String ownerId);

    /**
     * Persist command presets for a specific owner.
     *
     * @param ownerId Player ID or null for global presets.
     * @param presets Map of presets to save.
     */
    void saveCommandPresets(String ownerId, Map<String, CommandPreset> presets);
}