package dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.cases.ui;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.cases.core.SelectionCases;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.cases.tools.ToolSweepCases;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.EditorInteractionTestHarness;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.HarnessWorld;

import dev.buildpali.gui.integration.GuiEditorPackets;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.camera.EditorCameraManager;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.camera.PrecisionZoom;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.gizmo.GizmoLayout;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.gizmo.SelectionGrabHandler;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.BuildPaliEditorScreen;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.EditorScreenId;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.EditorUiSurface;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.dock.PanelZone;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.CapabilityState;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.EditorState;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import org.lwjgl.glfw.GLFW;

import java.util.List;

import static dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.EditorInteractionTestHarness.*;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.HarnessWorld.*;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.cases.ui.MouseCases.*;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.cases.tools.ToolSweepCases.*;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.input.HeldKeys;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.input.ViewportRaycastManager;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.render.GhostBlockRenderer;
import java.util.Locale;
import net.minecraft.client.Keyboard;

/**
 * The editor's keys, pressed and released through Minecraft's own keyboard handler (key events, as the keyboard sends
 * them), each checked for what it should do: undo and redo put the blocks back and forth, copy / cut / paste move them,
 * R turns the clipboard, Ctrl+F on an arrow flips the selection's blocks, Alt+A deselects, N switches no-clip, "." frames
 * the selection, C held zooms and let go unzooms, Ctrl+P opens the palette and Esc shuts it, F1 the key sheet,
 * F4 the free camera (W flies it forward, Backspace brings it back), G grabs the selection and Enter drops it moved,
 * Ctrl+G and Ctrl+O cycle grid snap and the overlap rule, V opens the radial menu.
 */
public final class KeyCases {

    private KeyCases() {}

    public static final int CTRL = GLFW.GLFW_MOD_CONTROL, SHIFT = GLFW.GLFW_MOD_SHIFT, ALT = GLFW.GLFW_MOD_ALT;

    /** A key event through the game's keyboard handler. */
    public static void keyEvent(int key, int action, int mods) {
        try {
            var m = Keyboard.class.getDeclaredMethod("onKey", long.class, int.class, int.class, int.class, int.class);
            m.setAccessible(true);
            int scancode = GLFW.glfwGetKeyScancode(key);
            SelectionCases.injectInput(() -> m.invoke(MC.keyboard, MC.getWindow().getHandle(), key, Math.max(0, scancode), action, mods));
        } catch (ReflectiveOperationException e) {
            throw new RuntimeException(e);
        }
    }

    /** A key pressed and let go (with its modifier keys held round it, as fingers do). */
    public static void key(int key, int mods) {
        step(2, () -> {
            if ((mods & CTRL) != 0) keyEvent(GLFW.GLFW_KEY_LEFT_CONTROL, GLFW.GLFW_PRESS, 0);
            if ((mods & SHIFT) != 0) keyEvent(GLFW.GLFW_KEY_LEFT_SHIFT, GLFW.GLFW_PRESS, (mods & CTRL));
            if ((mods & ALT) != 0) keyEvent(GLFW.GLFW_KEY_LEFT_ALT, GLFW.GLFW_PRESS, mods & (CTRL | SHIFT));
            keyEvent(key, GLFW.GLFW_PRESS, mods);
        });
        step(3, () -> {
            keyEvent(key, GLFW.GLFW_RELEASE, mods);
            if ((mods & ALT) != 0) keyEvent(GLFW.GLFW_KEY_LEFT_ALT, GLFW.GLFW_RELEASE, mods & (CTRL | SHIFT));
            if ((mods & SHIFT) != 0) keyEvent(GLFW.GLFW_KEY_LEFT_SHIFT, GLFW.GLFW_RELEASE, mods & CTRL);
            if ((mods & CTRL) != 0) keyEvent(GLFW.GLFW_KEY_LEFT_CONTROL, GLFW.GLFW_RELEASE, 0);
        });
    }

    public static void note(String s) {
        seen.append(' ').append(s);
        // where the player is at each note (a failure line's), and the sneak key's state
        keyDiag += String.format(Locale.ROOT, " [%s y %.1f sneak %s]", s.split(" ")[0], MC.player.getY() - regionMin(C).getY(),
            MC.options.sneakKey.isPressed());
    }

    public static boolean gold(int x, int y, int z) {
        return isBlock(regionMin(C).add(x, y, z), "minecraft:gold_block");
    }

    private static int goldCount() {
        int n = 0;
        for (int x = 0; x < REGION; x++) for (int y = 0; y <= 10; y++) for (int z = 0; z < REGION; z++) if (gold(x, y, z)) n++;
        return n;
    }

    public static EditorUiSurface editor() {
        return MC.currentScreen instanceof EditorUiSurface s ? s : null;
    }

    private static PanelZone focusZone() {
        return MC.currentScreen instanceof BuildPaliEditorScreen s ? s.focusManager().getActiveZone() : null;
    }

    public static void add(List<Case> CASES) {
        // Ctrl+Z, Ctrl+Y, Ctrl+Shift+Z: the gold goes, comes back, goes, comes back
        // (an undo takes a few ticks, so each step waits for it, two seconds at most)
        keyCase(CASES, "row.keys.undo_redo", () -> set(C, 5, 2, 9, 5, 2, 9, "gold_block"), 1, () -> {
            step(10, () -> note("set " + gold(5, 2, 9)));
            key(GLFW.GLFW_KEY_Z, CTRL);
            stepUntil(3, 40, () -> !gold(5, 2, 9));
            step(15, () -> note("ctrlZ " + gold(5, 2, 9)));
            key(GLFW.GLFW_KEY_Y, CTRL);
            stepUntil(3, 40, () -> gold(5, 2, 9));
            step(15, () -> note("ctrlY " + gold(5, 2, 9)));
            key(GLFW.GLFW_KEY_Z, CTRL);
            stepUntil(3, 40, () -> !gold(5, 2, 9));
            step(15, () -> note("ctrlZ " + gold(5, 2, 9)));
            key(GLFW.GLFW_KEY_Z, CTRL | SHIFT);
            stepUntil(3, 40, () -> gold(5, 2, 9));
            step(15, () -> note("ctrlShiftZ " + gold(5, 2, 9)));
        }, "set true ctrlZ false ctrlY true ctrlZ false ctrlShiftZ true");

        // Ctrl+C a 3-long gold line: the clipboard is 3x1x1; R turns it 1x1x3, Shift+R back; Ctrl+X empties the cells;
        // Ctrl+V with the cursor on the floor shows the preview only, twice as well; a click puts 3 gold blocks there
        keyCase(CASES, "row.keys.copy_rotate_cut_paste", () -> {
            set(C, 2, 2, 9, 4, 2, 9, "gold_block");
            BlockPos r = regionMin(C);
            GuiEditorPackets.selectPos(1, r.add(2, 2, 9));
            GuiEditorPackets.selectPos(2, r.add(4, 2, 9));
        }, 1, () -> {
            step(10, () -> { });
            key(GLFW.GLFW_KEY_C, CTRL);
            step(15, () -> note("copied " + dims()));
            key(GLFW.GLFW_KEY_R, 0);
            step(15, () -> note("R " + dims()));
            key(GLFW.GLFW_KEY_R, SHIFT);
            step(15, () -> note("shiftR " + dims()));
            key(GLFW.GLFW_KEY_X, CTRL);
            step(15, () -> note("cut " + (!gold(2, 2, 9) && !gold(3, 2, 9) && !gold(4, 2, 9))));
            step(3, () -> pasteDiag = "cursorAt " + cursorAt(floorTop(C, 7, 3)));
            step(6, () -> {
                // where the preview says it goes (for a failure line; not in the notes compared)
                var a = GhostBlockRenderer.pasteAnchor();
                var h = ViewportRaycastManager.getCurrentHit();
                Vec3d cam = MC.gameRenderer.getCamera().getPos().subtract(Vec3d.of(regionMin(C)));
                double[] g = SelectionCases.onScreen(floorTop(C, 7, 3).subtract(MC.gameRenderer.getCamera().getPos()));
                var ray = ViewportRaycastManager.effectiveRay();
                pasteDiag += String.format(Locale.ROOT, " cam %.1f,%.1f,%.1f yaw %.1f pitch %.1f gui %.0f,%.0f ray %s screen %s",
                    cam.x, cam.y, cam.z, MC.gameRenderer.getCamera().getYaw(), MC.gameRenderer.getCamera().getPitch(), g[0], g[1],
                    ray == null ? "null" : String.format(Locale.ROOT, "%.2f,%.2f,%.2f", ray[1].x, ray[1].y, ray[1].z),
                    MC.currentScreen == null ? "none" : MC.currentScreen.getClass().getSimpleName());
                pasteDiag += String.format(Locale.ROOT, " mouse %.0f,%.0f inView %s hit %s", MC.mouse.getX(), MC.mouse.getY(),
                    ViewportRaycastManager.isCursorInViewport(),
                    h == null ? "null" : h.getType() + " " + h.getBlockPos().subtract(regionMin(C)).toShortString());
                pasteDiag += " preview " + EditorState.get().clipboardPreviewActive + " anchor "
                    + (a == null ? "null" : a.subtract(regionMin(C)).toShortString());
            });
            key(GLFW.GLFW_KEY_V, CTRL);
            step(20, () -> note("V " + EditorState.get().activeTool + " " + goldCount()));
            key(GLFW.GLFW_KEY_V, CTRL);
            step(20, () -> note("V " + EditorState.get().activeTool + " " + goldCount()));
            MouseCases.click(tool(), floorTop(C, 7, 3));
            step(20, () -> note("click " + goldCount()));
        }, "copied 3x1x1 R 1x1x3 shiftR 3x1x1 cut true V paste_place 0 V paste_place 0 click 3");

        // Ctrl+F with the cursor on the +X arrow: the selection's blocks flip along X (gold west end, dirt east end swap)
        keyCase(CASES, "row.keys.ctrl_f_flips_on_arrow", () -> {
            set(C, 3, 2, 8, 3, 3, 9, "gold_block");
            set(C, 5, 2, 8, 5, 3, 9, "dirt");
            BlockPos r = regionMin(C);
            GuiEditorPackets.selectPos(1, r.add(3, 2, 8));
            GuiEditorPackets.selectPos(2, r.add(5, 3, 9));
        }, 2, () -> {
            step(10, () -> { });
            step(3, () -> {
                GizmoLayout l = layout();
                int side = l.arrowSide(0, MC.gameRenderer.getCamera().getPos());
                cursorAt(v(l.arrowPoint(0, side, (l.arrowStart() + l.arrowShaftEnd()) / 2)));
            });
            step(4, () -> note("on handle " + SelectionGrabHandler.onHandle()));
            key(GLFW.GLFW_KEY_F, CTRL);
            step(20, () -> note("flipped " + (gold(5, 2, 8) && isBlock(regionMin(C).add(3, 2, 8), "minecraft:dirt"))));
        }, "on handle true flipped true");

        // Alt+A: the selection is gone
        keyCase(CASES, "row.keys.alt_a_deselects", () -> {
            BlockPos r = regionMin(C);
            GuiEditorPackets.selectPos(1, r.add(2, 1, 2));
            GuiEditorPackets.selectPos(2, r.add(5, 1, 5));
        }, 0, () -> {
            step(10, () -> note("selected " + EditorState.get().hasSelection));
            key(GLFW.GLFW_KEY_A, ALT);
            step(15, () -> note("after " + EditorState.get().hasSelection));
        }, "selected true after false");

        // ".": the free camera frames the selection: it looks at the box's centre from far enough to hold it
        keyCase(CASES, "row.keys.period_frames_selection", () -> {
            BlockPos r = regionMin(C);
            GuiEditorPackets.selectPos(1, r.add(2, 1, 2));
            GuiEditorPackets.selectPos(2, r.add(9, 4, 9));
        }, 0, () -> {
            step(10, () -> { });
            key(GLFW.GLFW_KEY_PERIOD, 0);
            step(5, () -> {
                BlockPos r = regionMin(C);
                Vec3d centre = new Vec3d(r.getX() + 6, r.getY() + 3, r.getZ() + 6);
                Vec3d cam = EditorCameraManager.getPos();
                float yaw = (float) Math.toRadians(EditorCameraManager.getYaw(1f)), pitch = (float) Math.toRadians(EditorCameraManager.getPitch(1f));
                Vec3d look = new Vec3d(-Math.sin(yaw) * Math.cos(pitch), -Math.sin(pitch), Math.cos(yaw) * Math.cos(pitch));
                double dot = cam == null ? 0 : centre.subtract(cam).normalize().dotProduct(look);
                double dist = cam == null ? 0 : cam.distanceTo(centre);
                note("camera " + EditorCameraManager.isActive() + " aimed " + (dot > 0.999) + " clear " + (dist > 8));
                EditorCameraManager.disable(MC, true);
            });
        }, "camera true aimed true clear true");

        // C held: the precision zoom is on; let go: off
        keyCase(CASES, "row.keys.c_hold_zooms", () -> { }, 0, () -> {
            step(5, () -> { });
            step(10, () -> keyEvent(GLFW.GLFW_KEY_C, GLFW.GLFW_PRESS, 0));
            step(2, () -> note("held " + PrecisionZoom.isZooming()));
            step(10, () -> keyEvent(GLFW.GLFW_KEY_C, GLFW.GLFW_RELEASE, 0));
            // the view widens back over some ticks (steps are frames, many to a tick): up to ~300 frames
            stepUntil(10, 30, () -> !PrecisionZoom.isZooming());
            step(1, () -> note("let go " + !PrecisionZoom.isZooming()));
        }, "held true let go true");

        // Ctrl+P opens the palette, Esc shuts it
        keyCase(CASES, "row.keys.palette_open_close", () -> { }, 0, () -> {
            step(5, () -> { });
            key(GLFW.GLFW_KEY_P, CTRL);
            step(4, () -> note("ctrlP " + (editor() != null && editor().isScreenOpen(EditorScreenId.COMMAND_PALETTE.id))));
            key(GLFW.GLFW_KEY_ESCAPE, 0);
            step(4, () -> note("esc " + (editor() != null && !editor().isScreenOpen(EditorScreenId.COMMAND_PALETTE.id))));
        }, "ctrlP true esc true");

        // F1: the key sheet opens; F1 again: shut
        keyCase(CASES, "row.keys.f1_key_sheet", () -> { }, 0, () -> {
            step(5, () -> { });
            key(GLFW.GLFW_KEY_F1, 0);
            step(4, () -> note("open " + (editor() != null && editor().isScreenOpen(EditorScreenId.KEYBIND_SHEET.id))));
            key(GLFW.GLFW_KEY_F1, 0);
            step(4, () -> note("shut " + (editor() != null && !editor().isScreenOpen(EditorScreenId.KEYBIND_SHEET.id))));
        }, "open true shut true");

        // GS-KEYMAP-14 & GS-KEY-04: F6/Shift+F6 & Ctrl+0..3 cycle/jump zones; during text input, Ctrl+P/F1/F6 work while G does not grab
        keyCase(CASES, "row.keys.text_input_and_focus_zones", () -> {
            set(C, 4, 2, 9, 4, 2, 9, "gold_block");
            BlockPos r = regionMin(C);
            GuiEditorPackets.selectPos(1, r.add(4, 2, 9));
            GuiEditorPackets.selectPos(2, r.add(4, 2, 9));
        }, 1, () -> {
            step(5, () -> {
                if (MC.currentScreen instanceof BuildPaliEditorScreen s) {
                    s.focusManager().setActiveZone(PanelZone.VIEWPORT);
                }
            });
            key(GLFW.GLFW_KEY_F6, 0);
            step(4, () -> note("f6=" + focusZone()));
            key(GLFW.GLFW_KEY_F6, SHIFT);
            step(4, () -> note("sf6=" + focusZone()));
            key(GLFW.GLFW_KEY_0, CTRL);
            step(2, () -> note("z0=" + focusZone()));
            key(GLFW.GLFW_KEY_1, CTRL);
            step(2, () -> note("z1=" + focusZone()));
            key(GLFW.GLFW_KEY_2, CTRL);
            step(2, () -> note("z2=" + focusZone()));
            key(GLFW.GLFW_KEY_3, CTRL);
            step(2, () -> note("z3=" + focusZone()));
            key(GLFW.GLFW_KEY_P, CTRL);
            step(8, () -> note("pOpen=" + (editor() != null && editor().isScreenOpen(EditorScreenId.COMMAND_PALETTE.id))));
            key(GLFW.GLFW_KEY_G, 0);
            step(4, () -> note("gGrab=" + SelectionGrabHandler.isGrabbing()));
            key(GLFW.GLFW_KEY_F6, 0);
            step(4, () -> note("tf6=" + focusZone()));
            key(GLFW.GLFW_KEY_F1, 0);
            step(4, () -> note("f1Open=" + (editor() != null && editor().isScreenOpen(EditorScreenId.KEYBIND_SHEET.id))));
            key(GLFW.GLFW_KEY_F1, 0);
            step(4, () -> note("f1Shut=" + (editor() != null && !editor().isScreenOpen(EditorScreenId.KEYBIND_SHEET.id))));
            key(GLFW.GLFW_KEY_P, CTRL);
            step(4, () -> {
                note("pShut=" + (editor() != null && !editor().isScreenOpen(EditorScreenId.COMMAND_PALETTE.id)));
                if (MC.currentScreen instanceof BuildPaliEditorScreen s) {
                    s.focusManager().setActiveZone(PanelZone.VIEWPORT);
                }
            });
        }, "f6=RIGHT_DOCK sf6=VIEWPORT z0=HEADER_BAR z1=LEFT_DOCK z2=VIEWPORT z3=RIGHT_DOCK pOpen=true gGrab=false tf6=HEADER_BAR f1Open=true f1Shut=true pShut=true");

        // F4: the free camera; W held flies it forward along its look; Backspace brings it back to the player; F4: off
        keyCase(CASES, "row.keys.f4_camera_flight", () -> setSpeed(1.0), 0, () -> {
            step(5, () -> { });
            key(GLFW.GLFW_KEY_F4, 0);
            step(4, () -> {
                note("on " + EditorCameraManager.isActive());
                camAt = EditorCameraManager.getPos();
            });
            step(1, () -> {
                EditorCameraManager.setFlightSpeed(1.0f);
                keyEvent(GLFW.GLFW_KEY_W, GLFW.GLFW_PRESS, 0);
                flyNanos = System.nanoTime();
            });
            ToolSweepCases.waitMs(300);   // 0.3 s at 15 blocks a second: about 4.5 along its look
            step(1, () -> {
                keyEvent(GLFW.GLFW_KEY_W, GLFW.GLFW_RELEASE, 0);
                flyNanos = System.nanoTime() - flyNanos;
                Vec3d now = EditorCameraManager.getPos();
                float yaw = (float) Math.toRadians(EditorCameraManager.getYaw(1f));
                Vec3d fwd = new Vec3d(-Math.sin(yaw), 0, Math.cos(yaw));
                Vec3d moved = now.subtract(camAt);
                double want = 15 * flyNanos / 1e9;
                flyDiag = String.format(Locale.ROOT, " flew %.2f in %.2f s (want %.2f)", moved.length(), flyNanos / 1e9, want);
                note("flew " + (moved.length() > want * 0.6 && moved.length() < want * 1.4 && moved.dotProduct(fwd) > 0));
            });
            key(GLFW.GLFW_KEY_BACKSPACE, 0);
            step(4, () -> note("back " + (EditorCameraManager.getPos().distanceTo(MC.player.getEyePos()) < 1.5)));
            key(GLFW.GLFW_KEY_F4, 0);
            step(4, () -> note("off " + !EditorCameraManager.isActive()));
        }, "on true flew true back true off true");

        // G grabs the selection (no tool: its blocks), X keeps it on X, the cursor moved east, Enter drops it there
        keyCase(CASES, "row.keys.g_grab_x_enter", () -> {
            set(C, 3, 2, 8, 4, 3, 9, "gold_block");
            BlockPos r = regionMin(C);
            GuiEditorPackets.selectPos(1, r.add(3, 2, 8));
            GuiEditorPackets.selectPos(2, r.add(4, 3, 9));
        }, 2, () -> {
            step(10, () -> { });
            step(3, () -> cursorAt(floorTop(C, 4, 9)));
            step(4, () -> { });
            key(GLFW.GLFW_KEY_G, 0);
            step(3, () -> note("grab " + SelectionGrabHandler.isGrabbing()));
            key(GLFW.GLFW_KEY_X, 0);
            for (int i = 1; i <= 4; i++) {
                final int k = i;
                step(3, () -> {
                    GizmoLayout l = layout();
                    cursorAt(new Vec3d(l.center[0] + k, l.center[1], l.center[2]));
                });
            }
            key(GLFW.GLFW_KEY_ENTER, 0);
            step(20, () -> note("moved " + (gold(7, 2, 8) || gold(6, 2, 8) || gold(8, 2, 8)) + " left " + !gold(3, 2, 8)));
        }, "grab true moved true left true");

        // Ctrl+G cycles the grid snap (1 -> 2 -> 4 -> 0.5 -> 1); Ctrl+O the overlap rule, back to where it began after 3
        keyCase(CASES, "row.keys.ctrl_g_ctrl_o_cycle", () -> {
            EditorState.get().selectedGridSnap = 0;
        }, 0, () -> {
            step(4, () -> overlapWas = EditorState.get().overlapResolutionPolicy);
            for (int i = 0; i < 4; i++) {
                key(GLFW.GLFW_KEY_G, CTRL);
                step(2, () -> note("snap" + EditorState.get().selectedGridSnap));
            }
            for (int i = 0; i < 3; i++) key(GLFW.GLFW_KEY_O, CTRL);
            step(2, () -> note("overlap back " + (EditorState.get().overlapResolutionPolicy == overlapWas)));
        }, "snap2 snap3 snap1 snap0 overlap back true");

        // Space held half a second over the viewport: the player rises at the flight's 15 blocks a second (about 7.5);
        // Shift+R: the clipboard turns and the player stays put (that Shift is a modifier, not a dive)
        keyCase(CASES, "row.keys.space_flies_shift_r_stays", () -> setSpeed(1.0), 0, () -> {
            step(3, () -> cursorAt(floorTop(C, 6, 6)));
            step(6, () -> flyFrom = MC.player.getY());
            step(1, () -> {
                keyEvent(GLFW.GLFW_KEY_SPACE, GLFW.GLFW_PRESS, 0);
                flyNanos = System.nanoTime();
            });
            ToolSweepCases.waitMs(500);
            step(1, () -> {
                keyEvent(GLFW.GLFW_KEY_SPACE, GLFW.GLFW_RELEASE, 0);
                flyNanos = System.nanoTime() - flyNanos;
            });
            step(4, () -> {
                double up = MC.player.getY() - flyFrom, want = 15 * flyNanos / 1e9;   // speed 1: 15 blocks a second
                flyDiag = String.format(Locale.ROOT, " rose %.2f in %.2f s (want %.2f)", up, flyNanos / 1e9, want);
                note("rose " + (up > want * 0.6 && up < want * 1.4));
                flyFrom = MC.player.getY();
            });
            key(GLFW.GLFW_KEY_R, SHIFT);
            step(6, () -> {
                double moved = Math.abs(MC.player.getY() - flyFrom);
                flyDiag += String.format(Locale.ROOT, " shiftR moved %.2f", moved);
                note("shiftR stays " + (moved < 0.3));
            });
        }, "rose true shiftR stays true");
    }

    public static Vec3d camAt;
    public static double flyFrom;
    public static long flyNanos;

    /** The flight speed setting (the player's and the free camera's). */
    public static void setSpeed(double s) {
        EditorState.get().flightSpeed = s;
        EditorCameraManager.setFlightSpeed((float) s);
    }
    public static String flyDiag = "";
    public static String pasteDiag = "", keyDiag = "";
    public static EditorState.OverlapResolutionPolicy overlapWas;

    public static String dims() {
        EditorState st = EditorState.get();
        return st.clipboardW + "x" + st.clipboardH + "x" + st.clipboardD;
    }

    /**
     * A key case in region C: the terrain, {@code prep}'s own edits ({@code prepEdits}), the script of keys, and the
     * notes it must leave, word for word.
     */
    public static void keyCase(List<Case> CASES, String name, Runnable prep, int prepEdits, Runnable script, String want) {
        CASES.add(new Case(name, C,
            () -> {
                terrain(C, "flat");
                prep.run();
                stage(C);
            },
            () -> {
                begin();
                step(20, () -> { });
                step(10, () -> {
                    aimAtViewport();
                    keyDiag = String.format(Locale.ROOT, " | player y %.1f fly %s", MC.player.getY() - regionMin(C).getY(),
                        MC.player.getAbilities().flying);
                });
                script.run();
                step(4, () -> {
                    keyDiag += String.format(Locale.ROOT, " -> y %.1f fly %s held %s", MC.player.getY() - regionMin(C).getY(),
                        MC.player.getAbilities().flying, HeldKeys.debug());
                    EditorState.get().deactivateActiveTool();
                    if (SelectionGrabHandler.isGrabbing()) SelectionGrabHandler.cancelGrab();
                });
            },
            () -> { }, MouseCases::run,
            () -> {
                String got = seen.toString().trim();
                // "viewport a..b" is aimAtViewport's own note
                String keys = got.replaceAll("viewport \\d+\\.\\.\\d+ ?", "").trim();
                return (keys.equals(want) ? "PASS " : "FAIL want [" + want + "] got [") + keys + (keys.equals(want) ? keyDiag : "] "
                    + (name.contains("paste") ? pasteDiag : "") + (name.contains("fl") ? flyDiag : "") + keyDiag);
            }, 2 + prepEdits + 4));
    }
}

