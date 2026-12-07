package dev.buildpali.core.platform.fabric.v1_21_1.command.categories.clip;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Verifies {@code /bp clip flip me} and omitted-direction resolution against player pitch and yaw facing.
 */
class ClipboardFlipDirectionTest {

    @Test
    void resolvesMeAndBlankUsingPitchThenHorizontalFacing() {
        assertEquals("up", BasicClipboardActionHandler.resolveFlipDirection("me", "north", -60.0f));
        assertEquals("down", BasicClipboardActionHandler.resolveFlipDirection("me", "south", 45.0f));
        assertEquals("north", BasicClipboardActionHandler.resolveFlipDirection("me", "north", 0.0f));
        assertEquals("west", BasicClipboardActionHandler.resolveFlipDirection("", "west", 10.0f));
        assertEquals("south", BasicClipboardActionHandler.resolveFlipDirection(null, "south", -10.0f));
    }

    @Test
    void preservesExplicitDirectionsRegardlessOfFacing() {
        assertEquals("up", BasicClipboardActionHandler.resolveFlipDirection("up", "north", 80.0f));
        assertEquals("east", BasicClipboardActionHandler.resolveFlipDirection("east", "north", -80.0f));
        assertEquals("z", BasicClipboardActionHandler.resolveFlipDirection("z", "west", 0.0f));
    }
}
