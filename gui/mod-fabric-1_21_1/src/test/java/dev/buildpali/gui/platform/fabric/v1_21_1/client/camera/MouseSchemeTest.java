package dev.buildpali.gui.platform.fabric.v1_21_1.client.camera;

import org.junit.jupiter.api.Test;

import static dev.buildpali.gui.platform.fabric.v1_21_1.client.camera.MouseScheme.Action.*;
import static org.junit.jupiter.api.Assertions.*;

/**
 * Checks which mouse buttons orbit, pan and use tools in each mouse scheme, inversion, and that overrides never take
 * tool gestures.
 */
class MouseSchemeTest {

    @Test
    void minecraftSchemeTurnsTheViewWithTheDragsAMinecraftPlayerKnows() {
        String s = MouseScheme.MINECRAFT;
        assertEquals(LOOK, MouseScheme.drag(s, 1, false, false, false, false), "right drag");
        assertEquals(LOOK, MouseScheme.drag(s, 0, false, false, false, true), "left drag, no tool");
        assertEquals(NONE, MouseScheme.drag(s, 0, false, false, false, false), "left drag is the tool's");
        assertEquals(ORBIT, MouseScheme.drag(s, 0, true, false, false, false));
        assertEquals(PAN, MouseScheme.drag(s, 2, false, false, false, true));
        assertEquals(PAN, MouseScheme.drag(s, 2, false, true, false, true), "Shift + middle pans as before");
        assertEquals(PAN, MouseScheme.drag(s, 2, false, false, true, true), "no Ctrl drag: Ctrl is the boost key");
        assertEquals(DOLLY, MouseScheme.drag(s, 1, true, false, false, true), "Alt + right moves forward / back");
        assertTrue(MouseScheme.altWheelDollies(s));
        assertFalse(MouseScheme.wheelDollies(s));
    }

    @Test
    void blenderSchemeOrbitsWithTheMiddleButton() {
        String s = MouseScheme.BLENDER;
        assertEquals(ORBIT, MouseScheme.drag(s, 2, false, false, false, true));
        assertEquals(PAN, MouseScheme.drag(s, 2, false, true, false, true));
        assertEquals(DOLLY, MouseScheme.drag(s, 2, false, false, true, true));
        assertEquals(NONE, MouseScheme.drag(s, 0, false, false, false, true));
        assertTrue(MouseScheme.wheelDollies(s));
    }

    @Test
    void anUnknownSchemeIsMinecraft() {
        assertEquals(MouseScheme.MINECRAFT, MouseScheme.normalize(null));
        assertEquals(MouseScheme.MINECRAFT, MouseScheme.normalize("maya"));
    }

    @Test
    void directionsFollowTheMouseUnlessInverted() {
        assertArrayEquals(new double[] { 5, 3 }, MouseScheme.look(5, 3, false, false));
        assertArrayEquals(new double[] { -5, -3 }, MouseScheme.look(5, 3, true, true));
        // the view goes the way the mouse goes: drag right and down, it moves right and down
        assertArrayEquals(new double[] { 5, -3 }, MouseScheme.pan(5, 3, false));
        // inverted, the world follows the cursor: the camera goes left and up
        assertArrayEquals(new double[] { -5, 3 }, MouseScheme.pan(5, 3, true));
        assertEquals(4, MouseScheme.dolly(-4, false), "pushing the mouse up comes closer");
        assertEquals(-4, MouseScheme.dolly(-4, true));
    }
    @Test
    void axiomUsesRightForToolsAndDistinguishesMiddleClickFromDrag() {
        assertEquals(ViewportBindings.Action.USE, ViewportBindings.drag("axiom", null, 1));
        assertEquals(LOOK, MouseScheme.drag("axiom", 0, false, false, false, false));
        assertEquals(ViewportBindings.Action.PAN, ViewportBindings.drag("axiom", null, 2));
        assertEquals(2, ViewportBindings.get("axiom", null, ViewportBindings.Action.PICK));
    }

    @Test
    void mouseOverridesAreIndependentAndReserveToolGestures() {
        int chord = ViewportBindings.chord(0, true, true, false);
        int[] custom = ViewportBindings.bind("axiom", null, ViewportBindings.Action.PAN, chord);
        assertEquals(ViewportBindings.Action.PAN, ViewportBindings.drag("axiom", custom, chord));
        assertEquals(ViewportBindings.Action.USE, ViewportBindings.drag("axiom", custom, 1));
        assertFalse(ViewportBindings.available("axiom", custom, ViewportBindings.Action.USE, chord));
        assertTrue(ViewportBindings.available("axiom", custom, ViewportBindings.Action.PICK, chord));
        assertEquals(2, ViewportBindings.get("axiom", null, ViewportBindings.Action.PAN));
        int[] pick = ViewportBindings.bind("axiom", null, ViewportBindings.Action.PICK, 5);
        assertNull(ViewportBindings.drag("axiom", pick, 5), "a modified pick must not also apply the tool");
    }

    @Test
    void brushWheelActionsUnifyModifiersAndPreserveLegacySevenElementBindings() {
        for (String scheme : MouseScheme.SCHEMES) {
            assertEquals(11, ViewportBindings.get(scheme, null, ViewportBindings.Action.BRUSH_RADIUS));
            assertEquals(7, ViewportBindings.get(scheme, null, ViewportBindings.Action.BRUSH_STRENGTH));
        }

        int ctrlAltWheel = ViewportBindings.chord(3, false, true, true);
        int shiftAltWheel = ViewportBindings.chord(3, true, false, true);
        int[] legacy = {1, 2, 0, 16, 2, 17, 19};
        int[] updated = ViewportBindings.bind("axiom", legacy, ViewportBindings.Action.BRUSH_RADIUS, ctrlAltWheel);
        assertEquals(ctrlAltWheel, ViewportBindings.get("axiom", updated, ViewportBindings.Action.BRUSH_RADIUS));
        assertEquals(7, ViewportBindings.get("axiom", updated, ViewportBindings.Action.BRUSH_STRENGTH));

        updated = ViewportBindings.bind("axiom", updated, ViewportBindings.Action.BRUSH_STRENGTH, shiftAltWheel);
        assertEquals(shiftAltWheel, ViewportBindings.get("axiom", updated, ViewportBindings.Action.BRUSH_STRENGTH));
        assertFalse(ViewportBindings.available("axiom", updated, ViewportBindings.Action.ZOOM, ctrlAltWheel));
        assertNull(ViewportBindings.drag("axiom", updated, ctrlAltWheel));
    }
}
