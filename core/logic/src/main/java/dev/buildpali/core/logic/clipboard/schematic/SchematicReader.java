package dev.buildpali.core.logic.clipboard.schematic;

import dev.buildpali.api.world.Block;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.api.world.impl.SimpleBlock;

import java.io.File;
import java.io.IOException;
import java.nio.file.Path;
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

    /**
     * Loads a schematic from a file.
     *
     * Note: actual I/O implementation has moved to an optional external module. This shim
     * intentionally throws to avoid creating a compile-time dependency on that module.
     */
    public SchematicData load(File file) throws IOException {
        throw new UnsupportedOperationException("Schematic loading is provided by an optional I/O module and is not available in core");
    }

    // Convert adapter contents into legacy SchematicData structure
    @SuppressWarnings("unused")
    private SchematicData buildSchematicDataFromAdapter(Object adapterPlaceholder) {
        // kept for reference in the future; actual adapter-based build will be implemented in the io module
        throw new UnsupportedOperationException("Not implemented in core shim");
    }

}
