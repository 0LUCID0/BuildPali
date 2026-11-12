package dev.buildpali.api.world;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * 일괄 배치할 {@link BlockPlacement} 컬렉션 및 변환 유틸리티.
 */
public final class BlockPlacementBatch {

    private final List<BlockPlacement> placements;

    public BlockPlacementBatch() {
        this.placements = new ArrayList<BlockPlacement>();
    }

    public BlockPlacementBatch(List<BlockPlacement> placements) {
        this.placements = placements != null ? new ArrayList<BlockPlacement>(placements) : new ArrayList<BlockPlacement>();
    }

    public void add(BlockPlacement placement) {
        if (placement != null) {
            placements.add(placement);
        }
    }

    public void add(int x, int y, int z, String blockId) {
        placements.add(new BlockPlacement(x, y, z, blockId));
    }

    public List<BlockPlacement> getPlacements() {
        return Collections.unmodifiableList(placements);
    }

    public int size() {
        return placements.size();
    }

    public boolean isEmpty() {
        return placements.isEmpty();
    }

    /**
     * 바닐라 /setblock 명령 목록으로 변환합니다.
     */
    public List<String> toSetblockCommands() {
        List<String> commands = new ArrayList<String>(placements.size());
        for (BlockPlacement p : placements) {
            commands.add(p.toSetblockCommand());
        }
        return commands;
    }
}
