package dev.buildpali.gui;

import dev.buildpali.gui.fabric.GuiEventHandler;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.CapabilityState;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.FirstPersonToolMode;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.BuildPaliKeybindingManager;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.lwjgl.glfw.GLFW;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Checks builder mode: tool cycling, flight speed limits, capability tags, and shortcuts that avoid vanilla keys.
 */
class FirstPersonBuilderModeTest {

    @BeforeEach
    @AfterEach
    void resetState() {
        FirstPersonToolMode.resetForTests();
        CapabilityState.noClip = false;
        CapabilityState.infiniteReach = false;
        CapabilityState.angelPlacement = false;
        CapabilityState.fastPlace = false;
        CapabilityState.bulldozer = false;
        CapabilityState.replaceMode = false;
        CapabilityState.forcePlace = false;
        CapabilityState.tinker = false;
        CapabilityState.noUpdates = false;
        CapabilityState.phantom = false;
    }

    @Test
    void toolModeCycleWrapsAround() {
        assertEquals(FirstPersonToolMode.Mode.NONE, FirstPersonToolMode.getActive());
        assertFalse(FirstPersonToolMode.isActionClickMode());
        assertEquals(FirstPersonToolMode.Mode.ERASE, FirstPersonToolMode.cycle(-1));
        assertTrue(FirstPersonToolMode.isActionClickMode());
        assertEquals(FirstPersonToolMode.Mode.NONE, FirstPersonToolMode.cycle(1));
        assertEquals(FirstPersonToolMode.Mode.GRAB, FirstPersonToolMode.cycle(2));
        assertTrue(FirstPersonToolMode.isActionClickMode());
        FirstPersonToolMode.resetForTests();
    }

    @Test
    void flightSpeedClampsToBounds() {
        FirstPersonToolMode.setFlightSpeedMultiplier(0.1f);
        assertEquals(FirstPersonToolMode.MIN_FLIGHT_SPEED, FirstPersonToolMode.getFlightSpeedMultiplier(), 0.001f);

        FirstPersonToolMode.setFlightSpeedMultiplier(99.0f);
        assertEquals(FirstPersonToolMode.MAX_FLIGHT_SPEED, FirstPersonToolMode.getFlightSpeedMultiplier(), 0.001f);

        FirstPersonToolMode.setFlightSpeedMultiplier(2.0f);
        FirstPersonToolMode.adjustFlightSpeed(0.5f);
        assertEquals(2.5f, FirstPersonToolMode.getFlightSpeedMultiplier(), 0.001f);
    }

    @Test
    void activeCapabilityTagsIncludeFlagsAndSymmetry() {
        assertTrue(FirstPersonToolMode.getActiveCapabilityTags(false, false, false).isEmpty());

        CapabilityState.noClip = true;
        CapabilityState.angelPlacement = true;
        CapabilityState.forcePlace = true;

        List<String> tags = FirstPersonToolMode.getActiveCapabilityTags(true, false, true);
        assertEquals(List.of("NoClip", "Angel", "Force", "Sym:XZ"), tags);
    }

    @Test
    void guiEventHandlerAvoidsVanillaKeyConflicts() throws Exception {
        assertEquals("key.categories.buildpali", GuiEventHandler.KEY_CATEGORY);
        Path handler = Path.of("src/client/java/dev/buildpali/gui/fabric/GuiEventHandler.java");
        String src = Files.readString(handler);
        assertFalse(src.contains("GLFW.GLFW_KEY_E"), "Eyedropper must not conflict with vanilla Inventory E");
        assertTrue(src.contains("key.buildpali.builder_context"), "Builder context menu must be a rebindable KeyBinding");
        assertTrue(src.contains("GLFW.GLFW_KEY_GRAVE_ACCENT"), "Builder context menu must default to Grave Accent (~) to avoid Axiom Left Alt conflict");
        assertFalse(src.contains("addSelectionBinding = KeyBindingHelper.registerKeyBinding"),
                "Ctrl+A must not register bare GLFW_KEY_A KeyBinding");
    }

    @Test
    void allInGameAndEditorShortcutsAreRebindableWithoutConflicts() {
        BuildPaliKeybindingManager km = BuildPaliKeybindingManager.get();
        assertFalse(km.hasAnyConflict(), "Default BuildPaliKeybindingManager entries must not conflict");
        assertNotNull(km.getEntry("add_selection"));
        assertNotNull(km.getEntry("camera_teleport"));
        assertNotNull(km.getEntry("camera_return"));
        assertNotNull(km.getEntry("gizmo_grab"));
        assertNotNull(km.getEntry("gizmo_extrude"));
        assertNotNull(km.getEntry("grid_snap"));
        assertNotNull(km.getEntry("focus_next_zone"));

        assertTrue(km.matches("gizmo_grab", GLFW.GLFW_KEY_G, 0));
        km.rebind("gizmo_grab", true, false, false, GLFW.GLFW_KEY_H);
        assertFalse(km.matches("gizmo_grab", GLFW.GLFW_KEY_G, 0));
        assertTrue(km.matches("gizmo_grab", GLFW.GLFW_KEY_H, GLFW.GLFW_MOD_CONTROL));
        km.rebind("gizmo_grab", false, false, false, GLFW.GLFW_KEY_G);
    }
}
