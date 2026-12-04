package dev.buildpali.api.clipboard;

import java.time.Instant;
import java.util.Map;

/**
 * Who made a clipboard, when, its block count and free-form properties, kept with the blocks when saved or shared.
 */
public interface ClipboardMetadata {
    /**
     * Get the clipboard's name.
     */
    String getName();

    /**
     * Get the creator's name.
     */
    String getCreator();

    /**
     * Get the creation timestamp.
     */
    Instant getCreatedAt();

    /**
     * Get the number of blocks.
     */
    int getBlockCount();

    /**
     * Get custom properties.
     */
    Map<String, String> getProperties();
}

