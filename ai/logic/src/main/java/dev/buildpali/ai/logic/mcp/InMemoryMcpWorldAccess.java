package dev.buildpali.ai.logic.mcp;

import dev.buildpali.api.world.Block;
import dev.buildpali.api.world.BlockPos3i;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Pure-Java in-memory {@link McpWorldAccess} implementation for testing and dry-run staging.
 */
public final class InMemoryMcpWorldAccess implements McpWorldAccess {

    private final String worldName;
    private final int minY;
    private final int maxY;
    private final Map<BlockPos3i, Block> blocks = new ConcurrentHashMap<>();

    public InMemoryMcpWorldAccess() {
        this("overworld", -64, 319);
    }

    public InMemoryMcpWorldAccess(String worldName, int minY, int maxY) {
        this.worldName = worldName != null ? worldName : "world";
        this.minY = minY;
        this.maxY = maxY;
    }

    @Override
    public Block getBlock(BlockPos3i pos) {
        if (pos == null) {
            return SimpleMcpBlock.of(DEFAULT_AIR_BLOCK);
        }
        Block block = blocks.get(pos);
        return block != null ? block : SimpleMcpBlock.of(DEFAULT_AIR_BLOCK);
    }

    @Override
    public void setBlock(BlockPos3i pos, Block block) {
        Objects.requireNonNull(pos, "pos");
        String id = block != null ? block.getId() : DEFAULT_AIR_BLOCK;
        if (Block.isAirId(id) && (block == null || block.getProperties().isEmpty())) {
            blocks.remove(pos);
        } else {
            blocks.put(pos, block);
        }
    }

    @Override
    public void setBlockId(BlockPos3i pos, String blockId) {
        String normalized = normalizeBlockId(blockId);
        if (Block.isAirId(normalized)) {
            blocks.remove(pos);
        } else {
            blocks.put(pos, SimpleMcpBlock.of(normalized));
        }
    }

    @Override
    public String getWorldName() {
        return worldName;
    }

    @Override
    public void flush() {
        // In-memory store applies immediately
    }

    @Override
    public int getMinY() {
        return minY;
    }

    @Override
    public int getMaxY() {
        return maxY;
    }

    public static String normalizeBlockId(String blockId) {
        if (blockId == null || blockId.trim().isEmpty()) {
            return DEFAULT_AIR_BLOCK;
        }
        String trimmed = blockId.trim();
        return trimmed.indexOf(':') >= 0 ? trimmed : "minecraft:" + trimmed;
    }

    /**
     * Lightweight pure-Java {@link Block} value object supporting properties.
     */
    public static final class SimpleMcpBlock implements Block {
        private final String id;
        private final Map<String, String> properties;

        public SimpleMcpBlock(String id, Map<String, String> properties) {
            this.id = Objects.requireNonNull(id, "id");
            this.properties = properties == null || properties.isEmpty()
                    ? Collections.<String, String>emptyMap()
                    : Collections.unmodifiableMap(new LinkedHashMap<>(properties));
        }

        public static SimpleMcpBlock of(String id) {
            return new SimpleMcpBlock(id, Collections.<String, String>emptyMap());
        }

        @Override
        public String getId() {
            return id;
        }

        @Override
        public Map<String, String> getProperties() {
            return properties;
        }

        @Override
        public Block withProperty(String name, String value) {
            Map<String, String> copy = new LinkedHashMap<>(properties);
            if (value == null) {
                copy.remove(name);
            } else {
                copy.put(name, value);
            }
            return new SimpleMcpBlock(id, copy);
        }

        @Override
        public boolean equals(Object o) {
            if (this == o) return true;
            if (!(o instanceof SimpleMcpBlock)) return false;
            SimpleMcpBlock that = (SimpleMcpBlock) o;
            return Objects.equals(id, that.id) && Objects.equals(properties, that.properties);
        }

        @Override
        public int hashCode() {
            return Objects.hash(id, properties);
        }

        @Override
        public String toString() {
            return id;
        }
    }
}
