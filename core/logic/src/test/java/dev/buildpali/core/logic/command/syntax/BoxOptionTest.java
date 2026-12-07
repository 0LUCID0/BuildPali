package dev.buildpali.core.logic.command.syntax;

import dev.buildpali.api.world.BlockPos3i;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/** Unit tests for {@link BoxOption} parsing and syntax rejection. */
class BoxOptionTest {

    @Test
    void parsesValidBoxes() throws OptionException {
        BlockPos3i[] pos = BoxOption.parse("1,64,-3..10,70,5");
        assertEquals(BlockPos3i.of(1, 64, -3), pos[0]);
        assertEquals(BlockPos3i.of(10, 70, 5), pos[1]);

        BlockPos3i[] spaced = BoxOption.parse(" -5, 0, 12 .. 0, -64, -12 ");
        assertEquals(BlockPos3i.of(-5, 0, 12), spaced[0]);
        assertEquals(BlockPos3i.of(0, -64, -12), spaced[1]);
    }

    @Test
    void rejectsMalformedBoxes() {
        for (String bad : new String[]{
            null,
            "",
            "1,2,3",
            "1,2,3..4,5",
            "1,2,3..4,5,6,7",
            "1,2,3..4,5,6..7,8,9",
            "1,2,a..4,5,6",
            "1 2 3..4 5 6"
        }) {
            OptionException ex = assertThrows(OptionException.class, () -> BoxOption.parse(bad), String.valueOf(bad));
            assertEquals("bad_box", ex.key());
        }
    }
}
