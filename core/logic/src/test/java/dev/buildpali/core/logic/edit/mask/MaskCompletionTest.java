package dev.buildpali.core.logic.edit.mask;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.buildpali.core.logic.edit.pattern.PatternCompletion;
import java.util.Arrays;
import org.junit.jupiter.api.Test;

/** Checks that mask completion starts a word after operators and brackets, and offers functions as the parser reads them. */
class MaskCompletionTest {

    @Test
    void theWordStartsAfterTheLastOperatorOrBracket() {
        PatternCompletion.Point p = MaskCompletion.at("#solid&!st");
        assertEquals("#solid&!", p.head);
        assertEquals("st", p.word);
        p = MaskCompletion.at("above(oak_stairs[facing=north|south],ston");
        assertEquals("above(oak_stairs[facing=north|south],", p.head);   // a | inside block states is not an operator
        assertEquals("ston", p.word);
        assertEquals("", MaskCompletion.at("").head);
    }

    @Test
    void functionsAreOfferedWithTheirBracket() {
        assertEquals(Arrays.asList("above("), MaskCompletion.functions("abo"));
        assertEquals(Arrays.asList("surface()", "surfaceangle("), MaskCompletion.functions("surf"));
        for (String f : MaskCompletion.functions("")) assertTrue(MaskFunctions.isFunction(f.substring(0, f.indexOf('('))));
    }
}
