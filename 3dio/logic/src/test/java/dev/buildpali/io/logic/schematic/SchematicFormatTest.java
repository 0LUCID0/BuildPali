package dev.buildpali.io.logic.schematic;

import dev.buildpali.api.clipboard.Clipboard;
import dev.buildpali.api.clipboard.ClipboardBlockEntry;
import dev.buildpali.api.clipboard.ClipboardBounds;
import dev.buildpali.api.clipboard.ClipboardMetadata;
import dev.buildpali.api.clipboard.impl.SimpleClipboard;
import dev.buildpali.api.nbt.NbtCompat;
import dev.buildpali.api.world.Block;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.api.world.impl.SimpleBlock;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.DataOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.stream.Stream;
import java.util.zip.GZIPOutputStream;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Save/load round trips plus files laid out the way WorldEdit writes them. The previous
 * reader could not read <em>any</em> file — including its own writer's output — and
 * nothing tested a round trip, so that went unnoticed.
 */
class SchematicFormatTest {

    @TempDir
    Path dir;

    @Test
    void roundTripKeepsBlocksStatesAndGaps() throws IOException {
        Map<BlockPos3i, Block> blocks = new LinkedHashMap<>();
        Map<String, String> stairProps = new HashMap<>();
        stairProps.put("facing", "east");
        stairProps.put("half", "top");
        blocks.put(new BlockPos3i(10, 64, 20), SimpleBlock.of("minecraft:oak_stairs", stairProps));
        blocks.put(new BlockPos3i(12, 65, 23), SimpleBlock.of("minecraft:stone"));
        // everything else in the 3x2x4 box is a gap and must stay one
        BlockPos3i origin = new BlockPos3i(11, 64, 21);

        Path file = dir.resolve("rt.schem");
        SchematicFormat.save(new SimpleClipboard(blocks, origin), file);
        Clipboard loaded = load(file);

        assertEquals(2, loaded.getBlockCount(), "gaps must not be filled with a palette entry");
        Map<BlockPos3i, Block> byRelPos = relativeToOrigin(loaded);
        for (Map.Entry<BlockPos3i, Block> e : blocks.entrySet()) {
            BlockPos3i rel = sub(e.getKey(), origin);
            Block got = byRelPos.get(rel);
            assertNotNull(got, "missing block at " + rel);
            assertEquals(e.getValue().getId(), got.getId());
            assertEquals(e.getValue().getProperties(), got.getProperties(), "state lost at " + rel);
        }
    }

    @Test
    void paletteBeyond255EntriesSurvives() throws IOException {
        Map<BlockPos3i, Block> blocks = new LinkedHashMap<>();
        for (int x = 0; x < 300; x++) {
            blocks.put(new BlockPos3i(x, 0, 0), SimpleBlock.of("test:block_" + x));
        }
        Path file = dir.resolve("wide.schem");
        SchematicFormat.save(new SimpleClipboard(blocks, BlockPos3i.ZERO), file);
        Map<BlockPos3i, Block> got = relativeToOrigin(load(file));

        assertEquals(300, got.size());
        for (int x = 0; x < 300; x++) {
            // a byte-wide index wrapped block_255 -> air and block_256 -> block_0
            assertEquals("test:block_" + x, got.get(new BlockPos3i(x, 0, 0)).getId(), "cell " + x);
        }
    }

    @Test
    void readsWorldEditV3Layout() throws IOException {
        // root "" -> Schematic{Blocks{Palette, Data}}, Offset = min - origin (relative in v3)
        Path file = dir.resolve("we3.schem");
        try (DataOutputStream dos = gzip(file)) {
            NbtCompat.writeCompoundStart(dos, "");
            NbtCompat.writeCompoundStart(dos, "Schematic");
            NbtCompat.writeInt(dos, "Version", 3);
            NbtCompat.writeInt(dos, "DataVersion", 3955);
            NbtCompat.writeShort(dos, "Width", (short) 2);
            NbtCompat.writeShort(dos, "Height", (short) 1);
            NbtCompat.writeShort(dos, "Length", (short) 1);
            NbtCompat.writeIntArray(dos, "Offset", new int[]{-3, 0, 5});
            NbtCompat.writeCompoundStart(dos, "Blocks");
            NbtCompat.writeCompoundStart(dos, "Palette");
            NbtCompat.writeInt(dos, "minecraft:oak_stairs[facing=east,half=bottom]", 0);
            NbtCompat.writeInt(dos, "minecraft:air", 1);
            NbtCompat.writeCompoundEnd(dos);
            NbtCompat.writeByteArray(dos, "Data", new byte[]{0, 1});
            NbtCompat.writeCompoundEnd(dos); // Blocks
            NbtCompat.writeCompoundEnd(dos); // Schematic
            NbtCompat.writeCompoundEnd(dos); // root
        }
        Map<BlockPos3i, Block> got = relativeToOrigin(load(file));

        assertEquals(1, got.size());
        Block stair = got.get(new BlockPos3i(-3, 0, 5));
        assertNotNull(stair, "v3 Offset is the paste offset: " + got.keySet());
        assertEquals("minecraft:oak_stairs", stair.getId());
        assertEquals("east", stair.getProperties().get("facing"));
    }

    @Test
    void readsWorldEditV2OffsetsFromMetadata() throws IOException {
        // WorldEdit v2: top-level Offset is the ABSOLUTE minimum; the paste offset is WEOffset*.
        Path file = dir.resolve("we2.schem");
        try (DataOutputStream dos = gzip(file)) {
            NbtCompat.writeCompoundStart(dos, "Schematic");
            NbtCompat.writeInt(dos, "Version", 2);
            NbtCompat.writeInt(dos, "DataVersion", 3955);
            NbtCompat.writeShort(dos, "Width", (short) 1);
            NbtCompat.writeShort(dos, "Height", (short) 1);
            NbtCompat.writeShort(dos, "Length", (short) 1);
            NbtCompat.writeIntArray(dos, "Offset", new int[]{100, 64, 200});
            NbtCompat.writeInt(dos, "PaletteMax", 1);
            NbtCompat.writeCompoundStart(dos, "Palette");
            NbtCompat.writeInt(dos, "minecraft:gold_block", 0);
            NbtCompat.writeCompoundEnd(dos);
            NbtCompat.writeByteArray(dos, "BlockData", new byte[]{0});
            NbtCompat.writeCompoundStart(dos, "Metadata");
            NbtCompat.writeInt(dos, "WEOffsetX", -2);
            NbtCompat.writeInt(dos, "WEOffsetY", 0);
            NbtCompat.writeInt(dos, "WEOffsetZ", -1);
            NbtCompat.writeCompoundEnd(dos);
            NbtCompat.writeCompoundEnd(dos);
        }
        Map<BlockPos3i, Block> got = relativeToOrigin(load(file));

        assertEquals("minecraft:gold_block", got.get(new BlockPos3i(-2, 0, -1)).getId(),
                "must paste at WEOffset, not at the absolute coordinates: " + got.keySet());
    }

    @Test
    void truncatedBlockDataIsAnError() throws IOException {
        Path file = dir.resolve("short.schem");
        try (DataOutputStream dos = gzip(file)) {
            NbtCompat.writeCompoundStart(dos, "Schematic");
            NbtCompat.writeInt(dos, "Version", 2);
            NbtCompat.writeShort(dos, "Width", (short) 4);
            NbtCompat.writeShort(dos, "Height", (short) 1);
            NbtCompat.writeShort(dos, "Length", (short) 1);
            NbtCompat.writeCompoundStart(dos, "Palette");
            NbtCompat.writeInt(dos, "minecraft:stone", 0);
            NbtCompat.writeCompoundEnd(dos);
            NbtCompat.writeByteArray(dos, "BlockData", new byte[]{0, 0}); // 2 of 4 cells
            NbtCompat.writeCompoundEnd(dos);
        }
        IOException e = assertThrows(IOException.class, () -> load(file));
        assertTrue(e.getMessage().contains("Truncated"), e.getMessage());
    }

    // ------------------------------------------------------------------ helpers

    private static Clipboard load(Path file) throws IOException {
        return SchematicFormat.load(file, SimpleBlock::of, TestClipboard::new);
    }

    private static DataOutputStream gzip(Path file) throws IOException {
        OutputStream out = Files.newOutputStream(file);
        return new DataOutputStream(new GZIPOutputStream(out));
    }

    private static Map<BlockPos3i, Block> relativeToOrigin(Clipboard cb) {
        Map<BlockPos3i, Block> out = new HashMap<>();
        BlockPos3i o = cb.getOrigin();
        cb.streamBlocks().forEach(e -> out.put(sub(e.position(), o), e.block()));
        return out;
    }

    private static BlockPos3i sub(BlockPos3i a, BlockPos3i b) {
        return new BlockPos3i(a.getX() - b.getX(), a.getY() - b.getY(), a.getZ() - b.getZ());
    }

    /** Minimal mutable clipboard for the loader's factory. */
    private static final class TestClipboard implements SchematicFormat.MutableClipboard {
        private final Map<BlockPos3i, Block> blocks = new LinkedHashMap<>();
        private final ClipboardMetadata metadata;
        private BlockPos3i origin = BlockPos3i.ZERO;

        TestClipboard(ClipboardMetadata metadata) {
            this.metadata = metadata;
        }

        @Override public void setOrigin(BlockPos3i origin) { this.origin = origin; }
        @Override public void set(BlockPos3i pos, Block block) { blocks.put(pos, block); }
        @Override public BlockPos3i getOrigin() { return origin; }
        @Override public Clipboard withOrigin(BlockPos3i newOrigin) { throw new UnsupportedOperationException(); }
        @Override public ClipboardMetadata getMetadata() { return metadata; }
        @Override public int getBlockCount() { return blocks.size(); }

        @Override
        public Stream<ClipboardBlockEntry> streamBlocks() {
            return blocks.entrySet().stream().map(e -> new ClipboardBlockEntry(e.getKey(), e.getValue()));
        }

        @Override
        public ClipboardBounds getBounds() {
            int[] lo = {Integer.MAX_VALUE, Integer.MAX_VALUE, Integer.MAX_VALUE};
            int[] hi = {Integer.MIN_VALUE, Integer.MIN_VALUE, Integer.MIN_VALUE};
            for (BlockPos3i p : blocks.keySet()) {
                lo[0] = Math.min(lo[0], p.getX()); hi[0] = Math.max(hi[0], p.getX());
                lo[1] = Math.min(lo[1], p.getY()); hi[1] = Math.max(hi[1], p.getY());
                lo[2] = Math.min(lo[2], p.getZ()); hi[2] = Math.max(hi[2], p.getZ());
            }
            final BlockPos3i min = new BlockPos3i(lo[0], lo[1], lo[2]);
            final BlockPos3i max = new BlockPos3i(hi[0], hi[1], hi[2]);
            return new ClipboardBounds() {
                @Override public BlockPos3i getMin() { return min; }
                @Override public BlockPos3i getMax() { return max; }
            };
        }
    }
}
