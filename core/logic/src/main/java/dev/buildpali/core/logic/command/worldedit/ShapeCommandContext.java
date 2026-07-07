package dev.buildpali.core.logic.command.worldedit;

import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.core.logic.edit.operation.AsyncEditSession;

import java.util.regex.Matcher;

/**
 * Context object passed to ShapeCommand implementations.
 * Contains matcher, session, and other necessary information for command execution.
 */
public class ShapeCommandContext {
    private final Matcher matcher;
    private final AsyncEditSession session;
    private final BlockProvider blockProvider;
    private final dev.buildpali.api.io.WorldAccess worldAccess;
    private final BlockPos3i currentPosition;
    private final dev.buildpali.core.logic.edit.mask.Mask activeMask;
    private final dev.buildpali.core.logic.edit.mask.Mask globalMask;

    public ShapeCommandContext(
            Matcher matcher,
            AsyncEditSession session,
            BlockProvider blockProvider,
            dev.buildpali.api.io.WorldAccess worldAccess,
            BlockPos3i currentPosition,
            dev.buildpali.core.logic.edit.mask.Mask activeMask,
            dev.buildpali.core.logic.edit.mask.Mask globalMask) {
        this.matcher = matcher;
        this.session = session;
        this.blockProvider = blockProvider;
        this.worldAccess = worldAccess;
        this.currentPosition = currentPosition;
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

    public BlockPos3i getCurrentPosition() {
        return currentPosition;
    }

    /**
     * Extract coordinates from regex groups.
     * @param groupIndices the group indices to extract (e.g., [4, 5, 6] for x, y, z)
     * @return BlockPos3i with the extracted coordinates, or currentPosition if coordinates are null
     */
    public BlockPos3i extractCoordinates(int[] groupIndices) {
        try {
            if (groupIndices != null && groupIndices.length >= 3) {
                String xStr = matcher.group(groupIndices[0]);
                String yStr = matcher.group(groupIndices[1]);
                String zStr = matcher.group(groupIndices[2]);

                if (xStr != null && yStr != null && zStr != null) {
                    int x = Integer.parseInt(xStr);
                    int y = Integer.parseInt(yStr);
                    int z = Integer.parseInt(zStr);
                    return BlockPos3i.of(x, y, z);
                }
            }
        } catch (Exception e) {
            // Fall back to current position on error
        }
        return currentPosition;
    }
}
