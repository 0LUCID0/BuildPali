package dev.buildpali.io.logic.schematic;
import dev.buildpali.api.clipboard.ClipboardBlockEntry;
import dev.buildpali.api.clipboard.ClipboardBounds;
import dev.buildpali.api.clipboard.impl.SimpleClipboard;
import dev.buildpali.api.clipboard.impl.SimpleClipboardBounds;
import dev.buildpali.api.world.Block;
import dev.buildpali.api.world.BlockPos3i;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.stream.Stream;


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
                    @Override public void setOrigin(BlockPos3i origin) { apiMutable.setOrigin(origin); }
                    @Override public void set(BlockPos3i pos, Block block) { apiMutable.set(pos, block); }
                    @Override public BlockPos3i getOrigin() { return apiMutable.getOrigin(); }
                    @Override public ClipboardBounds getBounds() { return apiMutable.getBounds(); }
                    @Override public Clipboard withOrigin(BlockPos3i newOrigin) { return apiMutable.withOrigin(newOrigin); }
                    @Override public int getBlockCount() { return apiMutable.getBlockCount(); }
                    @Override public Stream<ClipboardBlockEntry> streamBlocks() { return apiMutable.streamBlocks(); }
                    @Override public ClipboardMetadata getMetadata() { return apiMutable.getMetadata(); }
                };
            }
            // Otherwise return a minimal mutable clipboard expected by 3dio.
            return new SchematicFormat.MutableClipboard() {
                @Override public void setOrigin(BlockPos3i origin) { }
                @Override public void set(BlockPos3i pos, Block block) { }
                @Override public BlockPos3i getOrigin() { return BlockPos3i.ZERO; }
                @Override public ClipboardBounds getBounds() { return SimpleClipboardBounds.fromPositions(Collections.emptySet()); }
                @Override public Clipboard withOrigin(BlockPos3i newOrigin) { return SimpleClipboard.fromBlockIds(new LinkedHashMap<>(), newOrigin); }
                @Override public int getBlockCount() { return 0; }
                @Override public Stream<ClipboardBlockEntry> streamBlocks() { return Stream.empty(); }
                @Override public ClipboardMetadata getMetadata() { return metadata; }
            };
        };

        return SchematicFormat.load(file, bf, cf);
    }
}
