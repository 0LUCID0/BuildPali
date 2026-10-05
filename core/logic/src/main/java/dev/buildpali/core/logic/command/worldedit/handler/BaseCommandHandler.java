package dev.buildpali.core.logic.command.worldedit.handler;

import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.core.logic.edit.operation.AsyncEditSession;
import dev.buildpali.api.io.WorldAccess;
import dev.buildpali.core.logic.command.worldedit.BlockProvider;
import java.util.regex.Matcher;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Base class for command handlers with common utilities.
 */
public abstract class BaseCommandHandler implements CommandHandler {
    protected final AsyncEditSession session;
    protected final BlockProvider blockProvider;
    protected final WorldAccess worldAccess;
    protected final String sourceId;
    protected BlockPos3i currentPosition;

    public BaseCommandHandler(AsyncEditSession session, BlockProvider blockProvider,
                             WorldAccess worldAccess, String sourceId, BlockPos3i currentPosition) {
        this.session = session;
        this.blockProvider = blockProvider;
        this.worldAccess = worldAccess;
        this.sourceId = sourceId;
        this.currentPosition = currentPosition;
    }

    /**
     * Extract coordinates from matcher groups if available.
     */
    protected BlockPos3i extractCoordinates(Matcher matcher, int... groupNumbers) {
        try {
            if (groupNumbers.length >= 3) {
                int xGroup = groupNumbers[0];
                int yGroup = groupNumbers[1];
                int zGroup = groupNumbers[2];

                if (xGroup <= matcher.groupCount() && yGroup <= matcher.groupCount() && zGroup <= matcher.groupCount()) {
                    String xStr = matcher.group(xGroup);
                    String yStr = matcher.group(yGroup);
                    String zStr = matcher.group(zGroup);

                    if (xStr != null && yStr != null && zStr != null) {
                        int x = Integer.parseInt(xStr);
                        int y = Integer.parseInt(yStr);
                        int z = Integer.parseInt(zStr);
                        return BlockPos3i.of(x, y, z);
                    }
                }
            }
        } catch (Exception e) {
            // If parsing fails, return null
        }
        return null;
    }

    /**
     * Get position for shape operation.
     */
    protected BlockPos3i getPosition(Matcher matcher, int... groupNumbers) {
        BlockPos3i extracted = extractCoordinates(matcher, groupNumbers);
        return extracted != null ? extracted : currentPosition;
    }
}
