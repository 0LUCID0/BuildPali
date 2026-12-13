package dev.buildpali.core.platform.fabric.v1_21_1.command.categories.gen;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import dev.buildpali.api.world.BlockPos3i;
import java.util.List;
import org.junit.jupiter.api.Test;

/**
 * Checks the points= list of /bp generate path line|surface: absolute x,y,z triples split by ';', at most 32,
 * and anything else refused rather than half read.
 */
class GenPathPointsTest {

    @Test
    void readsTriplesInOrderWithSpacesAround() {
        assertEquals(List.of(BlockPos3i.of(0, 64, 0), BlockPos3i.of(-5, -3, 12)),
            CurveCommandHandler.parsePoints(" 0,64,0 ; -5, -3 ,12"));
    }

    @Test
    void refusesWhatDoesNotRead() {
        assertNull(CurveCommandHandler.parsePoints("0,64"));
        assertNull(CurveCommandHandler.parsePoints("0,64,0;a,1,2"));
        assertNull(CurveCommandHandler.parsePoints("0,64,0;;1,2,3"));
        StringBuilder many = new StringBuilder();
        for (int i = 0; i < 33; i++) many.append(i).append(",64,0;");
        assertNull(CurveCommandHandler.parsePoints(many.toString()), "more than 32 points");
    }
}
