package dev.buildpali.ai.logic.mcp;

import dev.buildpali.api.io.WorldAccess;
import dev.buildpali.api.world.Block;
import dev.buildpali.api.world.BlockPos3i;

/**
 * World adapter interface used by the MCP tool server in pure-Java logic.
 */
public interface McpWorldAccess extends WorldAccess {

    String DEFAULT_AIR_BLOCK = "minecraft:air";

    default String getBlockId(BlockPos3i pos) {
        Block b = getBlock(pos);
        return b != null ? b.getId() : DEFAULT_AIR_BLOCK;
    }

    void setBlockId(BlockPos3i pos, String blockId);

    default int getMinY() {
        return -64;
    }

    default int getMaxY() {
        return 319;
    }
}
