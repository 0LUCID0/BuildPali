package dev.buildpali.core.logic.clipboard;

import dev.buildpali.api.clipboard.ClipboardIO;
import dev.buildpali.api.annotations.SPI;
import java.util.Collection;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;

/**
 * SPI implementation for ClipboardIO registry/factory.
 * Manages multiple file format handlers (Schematic, NBT, etc.).
 */
@SPI
public class ClipboardIORegistryImpl {

    private final Map<String, ClipboardIO> iosByFormatId = new HashMap<>();

    /**
     * Register a clipboard I/O handler for a specific format.
     */
    public void register(String formatId, ClipboardIO io) {
        Objects.requireNonNull(formatId, "formatId cannot be null");
        Objects.requireNonNull(io, "io cannot be null");
        iosByFormatId.put(formatId, io);
    }

    /**
     * Get a clipboard I/O handler by format ID.
     */
    public ClipboardIO get(String formatId) {
        return iosByFormatId.get(formatId);
    }

    /**
     * Get all registered format IDs.
     */
    public Collection<String> getAvailableFormats() {
        return iosByFormatId.keySet();
    }

    /**
     * Find the best handler for a given file extension.
     */
    public ClipboardIO findByExtension(String fileExtension) {
        Objects.requireNonNull(fileExtension, "fileExtension cannot be null");

        // Remove leading dot if present
        String ext = fileExtension.startsWith(".") ? fileExtension.substring(1) : fileExtension;

        for (ClipboardIO io : iosByFormatId.values()) {
            if (io.getFileExtension().equalsIgnoreCase(ext)) {
                return io;
            }
        }
        return null;
    }
}

