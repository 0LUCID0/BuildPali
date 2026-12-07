package dev.buildpali.core.logic.command.syntax;

import dev.buildpali.api.world.BlockPos3i;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/** Unit tests for {@link PosOption} coordinate parsing and syntax rejection. */
class PosOptionTest {

    @Test
    void parsesValidTriplesAndTrimsWhitespace() throws OptionException {
        assertArrayEquals(new int[]{0, 64, 0}, PosOption.parse("0,64,0"));
        assertArrayEquals(new int[]{-12, 0, 345}, PosOption.parse(" -12 , 0 , 345 "));
        assertEquals(BlockPos3i.of(10, -5, 20), PosOption.parsePos("10,-5,20"));
    }

    @Test
    void rejectsMalformedTriplesWithBadPos() {
        for (String bad : new String[]{"", "  ", "1,2", "1,2,3,4", "1,a,3", "1..2,3", "1,2,"}) {
            OptionException ex = assertThrows(OptionException.class, () -> PosOption.parse(bad), bad);
            assertEquals("bad_pos", ex.key());
        }
        OptionException nul = assertThrows(OptionException.class, () -> PosOption.parse(null));
        assertEquals("bad_pos", nul.key());
    }
}
