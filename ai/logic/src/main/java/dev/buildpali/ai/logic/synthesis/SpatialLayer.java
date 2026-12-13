package dev.buildpali.ai.logic.synthesis;

import dev.buildpali.api.command.syntax.BlockBoxArgument;
import dev.buildpali.ai.logic.synthesis.schema.SpatialSchema;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Turns a spatial schema into build commands: one base cuboid at the anchor, then one block set per element. */
public final class SpatialLayer {

    public List<String> generateConstructionCommands(SpatialSchema schema) {
        List<String> commands = new ArrayList<String>();
        if (schema == null) return commands;

        int ax = schema.getAnchorX();
        int ay = schema.getAnchorY();
        int az = schema.getAnchorZ();

        // 1. Build main base cuboid (flatting/foundation)
        // The shape command takes dimensions followed by its center.
        commands.add(String.format(Locale.ROOT, "/bp generate cuboid %s %d %d %d at=%d,%d,%d",
                schema.getVoxelType(), schema.getWidth(), schema.getHeight(), schema.getLength(), ax, ay, az));

        // 2. Build sub-elements (like walls, NPC stands, chests)
        for (SpatialSchema.Element element : schema.getElements()) {
            int absX = ax + element.getRelX();
            int absY = ay + element.getRelY();
            int absZ = az + element.getRelZ();
            
            // Generate block set command for specific items/sub-elements
            commands.add(BlockBoxArgument.singleBlockSet(
                    element.getBlockType(), absX, absY, absZ));
        }

        return commands;
    }
    
    public String getAbsoluteCoordinateString(SpatialSchema schema, int relX, int relY, int relZ) {
        int absX = schema.getAnchorX() + relX;
        int absY = schema.getAnchorY() + relY;
        int absZ = schema.getAnchorZ() + relZ;
        return absX + "," + absY + "," + absZ;
    }
}
