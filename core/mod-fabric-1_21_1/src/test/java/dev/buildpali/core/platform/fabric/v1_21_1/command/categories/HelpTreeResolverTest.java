package dev.buildpali.core.platform.fabric.v1_21_1.command.categories;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Pins how help splits command text into words and treats on/off/flags as option words only at depth two or deeper.
 */
class HelpTreeResolverTest {

    @Test
    void optionWordsAreRecognizedOnlyAtDepthTwoOrMore() {
        assertFalse(HelpTreeResolver.isOptionWord(0, "on"));
        assertFalse(HelpTreeResolver.isOptionWord(1, "on"));
        assertFalse(HelpTreeResolver.isOptionWord(1, "confirm"));
        assertFalse(HelpTreeResolver.isOptionWord(1, "-a"));

        assertTrue(HelpTreeResolver.isOptionWord(2, "on"));
        assertTrue(HelpTreeResolver.isOptionWord(2, "off"));
        assertTrue(HelpTreeResolver.isOptionWord(2, "all"));
        assertTrue(HelpTreeResolver.isOptionWord(2, "confirm"));
        assertTrue(HelpTreeResolver.isOptionWord(2, "reset"));
        assertTrue(HelpTreeResolver.isOptionWord(2, "unlimited"));
        assertTrue(HelpTreeResolver.isOptionWord(2, "-a"));
        assertTrue(HelpTreeResolver.isOptionWord(3, "-hs"));
        assertFalse(HelpTreeResolver.isOptionWord(2, "set"));
    }

    @Test
    void wordsSplitsTrimmedLowercaseTokensAndHandlesBlankInput() {
        assertEquals(List.of(), HelpTreeResolver.words(null));
        assertEquals(List.of(), HelpTreeResolver.words("   "));
        assertEquals(List.of("ai", "analyzetree"), HelpTreeResolver.words("  AI   analyzeTree  "));
        assertEquals(List.of("history", "compound", "start"), HelpTreeResolver.words("history compound start"));
    }

    @Test
    void firstWordAndArgsAfterExtractCommandParts() {
        assertEquals("set", HelpTreeResolver.firstWord("set <pattern>"));
        assertEquals("apply", HelpTreeResolver.firstWord("apply"));
        assertEquals("<pattern>", HelpTreeResolver.argsAfter("/bp edit set <pattern>", 2));
        assertEquals("<type> [radius] [seed]", HelpTreeResolver.argsAfter("/bp terrain generate <type> [radius] [seed]", 2));
        assertEquals("", HelpTreeResolver.argsAfter("/bp ai status", 2));
    }

    @Test
    void helpFlowRegistryContainsCoreCategoryFlows() {
        HelpFlowRegistry.registerFlows();
        assertTrue(HelpRegistry.FLOWS.containsKey("history compound"),
                "history compound flow must be registered");
        assertTrue(HelpRegistry.FLOWS.containsKey("object"),
                "object flow must be registered");
    }
}
