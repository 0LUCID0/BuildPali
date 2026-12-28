package dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.panels;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** Checks that a text is broken into lines of its width with every character kept, at words and joints where it can. */
class WrappedTextTest {

    private static String wrap(String text, int width) {
        return WrappedText.wrap(text, width, String::length);   // each char one wide
    }

    @Test
    void aTextThatFitsIsLeftAlone() {
        assertEquals("history", wrap("history", 7));
        assertEquals("", wrap("", 0));
    }

    @Test
    void aLongTextBreaksBetweenWords() {
        assertEquals("edit set\nstone", wrap("edit set stone", 8));
        assertEquals("edit\nset\nstone", wrap("edit set stone", 5));
    }

    @Test
    void aWordLongerThanALineBreaksAtAJointElseWhereItMust() {
        assertEquals("set\nminecraft:\noak_planks", wrap("set minecraft:oak_planks", 12));
        assertEquals("abcd\nefgh\ni", wrap("abcdefghi", 4));
        assertEquals("a\nb", wrap("ab", 0));   // no width at all: still one character a line
    }

    @Test
    void aCharacterOfTwoHalvesIsNotSplit() {
        assertEquals("a\n\uD83C\uDFE0\nb", wrap("a\uD83C\uDFE0b", 2));
    }
}
