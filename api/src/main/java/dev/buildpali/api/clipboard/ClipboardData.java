package dev.buildpali.api.clipboard;

/**
 * Represents clipboard data with metadata and the clipboard itself.
 */
public interface ClipboardData {
    /**
     * Get the data identifier.
     */
    String getId();

    /**
     * Get the clipboard.
     */
    Clipboard getClipboard();

    /**
     * Get the metadata.
     */
    ClipboardMetadata getMetadata();
}

