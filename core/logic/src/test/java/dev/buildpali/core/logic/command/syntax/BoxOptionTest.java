package dev.buildpali.core.logic.command.syntax;

import dev.buildpali.api.world.BlockPos3i;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/** Unit tests for {@link BoxOption} parsing and syntax rejection. */
class BoxOptionTest {

    @Test
    void resolvesTheIssuingPlayersPointsIndependently() throws OptionException {
        BlockPos3i first = BlockPos3i.of(7, -32, 4);
        BlockPos3i second = BlockPos3i.of(-9, 70, 11);
        PosOption.setSelectionReader((player, index) -> index == 1 ? first : "both".equals(player) ? second : null);
        try {
            assertArrayEquals(new int[]{7, -32, 4}, PosOption.parse("pos1", "partial"));
            assertArrayEquals(new BlockPos3i[]{second, first}, BoxOption.parse("pos2..pos1", "both"));
            assertArrayEquals(new BlockPos3i[]{first, second}, BoxOption.parse("pos1..-9,70,11", "partial"));
            assertArrayEquals(new BlockPos3i[]{second, first}, BoxOption.parse("-9,70,11..pos1", "partial"));
            OptionException missing = assertThrows(OptionException.class, () -> BoxOption.parse("pos1..pos2", "partial"));
            assertEquals("missing_point", missing.key());
            assertEquals("pos2", missing.word());
            assertThrows(OptionException.class, () -> PosOption.parse("pos1", null));
        } finally {
            PosOption.setSelectionReader((player, index) -> null);
        }
    }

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
    void parsesTheSingleBlockCommandEmittedForAiEdits() throws OptionException {
        String command = dev.buildpali.api.command.syntax.BlockBoxArgument.singleBlockSet("stone", 10, -64, 20);
        String prefix = "/bp edit set stone box=";
        assertTrue(command.startsWith(prefix));
        BlockPos3i point = BlockPos3i.of(10, -64, 20);
        assertArrayEquals(new BlockPos3i[]{point, point}, BoxOption.parse(command.substring(prefix.length())));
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
