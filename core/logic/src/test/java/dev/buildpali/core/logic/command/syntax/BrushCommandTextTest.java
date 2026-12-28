package dev.buildpali.core.logic.command.syntax;

import dev.buildpali.api.msg.InputException;
import org.junit.jupiter.api.Test;

import java.util.Arrays;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

/** Command brush texts: the point and radius go in with a $, and what cannot be filled is refused when the brush is bound. */
class BrushCommandTextTest {

    @Test
    void commandsGetThePointAndTheRadius() {
        BrushCommandText text = new BrushCommandText("/setblock $x $calc($y + 1) $z stone; ;bp near drain $size at=$x,$y,$z");
        assertEquals(Arrays.asList("setblock 5 -59 -7 stone", "bp near drain 3 at=5,-60,-7"), text.at(5, -60, -7, 3));
    }

    @Test
    void aDoubledDollarIsLeftForThePlayersOwnVariable() {
        assertEquals(Arrays.asList("bp near fill holes $wall 3"), new BrushCommandText("bp near fill holes $$wall $size").at(0, 0, 0, 3));
    }

    @Test
    void placesInBracesAreRefusedWithTheDollarForm() {
        InputException refused = assertThrows(InputException.class, () -> new BrushCommandText("setblock {x} {y} {z} stone"));
        assertEquals("msg.parse.template.write_as", refused.getKey());
        assertArrayEquals(new Object[]{"fixed", "$x"}, refused.getArgs());
        // SNBT braces are no places
        assertEquals(Arrays.asList("setblock 1 2 3 chest{Lock:\"k\"}"),
            new BrushCommandText("setblock $x $y $z chest{Lock:\"k\"}").at(1, 2, 3, 4));
    }

    @Test
    void whatCanNeverBeFilledIsRefusedWhenBound() {
        assertEquals("msg.parse.template.unknown_name_near",
            assertThrows(InputException.class, () -> new BrushCommandText("setblock $x $y $z stone; say $sise")).getKey());
        assertEquals("msg.parse.template.calc",
            assertThrows(InputException.class, () -> new BrushCommandText("say $calc($x +)")).getKey());
        // no result at one point is no reason to refuse the brush
        assertEquals(Arrays.asList("say 1"), new BrushCommandText("say $calc(sqrt($x - 200))").at(201, 0, 0, 1));
    }
}
