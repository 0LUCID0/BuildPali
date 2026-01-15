package dev.buildpali.api.maze;

import java.util.Collections;
import java.util.Map;
import javax.annotation.Nullable;

import dev.buildpali.api.world.Block;

/**
 * Immutable value object defining the block palette used when materializing
 * a maze layout into the world.
 *
 * A MazeMaterialPalette specifies which blocks are used for walls, floors,
 * ceilings, and optional special-purpose elements such as entrances or
 * path decorations. Additional custom block mappings may be provided for
 * algorithm-specific or user-defined behaviors.
 *
 * All fields must be immutable, and implementations should defensively copy
 * collections to ensure thread-safety.
 */
public final class MazeMaterialPalette {

    private final Block wallBlock;
    private final Block floorBlock;
    private final Block ceilingBlock;
    private final Block entranceBlock;
    private final Block pathBlock;
    private final Map<String, Block> customBlocks;

    /**
     * Constructs a new material palette for maze generation.
     *
     * @param wallBlock       block used for walls (required)
     * @param floorBlock      block used for floor surfaces (required)
     * @param ceilingBlock    block used for ceilings (required)
     * @param entranceBlock   optional block for maze entrances may be null
     * @param pathBlock       optional block for path decoration may be null
     * @param customBlocks    optional map of custom blocks; will be copied into an immutable map
     */
    public MazeMaterialPalette(
            Block wallBlock,
            Block floorBlock,
            Block ceilingBlock,
            @Nullable Block entranceBlock,
            @Nullable Block pathBlock,
            Map<String, Block> customBlocks
    ) {
        this.wallBlock = wallBlock;
        this.floorBlock = floorBlock;
        this.ceilingBlock = ceilingBlock;
        this.entranceBlock = entranceBlock;
        this.pathBlock = pathBlock;
        this.customBlocks = Collections.unmodifiableMap(customBlocks);
    }

    /**
     * Returns the block used for walls.
     *
     * @return wall block
     */
    public Block getWallBlock() {
        return wallBlock;
    }

    /**
     * Returns the block used for floors.
     *
     * @return floor block
     */
    public Block getFloorBlock() {
        return floorBlock;
    }

    /**
     * Returns the block used for ceilings.
     *
     * @return ceiling block
     */
    public Block getCeilingBlock() {
        return ceilingBlock;
    }

    /**
     * Returns the block used for maze entrances, or null if not defined.
     *
     * @return entrance block or null
     */
    @Nullable
    public Block getEntranceBlock() {
        return entranceBlock;
    }

    /**
     * Returns the block used for path or corridor decoration, or null.
     *
     * @return path block or null
     */
    @Nullable
    public Block getPathBlock() {
        return pathBlock;
    }

    /**
     * Returns an immutable map of custom block entries for specialized
     * algorithms or user-defined palette extensions.
     *
     * @return map of custom blocks
     */
    public Map<String, Block> getCustomBlocks() {
        return customBlocks;
    }
}