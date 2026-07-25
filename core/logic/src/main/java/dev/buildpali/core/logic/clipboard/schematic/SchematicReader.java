package dev.buildpali.core.logic.clipboard.schematic;

import dev.buildpali.api.world.Block;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.api.world.impl.SimpleBlock;

import java.io.File;
import java.io.IOException;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Reads Sponge Schematic format (.schem) files into clipboard data.
 *
 * <p>Supports Sponge Schematic Specification v1, v2, and v3.</p>
 *
 * @deprecated 이 클래스는 3dio 모듈로 이동되었습니다.
 *             를 사용하세요.
 * @author BuildPali
 */
public class SchematicReader {

    /**
     * Result of reading a schematic file.
     */
    public static final class SchematicData implements SchematicWriter.ClipboardData {
        private final int version;
        private final int dataVersion;
        private final int width;
        private final int height;
        private final int length;
        private final int[] offset;
        private final Map<Integer, String> palette;
        private final int[] blockData;
        private final Map<String, String> metadata;
        private final Object blockEntities;

        SchematicData(int version, int dataVersion, int width, int height, int length,
                      int[] offset, Map<Integer, String> palette, int[] blockData,
                      Map<String, String> metadata, Object blockEntities) {
            this.version = version;
            this.dataVersion = dataVersion;
            this.width = width;
            this.height = height;
            this.length = length;
            this.offset = offset != null ? offset : new int[3];
            this.palette = palette;
            this.blockData = blockData;
            this.metadata = metadata != null ? metadata : new HashMap<>();
            this.blockEntities = blockEntities;
        }

        public int getVersion() { return version; }
        public int getDataVersion() { return dataVersion; }

        @Override
        public int getWidth() { return width; }

        @Override
        public int getHeight() { return height; }

        @Override
        public int getLength() { return length; }

        @Override
        public int[] getOffset() { return offset.clone(); }

        @Override
        public String getBlock(int x, int y, int z) {
            int index = SchematicFormat.getBlockIndex(x, y, z, width, length);
            if (index < 0 || index >= blockData.length) {
                return "minecraft:air";
            }
            int paletteId = blockData[index];
            return palette.getOrDefault(paletteId, "minecraft:air");
        }

        /**
         * Gets the palette ID at a position (for advanced use).
         */
        public int getPaletteId(int x, int y, int z) {
            int index = SchematicFormat.getBlockIndex(x, y, z, width, length);
            if (index < 0 || index >= blockData.length) {
                return 0;
            }
            return blockData[index];
        }

        public Map<Integer, String> getPalette() {
            return new HashMap<>(palette);
        }

        public int getPaletteSize() {
            return palette.size();
        }

        public String getMetadata(String key) {
            return metadata.get(key);
        }

        public String getAuthor() {
            return metadata.get("author");
        }

        public String getName() {
            return metadata.get("name");
        }

        public long getTotalBlocks() {
            return (long) width * height * length;
        }

        /** Returns parsed BlockEntities structure (List of compound maps) or null. */
        public Object getBlockEntities() { return blockEntities; }

        @Override
        public String toString() {
            return String.format("SchematicData[v%d, %dx%dx%d, palette=%d, blocks=%d]",
                version, width, height, length, palette.size(), blockData.length);
        }
    }

    // ========================================================================
    // Reading Methods
    // ========================================================================

    public SchematicData load(File file) throws IOException {
        java.util.ServiceLoader<dev.buildpali.api.schematic.SchematicIO> loader =
                java.util.ServiceLoader.load(dev.buildpali.api.schematic.SchematicIO.class);

        dev.buildpali.api.schematic.SchematicIO impl = null;
        for (dev.buildpali.api.schematic.SchematicIO spi : loader) {
            impl = spi;
            break;
        }

        if (impl == null) {
            throw new IOException("No SchematicIO service provider found in classpath");
        }

        final Map<Integer, String> palette = new HashMap<>();
        final Map<String, Integer> reversePalette = new HashMap<>();
        palette.put(0, "minecraft:air");
        reversePalette.put("minecraft:air", 0);

        final int[] paletteCounter = new int[]{1};

        dev.buildpali.api.clipboard.Clipboard apiClipboard = impl.load(
                file.toPath(),
                id -> new SimpleBlock(id),
                metadata -> new dev.buildpali.api.clipboard.MutableClipboard() {
                    private final java.util.Map<BlockPos3i, dev.buildpali.api.world.Block> blocks = new java.util.LinkedHashMap<>();
                    private BlockPos3i origin = BlockPos3i.ZERO;
                    private final dev.buildpali.api.clipboard.ClipboardMetadata md = metadata;

                    @Override public void setOrigin(BlockPos3i o) { this.origin = o; }
                    @Override public void set(BlockPos3i pos, dev.buildpali.api.world.Block block) { this.blocks.put(pos, block); }

                    @Override public BlockPos3i getOrigin() { return origin; }
                    @Override public dev.buildpali.api.clipboard.ClipboardBounds getBounds() { return dev.buildpali.api.clipboard.impl.SimpleClipboardBounds.fromPositions(blocks.keySet()); }
                    @Override public dev.buildpali.api.clipboard.Clipboard withOrigin(BlockPos3i newOrigin) {
                        java.util.Map<BlockPos3i, String> idMap = new java.util.LinkedHashMap<>();
                        for (java.util.Map.Entry<BlockPos3i, dev.buildpali.api.world.Block> e : blocks.entrySet()) {
                            idMap.put(e.getKey(), e.getValue() == null ? "minecraft:air" : e.getValue().getId());
                        }
                        return dev.buildpali.api.clipboard.impl.SimpleClipboard.fromBlockIds(idMap, newOrigin);
                    }

                    @Override public int getBlockCount() { return blocks.size(); }
                    @Override public java.util.stream.Stream<dev.buildpali.api.clipboard.ClipboardBlockEntry> streamBlocks() {
                        return blocks.entrySet().stream().map(e -> new dev.buildpali.api.clipboard.ClipboardBlockEntry(e.getKey(), e.getValue()));
                    }
                    @Override public dev.buildpali.api.clipboard.ClipboardMetadata getMetadata() { return md; }
                }
        );

        dev.buildpali.api.clipboard.ClipboardBounds bounds = apiClipboard.getBounds();
        BlockPos3i min = bounds.getMin();
        BlockPos3i max = bounds.getMax();

        int width = max.getX() - min.getX() + 1;
        int height = max.getY() - min.getY() + 1;
        int length = max.getZ() - min.getZ() + 1;

        int[] offset = new int[] {
            min.getX() - apiClipboard.getOrigin().getX(),
            min.getY() - apiClipboard.getOrigin().getY(),
            min.getZ() - apiClipboard.getOrigin().getZ()
        };

        int[] blockDataArray = new int[width * height * length];

        apiClipboard.streamBlocks().forEach(entry -> {
            int rx = entry.position().getX() - min.getX();
            int ry = entry.position().getY() - min.getY();
            int rz = entry.position().getZ() - min.getZ();
            if (rx >= 0 && rx < width && ry >= 0 && ry < height && rz >= 0 && rz < length) {
                String blockId = entry.block().getId();
                int paletteId;
                synchronized (paletteCounter) {
                    if (reversePalette.containsKey(blockId)) {
                        paletteId = reversePalette.get(blockId);
                    } else {
                        paletteId = paletteCounter[0]++;
                        palette.put(paletteId, blockId);
                        reversePalette.put(blockId, paletteId);
                    }
                }
                int idx = (ry * length + rz) * width + rx;
                blockDataArray[idx] = paletteId;
            }
        });

        return new SchematicData(
                3,
                3465,
                width,
                height,
                length,
                offset,
                palette,
                blockDataArray,
                new HashMap<>(),
                null
        );
    }

}
