package dev.buildpali.api.clipboard;

import java.time.Instant;
import java.util.Map;

/**
 * Metadata for a clipboard.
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

