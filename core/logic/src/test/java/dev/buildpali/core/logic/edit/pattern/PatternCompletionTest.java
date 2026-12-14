package dev.buildpali.core.logic.edit.pattern;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Arrays;
import org.junit.jupiter.api.Test;

/** Checks where pattern completion types and that it offers only the canonical weighted form for a number. */
class PatternCompletionTest {

    private static void split(String input, String head, String word) {
        PatternCompletion.Point p = PatternCompletion.at(input);
        assertEquals(head, p.head, "head of " + input);
        assertEquals(word, p.word, "word of " + input);
    }

    @Test
    void theWordStartsAfterTheLastCommaOrOpeningBracket() {
        split("", "", "");
        split("sto", "", "sto");
        split("stone,di", "stone,", "di");
        split("weight(60,sto", "weight(60,", "sto");
        split("noise(simplex,stone,", "noise(simplex,stone,", "");
        split("weight(6", "weight(", "6");
    }

    @Test
    void commasInsideBlockStatesNbtAndQuotesDoNotSplit() {
        split("oak_stairs[facing=east,half=to", "", "oak_stairs[facing=east,half=to");
        split("stone,chest{Items:[a,b", "stone,", "chest{Items:[a,b");
        split("nbt(oak_sign,'{a,b", "nbt(oak_sign,", "'{a,b");
    }

    @Test
    void aBareNumberBecomesAWeightedEntryOnlyAtTheStartOfAnItem() {
        assertEquals(Arrays.asList("weight(60,"), PatternCompletion.numberTemplates(PatternCompletion.at("60")));
        assertEquals(Arrays.asList("weight(2.5,"), PatternCompletion.numberTemplates(PatternCompletion.at("stone,2.5")));
        assertTrue(PatternCompletion.numberTemplates(PatternCompletion.at("weight(60")).isEmpty());
        assertTrue(PatternCompletion.numberTemplates(PatternCompletion.at("60%")).isEmpty());
        assertTrue(PatternCompletion.numberTemplates(PatternCompletion.at("stone")).isEmpty());
    }

    @Test
    void functionsAreOfferedWithTheirBracketAndMatchParser() {
        assertEquals(Arrays.asList("weight("), PatternCompletion.functions("wei"));
        assertEquals(Arrays.asList("existing()"), PatternCompletion.functions("exi"));
        for (String f : PatternCompletion.functions("")) {
            assertTrue(PatternFunctions.USAGE.containsKey(f.substring(0, f.indexOf('('))), f);
        }
    }
}
