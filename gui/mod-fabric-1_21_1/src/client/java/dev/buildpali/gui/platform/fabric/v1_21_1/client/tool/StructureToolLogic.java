package dev.buildpali.gui.platform.fabric.v1_21_1.client.tool;

import net.minecraft.util.math.BlockPos;

import java.util.Locale;

/**
 * Pure command formatting for the structure placement tool.
 */
public final class StructureToolLogic {

    private StructureToolLogic() {}

    /** Builds {@code gen structure <id> at=x,y,z} for a single clicked block. */
    public static String placeCommand(String id, BlockPos at) {
        return "generate structure " + id.toLowerCase(Locale.ROOT) + " at=" + at.getX() + "," + at.getY() + "," + at.getZ();
    }
}
