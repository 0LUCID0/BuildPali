package dev.buildpali.gui.platform.fabric.v1_21_1.client.input;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.camera.ViewportBindings;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Checks temporary Shift/Alt/Shift+Alt selection combine overrides and viewport USE chord exclusion.
 */
class SelectionModeResolverTest {

    @Test
    void shiftAltAndBothTemporarilyOverrideConfiguredSelectionMode() {
        int plainLeft = ViewportBindings.chord(0, false, false, false);
        assertEquals("new", SelectionModeResolver.resolve("new", false, false, plainLeft));
        assertEquals("add", SelectionModeResolver.resolve("new", true, false, plainLeft));
        assertEquals("sub", SelectionModeResolver.resolve("new", false, true, plainLeft));
        assertEquals("intersect", SelectionModeResolver.resolve("new", true, true, plainLeft));
        assertEquals("sub", SelectionModeResolver.resolve("sub", false, false, plainLeft));
        assertEquals("add", SelectionModeResolver.resolve("sub", true, false, plainLeft));
        assertEquals("new", SelectionModeResolver.resolve(null, false, false, plainLeft));
        assertEquals("new", SelectionModeResolver.resolve("  ", false, false, plainLeft));
    }

    @Test
    void modifiersOwnedByViewportUseChordDoNotHijackSelectionMode() {
        int shiftLeft = ViewportBindings.chord(0, true, false, false);
        assertEquals("new", SelectionModeResolver.resolve("new", true, false, shiftLeft));
        assertEquals("sub", SelectionModeResolver.resolve("new", true, true, shiftLeft));

        int altLeft = ViewportBindings.chord(0, false, false, true);
        assertEquals("new", SelectionModeResolver.resolve("new", false, true, altLeft));
        assertEquals("add", SelectionModeResolver.resolve("new", true, true, altLeft));
    }
}
