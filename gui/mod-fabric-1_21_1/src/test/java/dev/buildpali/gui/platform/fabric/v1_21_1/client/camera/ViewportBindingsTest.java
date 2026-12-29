package dev.buildpali.gui.platform.fabric.v1_21_1.client.camera;

import org.junit.jupiter.api.Test;

import static dev.buildpali.gui.platform.fabric.v1_21_1.client.camera.ViewportBindings.BLENDER;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.camera.ViewportBindings.STANDARD;
import static org.junit.jupiter.api.Assertions.*;

/**
 * Checks what each button, wheel and modifier does in the two control schemes, changed one by one, and swapped.
 */
class ViewportBindingsTest {

    @Test
    void blenderOrbitsPansAndMovesWithTheMiddleButton() {
        assertEquals(ViewportBindings.Action.ORBIT, ViewportBindings.drag(BLENDER, null, 2));
        assertEquals(ViewportBindings.Action.PAN, ViewportBindings.drag(BLENDER, null, 6));
        assertEquals(ViewportBindings.Action.DOLLY, ViewportBindings.drag(BLENDER, null, 10));
        assertEquals(ViewportBindings.Action.ORBIT, ViewportBindings.drag(BLENDER, null, 16), "Alt + left orbits too");
        assertEquals(ViewportBindings.Action.USE, ViewportBindings.drag(BLENDER, null, 0));
        assertEquals(3, ViewportBindings.get(BLENDER, null, ViewportBindings.Action.ZOOM), "the wheel moves in and out");
    }

    @Test
    void aFlyingKeyHeldLeavesAPlainDragAsItIs() {
        assertEquals(ViewportBindings.Action.PAN, ViewportBindings.drag(STANDARD, null, 6), "Shift is Minecraft's fly-down key");
        assertEquals(ViewportBindings.Action.LOOK, ViewportBindings.drag(STANDARD, null, 8), "Ctrl is the boost key");
    }

    @Test
    void swappingExchangesTheToolAndTheLookAndSwappingAgainGivesTheSchemeBack() {
        for (String scheme : new String[] { STANDARD, BLENDER }) {
            assertFalse(ViewportBindings.swapped(scheme, null));
            int[] swapped = ViewportBindings.swap(scheme, null);
            assertTrue(ViewportBindings.swapped(scheme, swapped));
            assertEquals(ViewportBindings.get(scheme, null, ViewportBindings.Action.USE), ViewportBindings.get(scheme, swapped, ViewportBindings.Action.LOOK));
            assertEquals(ViewportBindings.get(scheme, null, ViewportBindings.Action.PAN), ViewportBindings.get(scheme, swapped, ViewportBindings.Action.PAN));
            assertNull(ViewportBindings.swap(scheme, swapped), "as it comes, nothing is kept as changed");
        }
        int[] pan = ViewportBindings.bind(STANDARD, null, ViewportBindings.Action.PAN, 5);
        int[] back = ViewportBindings.swap(STANDARD, ViewportBindings.swap(STANDARD, pan));
        assertArrayEquals(pan, back, "a button changed by hand stays through the swap");
    }

    @Test
    void aPickOnTheLookButtonNeverEndsUpOnTheTools() {
        int[] pick = ViewportBindings.bind(STANDARD, null, ViewportBindings.Action.PICK, 0);
        int[] swapped = ViewportBindings.swap(STANDARD, pick);
        assertNotEquals(ViewportBindings.get(STANDARD, swapped, ViewportBindings.Action.USE), ViewportBindings.get(STANDARD, swapped, ViewportBindings.Action.PICK));
    }

    @Test
    void standardUsesRightForToolsAndDistinguishesMiddleClickFromDrag() {
        assertEquals(ViewportBindings.Action.USE, ViewportBindings.drag(STANDARD, null, 1));
        assertEquals(ViewportBindings.Action.LOOK, ViewportBindings.drag(STANDARD, null, 0));
        assertEquals(ViewportBindings.Action.PAN, ViewportBindings.drag(STANDARD, null, 2));
        assertEquals(2, ViewportBindings.get(STANDARD, null, ViewportBindings.Action.PICK));
    }

    @Test
    void mouseOverridesAreIndependentAndReserveToolGestures() {
        int chord = ViewportBindings.chord(0, true, true, false);
        int[] custom = ViewportBindings.bind(STANDARD, null, ViewportBindings.Action.PAN, chord);
        assertEquals(ViewportBindings.Action.PAN, ViewportBindings.drag(STANDARD, custom, chord));
        assertEquals(ViewportBindings.Action.USE, ViewportBindings.drag(STANDARD, custom, 1));
        assertFalse(ViewportBindings.available(STANDARD, custom, ViewportBindings.Action.USE, chord));
        assertTrue(ViewportBindings.available(STANDARD, custom, ViewportBindings.Action.PICK, chord));
        assertEquals(2, ViewportBindings.get(STANDARD, null, ViewportBindings.Action.PAN));
        int[] pick = ViewportBindings.bind(STANDARD, null, ViewportBindings.Action.PICK, 5);
        assertNull(ViewportBindings.drag(STANDARD, pick, 5), "a modified pick must not also apply the tool");
    }

    @Test
    void brushWheelActionsUnifyModifiersAndFillWhatShorterBindingsLeaveOut() {
        for (String scheme : new String[] { STANDARD, BLENDER }) {
            assertEquals(11, ViewportBindings.get(scheme, null, ViewportBindings.Action.BRUSH_RADIUS));
            assertEquals(7, ViewportBindings.get(scheme, null, ViewportBindings.Action.BRUSH_STRENGTH));
        }

        int ctrlAltWheel = ViewportBindings.chord(3, false, true, true);
        int shiftAltWheel = ViewportBindings.chord(3, true, false, true);
        int[] legacy = {1, 2, 0, 16, 2, 17, 19};
        int[] updated = ViewportBindings.bind(STANDARD, legacy, ViewportBindings.Action.BRUSH_RADIUS, ctrlAltWheel);
        assertEquals(ctrlAltWheel, ViewportBindings.get(STANDARD, updated, ViewportBindings.Action.BRUSH_RADIUS));
        assertEquals(7, ViewportBindings.get(STANDARD, updated, ViewportBindings.Action.BRUSH_STRENGTH));

        updated = ViewportBindings.bind(STANDARD, updated, ViewportBindings.Action.BRUSH_STRENGTH, shiftAltWheel);
        assertEquals(shiftAltWheel, ViewportBindings.get(STANDARD, updated, ViewportBindings.Action.BRUSH_STRENGTH));
        assertFalse(ViewportBindings.available(STANDARD, updated, ViewportBindings.Action.ZOOM, ctrlAltWheel));
        assertNull(ViewportBindings.drag(STANDARD, updated, ctrlAltWheel));
    }
}
