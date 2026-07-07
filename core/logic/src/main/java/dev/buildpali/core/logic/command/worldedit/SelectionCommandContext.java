package dev.buildpali.core.logic.command.worldedit;

import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.core.logic.edit.operation.AsyncEditSession;

import java.util.regex.Matcher;

/**
 * Context object passed to SelectionCommand implementations.
 * Contains matcher, session, selection info, and other necessary information.
 */
public class SelectionCommandContext {
    private final Matcher matcher;
    private final AsyncEditSession session;
    private final BlockProvider blockProvider;
    private final dev.buildpali.api.io.WorldAccess worldAccess;
    private final BlockPos3i selectionPos1;
    private final BlockPos3i selectionPos2;
    private final dev.buildpali.core.logic.edit.mask.Mask activeMask;
    private final dev.buildpali.core.logic.edit.mask.Mask globalMask;

    public SelectionCommandContext(
            Matcher matcher,
            AsyncEditSession session,
            BlockProvider blockProvider,
            dev.buildpali.api.io.WorldAccess worldAccess,
            BlockPos3i selectionPos1,
            BlockPos3i selectionPos2,
            dev.buildpali.core.logic.edit.mask.Mask activeMask,
            dev.buildpali.core.logic.edit.mask.Mask globalMask) {
        this.matcher = matcher;
        this.session = session;
        this.blockProvider = blockProvider;
        this.worldAccess = worldAccess;
        this.selectionPos1 = selectionPos1;
        this.selectionPos2 = selectionPos2;
        this.activeMask = activeMask;
        this.globalMask = globalMask;
    }

    public dev.buildpali.core.logic.edit.mask.Mask getActiveMask() {
        return activeMask;
    }

    public dev.buildpali.core.logic.edit.mask.Mask getGlobalMask() {
        return globalMask;
    }

    public Matcher getMatcher() {
        return matcher;
    }

    public String getGroup(int index) {
        return matcher.group(index);
    }

    public AsyncEditSession getSession() {
        return session;
    }

    public BlockProvider getBlockProvider() {
        return blockProvider;
    }

    public dev.buildpali.api.io.WorldAccess getWorldAccess() {
        return worldAccess;
    }

    public BlockPos3i getSelectionPos1() {
        return selectionPos1;
    }

    public BlockPos3i getSelectionPos2() {
        return selectionPos2;
    }

    /**
     * Check if a selection is available.
     */
    public boolean hasSelection() {
        return selectionPos1 != null && selectionPos2 != null;
    }

    /**
     * Get the bounds of the current selection.
     */
    public SelectionBounds getBounds() {
        return new SelectionBounds(
            Math.min(selectionPos1.getX(), selectionPos2.getX()),
            Math.max(selectionPos1.getX(), selectionPos2.getX()),
            Math.min(selectionPos1.getY(), selectionPos2.getY()),
            Math.max(selectionPos1.getY(), selectionPos2.getY()),
            Math.min(selectionPos1.getZ(), selectionPos2.getZ()),
            Math.max(selectionPos1.getZ(), selectionPos2.getZ())
        );
    }

    /**
     * Helper class for selection bounds.
     */
    public static class SelectionBounds {
        private final int minX, maxX, minY, maxY, minZ, maxZ;

        public SelectionBounds(int minX, int maxX, int minY, int maxY, int minZ, int maxZ) {
            this.minX = minX;
            this.maxX = maxX;
            this.minY = minY;
            this.maxY = maxY;
            this.minZ = minZ;
            this.maxZ = maxZ;
        }

        public int minX() { return minX; }
        public int maxX() { return maxX; }
        public int minY() { return minY; }
        public int maxY() { return maxY; }
        public int minZ() { return minZ; }
        public int maxZ() { return maxZ; }
    }
}
