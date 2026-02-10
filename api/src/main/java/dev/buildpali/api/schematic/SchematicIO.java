package dev.buildpali.api.schematic;

import dev.buildpali.api.clipboard.Clipboard;
import dev.buildpali.api.clipboard.ClipboardMetadata;
import dev.buildpali.api.world.Block;
import dev.buildpali.api.clipboard.MutableClipboard;

import java.io.IOException;
import java.nio.file.Path;

/**
 * SPI for schematic I/O implementations.
 *
 * Implementations (e.g. the optional 3dio module) should provide a service
 * provider entry so core/platform modules can locate them via ServiceLoader.
 */
public interface SchematicIO {
    /**
     * Save a Clipboard to a schematic file (GZIP .schem or similar).
     */
    void save(Clipboard clipboard, Path file) throws IOException;

    /**
     * Load a Clipboard from a schematic file using the provided factories.
     */
    Clipboard load(Path file, BlockFactory blockFactory, ClipboardFactory clipboardFactory) throws IOException;

    @FunctionalInterface
    interface BlockFactory {
        Block createBlock(String blockId);
    }

    @FunctionalInterface
    interface ClipboardFactory {
        MutableClipboard create(ClipboardMetadata metadata);
    }
}
