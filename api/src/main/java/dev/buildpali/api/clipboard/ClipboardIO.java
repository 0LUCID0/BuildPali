package dev.buildpali.api.clipboard;

import dev.buildpali.api.annotations.SPI;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;

/**
 * Service for reading and writing clipboard data.
 */
@SPI
public interface ClipboardIO {
    /**
     * Get the format ID (e.g., "schematic", "buildpali").
     */
    String getFormatId();

    /**
     * Get the file extension (e.g., "schem", "bp").
     */
    String getFileExtension();

    /**
     * Write clipboard data to an output stream.
     */
    void write(ClipboardData data, OutputStream output) throws IOException;

    /**
     * Read clipboard data from an input stream.
     */
    ClipboardData read(InputStream input) throws IOException;

    /** Whether {@link #write} is offered: a format kept only to open older or foreign files says no. */
    default boolean canWrite() {
        return true;
    }
}

