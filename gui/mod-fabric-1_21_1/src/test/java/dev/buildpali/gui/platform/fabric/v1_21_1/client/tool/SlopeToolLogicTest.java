package dev.buildpali.gui.platform.fabric.v1_21_1.client.tool;

import dev.buildpali.api.world.impl.SimpleBlock;
import dev.buildpali.core.logic.edit.terrain.GroundColumn;
import net.minecraft.util.math.BlockPos;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** The ground block a click of the slope tool means, also where there is no ground at all. */
class SlopeToolLogicTest {

    private static final BlockPos CLICKED = new BlockPos(3, 70, -2);

    /** A leaf at the clicked block, and {@code ground} at y 64 under it. */
    private static GroundColumn.Blocks leafOver(String ground) {
        return (x, y, z) -> y == 70 ? new SimpleBlock("minecraft:oak_leaves") : y == 64 && ground != null ? new SimpleBlock(ground) : null;
    }

    @Test
    void aClickOnALeafMeansTheGroundUnderIt() {
        assertEquals(new BlockPos(3, 64, -2), SlopeToolLogic.point(leafOver("minecraft:stone"), CLICKED, -64));
    }

    @Test
    void overTheVoidItStaysTheClickedBlock() {
        assertEquals(CLICKED, SlopeToolLogic.point(leafOver(null), CLICKED, -64));
    }
}
