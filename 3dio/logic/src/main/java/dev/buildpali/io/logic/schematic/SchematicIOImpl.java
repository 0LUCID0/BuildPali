package dev.buildpali.io.logic.schematic;

import dev.buildpali.api.clipboard.Clipboard;
import dev.buildpali.api.clipboard.ClipboardMetadata;
import dev.buildpali.api.clipboard.MutableClipboard;
import dev.buildpali.api.schematic.SchematicIO;

import java.io.IOException;
import java.nio.file.Path;

/**
 * Adapter implementing the SchematicIO SPI by delegating to the 3dio SchematicFormat implementation.
 */
public class SchematicIOImpl implements SchematicIO {

    @Override
    public void save(Clipboard clipboard, Path file) throws IOException {
        SchematicFormat.save(clipboard, file);
    }

    @Override
    public Clipboard load(Path file, BlockFactory blockFactory, ClipboardFactory clipboardFactory) throws IOException {
        // Convert SPI factories to 3dio's expected functional interfaces
        SchematicFormat.BlockFactory bf = id -> blockFactory == null ? null : blockFactory.createBlock(id);
        SchematicFormat.ClipboardFactory cf = metadata -> {
            // If caller provided a clipboardFactory, use it to create an API MutableClipboard and adapt it
            if (clipboardFactory != null) {
                MutableClipboard apiMutable = clipboardFactory.create(metadata);
                // Wrap API MutableClipboard into 3dio MutableClipboard
                return new SchematicFormat.MutableClipboard() {
                    @Override public void setOrigin(dev.buildpali.api.world.BlockPos3i origin) { apiMutable.setOrigin(origin); }
                    @Override public void set(dev.buildpali.api.world.BlockPos3i pos, dev.buildpali.api.world.Block block) { apiMutable.set(pos, block); }
                    @Override public dev.buildpali.api.world.BlockPos3i getOrigin() { return apiMutable.getOrigin(); }
                    @Override public dev.buildpali.api.clipboard.ClipboardBounds getBounds() { return apiMutable.getBounds(); }
                    @Override public dev.buildpali.api.clipboard.Clipboard withOrigin(dev.buildpali.api.world.BlockPos3i newOrigin) { return apiMutable.withOrigin(newOrigin); }
                    @Override public int getBlockCount() { return apiMutable.getBlockCount(); }
                    @Override public java.util.stream.Stream<dev.buildpali.api.clipboard.ClipboardBlockEntry> streamBlocks() { return apiMutable.streamBlocks(); }
                    @Override public ClipboardMetadata getMetadata() { return apiMutable.getMetadata(); }
                };
            }
            // Otherwise return a minimal mutable clipboard expected by 3dio.
            return new SchematicFormat.MutableClipboard() {
                @Override public void setOrigin(dev.buildpali.api.world.BlockPos3i origin) { }
                @Override public void set(dev.buildpali.api.world.BlockPos3i pos, dev.buildpali.api.world.Block block) { }
                @Override public dev.buildpali.api.world.BlockPos3i getOrigin() { return dev.buildpali.api.world.BlockPos3i.ZERO; }
                @Override public dev.buildpali.api.clipboard.ClipboardBounds getBounds() { return dev.buildpali.api.clipboard.impl.SimpleClipboardBounds.fromPositions(java.util.Collections.emptySet()); }
                @Override public dev.buildpali.api.clipboard.Clipboard withOrigin(dev.buildpali.api.world.BlockPos3i newOrigin) { return dev.buildpali.api.clipboard.impl.SimpleClipboard.fromBlockIds(new java.util.LinkedHashMap<>(), newOrigin); }
                @Override public int getBlockCount() { return 0; }
                @Override public java.util.stream.Stream<dev.buildpali.api.clipboard.ClipboardBlockEntry> streamBlocks() { return java.util.stream.Stream.empty(); }
                @Override public ClipboardMetadata getMetadata() { return metadata; }
            };
        };

        return SchematicFormat.load(file, bf, cf);
    }
}
