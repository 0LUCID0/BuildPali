package dev.buildpali.core.logic.util;

import dev.buildpali.api.msg.InputException;
import dev.buildpali.core.logic.edit.mask.MaskParser;
import dev.buildpali.core.logic.edit.pattern.PatternParser;
import dev.buildpali.api.world.impl.SimpleBlock;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;

/** Text nested thousands deep is refused with a message; it used to overflow the stack, which stops the server. */
class InputDepthTest {

    private static final int DEEP = 15_000;

    private static String times(String s, int n) {
        StringBuilder b = new StringBuilder(s.length() * n);
        for (int i = 0; i < n; i++) b.append(s);
        return b.toString();
    }

    @Test
    void deepMasksAreRefused() {
        assertThrows(InputException.class, () -> MaskParser.parse(times("(", DEEP) + "stone" + times(")", DEEP)));
        assertThrows(InputException.class, () -> MaskParser.parse(times("!", DEEP) + "stone"));
        assertDoesNotThrow(() -> MaskParser.parse("!(stone|(dirt&!grass_block))"));
    }

    @Test
    void deepPatternsAreRefused() {
        assertThrows(InputException.class,
            () -> PatternParser.parse(times("(", DEEP) + "stone" + times(")", DEEP), n -> new SimpleBlock("minecraft:" + n)));
        assertDoesNotThrow(() -> PatternParser.parse("((stone))", n -> new SimpleBlock("minecraft:" + n)));
    }

    @Test
    void deepNbtIsRefusedAndQuotedTextIsNot() {
        assertThrows(InputException.class, () -> InputDepth.checkNbt("{a:" + times("[", 200) + times("]", 200) + "}"));
        assertDoesNotThrow(() -> InputDepth.checkNbt("{a:\"" + times("[", 200) + "\\\"" + times("[", 200) + "\"}"));
    }
}
