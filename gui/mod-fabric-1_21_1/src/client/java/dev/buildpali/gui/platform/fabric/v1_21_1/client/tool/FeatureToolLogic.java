package dev.buildpali.gui.platform.fabric.v1_21_1.client.tool;

import net.minecraft.util.math.BlockPos;

import java.util.Locale;

/**
 * Pure command formatting for the feature placement tool.
 */
public final class FeatureToolLogic {

    private FeatureToolLogic() {}

    /** Builds {@code gen feature <id> at=x,y,z} for a single clicked block. */
    public static String placeCommand(String id, BlockPos at) {
        return "generate feature " + id.toLowerCase(Locale.ROOT) + " at=" + at.getX() + "," + at.getY() + "," + at.getZ();
    }
}
