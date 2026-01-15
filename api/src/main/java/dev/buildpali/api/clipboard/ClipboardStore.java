package dev.buildpali.api.clipboard;

import dev.buildpali.api.annotations.SPI;

/**
 * Service for storing and retrieving clipboards.
 */
@SPI
public interface ClipboardStore {
    /**
     * Save a clipboard with a name.
     */
    void save(String name, ClipboardData data);

    /**
     * Load a clipboard by name.
     */
    ClipboardData load(String name);

    /**
     * Check if a clipboard exists.
     */
    boolean exists(String name);

    /**
     * Delete a clipboard.
     */
    void delete(String name);
}

