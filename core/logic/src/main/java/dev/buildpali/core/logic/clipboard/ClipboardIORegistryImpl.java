package dev.buildpali.core.logic.clipboard;

import dev.buildpali.api.clipboard.ClipboardIO;
import dev.buildpali.api.annotations.SPI;
import dev.buildpali.core.logic.registry.SimpleStringRegistry;
import java.util.Collection;
import java.util.Objects;

/**
 * SPI implementation for ClipboardIO registry/factory.
 * Manages multiple file format handlers (Schematic, NBT, etc.).
 */
@SPI
public class ClipboardIORegistryImpl {

    private final SimpleStringRegistry<ClipboardIO> iosByFormatId = new SimpleStringRegistry<>();

    /**
     * Register a clipboard I/O handler for a specific format.
     */
    public void register(String formatId, ClipboardIO io) {
        iosByFormatId.register(requireFormatId(formatId), Objects.requireNonNull(io, "io cannot be null"));
    }

    /**
     * Get a clipboard I/O handler by format ID.
     */
    public ClipboardIO get(String formatId) {
        return iosByFormatId.get(requireFormatId(formatId));
    }

    /**
     * Get all registered format IDs.
     */
    public Collection<String> getAvailableFormats() {
        return iosByFormatId.keys();
    }

    /**
     * Find the best handler for a given file extension.
     */
    public ClipboardIO findByExtension(String fileExtension) {
        String ext = normalizeExtension(fileExtension);
        for (ClipboardIO io : iosByFormatId.values()) {
            if (io.getFileExtension().equalsIgnoreCase(ext)) {
                return io;
            }
        }
        return null;
    }

    private String requireFormatId(String formatId) {
        return Objects.requireNonNull(formatId, "formatId cannot be null");
    }

    private String normalizeExtension(String fileExtension) {
        Objects.requireNonNull(fileExtension, "fileExtension cannot be null");
        return fileExtension.startsWith(".") ? fileExtension.substring(1) : fileExtension;
    }
}



