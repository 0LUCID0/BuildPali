package dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.cases.ui;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.camera.ViewportBindings;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.panels.ImGuiOverlayPanels;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.KeymapPresetManager;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.cases.core.SelectionCases;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.cases.tools.ToolSweepCases;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.EditorInteractionTestHarness;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.HarnessPlayer;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.HarnessUi;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.HarnessWorld;

import dev.buildpali.gui.integration.GuiEditorPackets;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.camera.EditorCameraManager;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.gizmo.GizmoLayout;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.EditorScreenId;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.EditorUiSurface;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.EditorState;
import net.minecraft.util.math.Direction;
import net.minecraft.state.property.Properties;
import net.minecraft.block.enums.BlockHalf;
import net.minecraft.block.Blocks;
import net.minecraft.block.BlockState;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.List;

import static dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.EditorInteractionTestHarness.*;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.HarnessPlayer.*;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.HarnessUi.*;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.HarnessWorld.*;
import dev.buildpali.gui.integration.SelectionCommandHelper;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.camera.CameraOffsetHelper;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.gizmo.SelectionGrabDragController;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.gizmo.SelectionGrabHandler;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.input.ViewportRaycastManager;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.CurrentMaterial;
import java.util.Locale;
import java.util.function.BooleanSupplier;
import net.minecraft.client.Mouse;

/**
 * Editor harness cases driven by real mouse events: box selection, gizmo faces, arrows and rings, brush strokes, shape clicks.
 * <p>Parts: box select and second box · face resize and extrude, undo restoring the selection · arrow moves and ring
 * turns · handle menu and no-op click · brush stroke, eyedropper with click replace, and shape click
 * <p>Editor harness cases done with the mouse alone, the way a player does them: the cursor moved and the buttons pressed
 * and released through Minecraft's own mouse handler (window events, not calls into our handlers or a synthetic ray), at
 * screen points worked out from the last frame's projection. Selecting with the box tool (a first and a second box),
 * the gizmo's faces, arrows and rings dragged, its menu, a click that should change nothing, a brush stroke and a shape
 * click.
 */
public final class MouseCases {

    private MouseCases() {}

    // ── a script of mouse steps, one every few frames ──

    /** One step: what it does, then how many world frames to let pass before the next (the ray is per frame). */
    /** One step: what it does, then how many world frames to let pass before the next (the ray is per frame). */
    public record Step(Runnable run, int frames, BooleanSupplier until, int tries) {
        Step(Runnable run, int frames) {
            this(run, frames, null, 0);
        }
    }

    /** How often the step waiting on its condition has run. */
    public static int untilTries;

    public static final List<Step> script = new ArrayList<>();
    /** Frames are counted as at 60 a second: at 380 a second, 8 frames were over before the server's next tick. */
    private static final long FRAME_NANOS = 1_000_000_000L / 60;
    private static long stepDue;
    public static int stepIndex, stepAt;
    /** What the steps saw, in order. */
    public static final StringBuilder seen = new StringBuilder();

    public static void begin() {
        script.clear();
        stepIndex = 0;
        stepAt = 0;
        stepDue = System.nanoTime();
        seen.setLength(0);
    }

    /** A step run every {@code frames} frames until {@code done} says so (at most {@code tries} times), then on. */
    public static void stepUntil(int frames, int tries, BooleanSupplier done) {
        script.add(new Step(() -> { }, frames, done, tries));
    }

    public static void step(int frames, Runnable run) {
        script.add(new Step(run, frames));
    }

    /** Runs the script; true once it has run through. */
    public static boolean run() {
        boolean due = worldFrames >= stepAt && System.nanoTime() - stepDue >= 0;
        if (stepIndex >= script.size()) return due;
        if (!due) return false;
        Step s = script.get(stepIndex++);
        try {
            s.run().run();
            if (s.until() != null) {
                if (!s.until().getAsBoolean() && ++untilTries < s.tries()) stepIndex--;   // again, later
                else untilTries = 0;
            }
        } catch (Throwable t) {
            seen.append(" step ").append(stepIndex).append(" threw ").append(t);
            caseError("step " + stepIndex, t);
            stepIndex = script.size();
        }
        stepAt = worldFrames + s.frames();
        stepDue = System.nanoTime() + s.frames() * FRAME_NANOS;
        return false;
    }

    // ── the mouse ──

    /** The cursor over {@code world} on screen, by a real cursor event. False when the point is behind the camera. */
    public static boolean cursorAt(Vec3d world) {
        Vec3d cam = MC.gameRenderer.getCamera().getPos();
        double[] gui = SelectionCases.onScreen(world.subtract(cam));
        if (Double.isNaN(gui[0]) || Double.isNaN(gui[1])) return false;
        double s = (double) MC.getWindow().getWidth() / MC.getWindow().getScaledWidth();
        SelectionCases.moveCursor(gui[0] * s, gui[1] * s);
        return true;
    }

    /** A button pressed or released, by a real mouse event (Minecraft's own handler sends it to the screen). */
    public static void button(int button, boolean press) {
        try {
            var m = Mouse.class.getDeclaredMethod("onMouseButton", long.class, int.class, int.class, int.class);
            m.setAccessible(true);
            SelectionCases.injectInput(() -> m.invoke(MC.mouse, MC.getWindow().getHandle(), button, press ? GLFW.GLFW_PRESS : GLFW.GLFW_RELEASE, 0));
        } catch (ReflectiveOperationException e) {
            throw new RuntimeException(e);
        }
    }

    /** The button the tool in hand is on, in the control scheme chosen. */
    public static int tool() {
        EditorState st = EditorState.get();
        return ViewportBindings.get(st.controlScheme, st.viewportBindings, ViewportBindings.Action.USE) & 3;
    }

    /** A press at {@code from}, the cursor moved there to {@code to} in {@code moves} steps, a release: a drag. */
    public static void drag(int button, Vec3d from, Vec3d to, int moves) {
        step(3, () -> cursorAt(from));
        step(2, () -> button(button, true));
        for (int i = 1; i <= moves; i++) {
            double t = (double) i / moves;
            Vec3d p = from.add(to.subtract(from).multiply(t));
            step(2, () -> cursorAt(p));
        }
        step(4, () -> button(button, false));
    }

    /** A press and release at one point (a click). */
    public static void click(int button, Vec3d at) {
        step(3, () -> cursorAt(at));
        step(2, () -> button(button, true));
        step(4, () -> button(button, false));
    }

    // ── the scene ──

    /**
     * A 12x12 stone floor (the region's width) one above the region's bottom; the player flying at {@code standOff} from the region's
     * centre above the floor, looking at it; no tool, no builder mode; the editor camera off (the view is the
     * player's).
     */
    public static void scene(int idx, Vec3d standOff) {
        BlockPos r = regionMin(idx);
        GuiEditorPackets.selectPos(1, r.add(0, 1, 0));
        GuiEditorPackets.selectPos(2, r.add(REGION - 1, 1, REGION - 1));
        GuiEditorPackets.op("set", "stone");
        if (EditorCameraManager.isActive()) EditorCameraManager.disable(MC, true);
        EditorState st = EditorState.get();
        st.deactivateActiveTool();
        st.builderTool = "";
        // nothing an earlier case left takes the clicks: a paste preview (a loaded blueprint's) pastes on a click, a
        // window over the editor takes the mouse
        st.clearClipboard();
        if (MC.currentScreen instanceof EditorUiSurface scr) {
            scr.closeOverlay(null);
        }
        Vec3d c = center(idx), eye = c.add(standOff);
        BlockPos stand = BlockPos.ofFloored(eye.x, eye.y - 1.62, eye.z);
        double ex = stand.getX() + 0.5, ey = stand.getY() + 1.62, ez = stand.getZ() + 0.5;
        double dx = c.x - ex, dy = c.y - ey, dz = c.z - ez;
        float yaw = (float) Math.toDegrees(Math.atan2(-dx, dz));
        float pitch = (float) -Math.toDegrees(Math.atan2(dy, Math.sqrt(dx * dx + dz * dz)));
        teleportLooking(stand, yaw, pitch);
        MC.player.setYaw(yaw);
        MC.player.setPitch(pitch);
    }

    /** The middle of the floor's top. */
    public static Vec3d center(int idx) {
        BlockPos r = regionMin(idx);
        return new Vec3d(r.getX() + 6.5, r.getY() + 2.0, r.getZ() + 6.5);
    }

    /** A point just inside the top of the floor block at (x, z) of the region: the ray to it meets that block's top. */
    public static Vec3d floorTop(int idx, int x, int z) {
        BlockPos r = regionMin(idx);
        return new Vec3d(r.getX() + x + 0.5, r.getY() + 1.98, r.getZ() + z + 0.5);
    }

    public static BlockPos floorBlock(int idx, int x, int z) {
        return regionMin(idx).add(x, 1, z);
    }

    /** The selection's layout as the gizmo draws it from where the camera is now. */
    public static GizmoLayout layout() {
        EditorState st = EditorState.get();
        return GizmoLayout.of(st.selectionPos1, st.selectionPos2, MC.gameRenderer.getCamera().getPos());
    }

    public static Vec3d v(double[] p) {
        return new Vec3d(p[0], p[1], p[2]);
    }

    public static String pos(BlockPos p) {
        return p == null ? "null" : (p.getX() + "," + p.getY() + "," + p.getZ());
    }

    /** The selection's corners as min..max, relative to region {@code idx}. */
    public static String box(int idx) {
        EditorState st = EditorState.get();
        if (st.selectionPos1 == null || st.selectionPos2 == null) return "none";
        BlockPos r = regionMin(idx), a = st.selectionPos1.subtract(r), b = st.selectionPos2.subtract(r);
        return Math.min(a.getX(), b.getX()) + "," + Math.min(a.getY(), b.getY()) + "," + Math.min(a.getZ(), b.getZ()) + ".."
            + Math.max(a.getX(), b.getX()) + "," + Math.max(a.getY(), b.getY()) + "," + Math.max(a.getZ(), b.getZ());
    }

    /** The stand most cases use: up and off to the +X, -Z side, so the top, +X and -Z faces show. */
    public static final Vec3d STAND = new Vec3d(9, 7, -9);

    public static String m1, m2, m3;
    /**
     * Turns the view so the scene's middle is in the viewport's middle. The world is drawn across the whole window, so
     * the view's centre is the window's; with a dock open on one side the viewport is off to the other, and these
     * cases' points ran off its edge onto the dock (an earlier case left the blueprint browser open on the right).
     */
    public static void aimAtViewport() {
        if (!(MC.currentScreen instanceof EditorUiSurface scr)) return;
        var vb = scr.getViewportBounds();
        int sw = MC.getWindow().getScaledWidth(), sh = MC.getWindow().getScaledHeight();
        double fov = CameraOffsetHelper.worldFov(MC.options.getFov().getValue());
        double tanV = Math.tan(Math.toRadians(fov / 2)), tanH = tanV * sw / sh;
        double ndcX = (vb.x + vb.width / 2.0 - sw / 2.0) / (sw / 2.0), ndcY = (vb.y + vb.height / 2.0 - sh / 2.0) / (sh / 2.0);
        // the view turned by the angle the viewport's middle is off the window's: the scene's middle lands there
        // (a turn from the current look: called once a case, after anything that opens a dock)
        MC.player.setYaw(MC.player.getYaw() - (float) Math.toDegrees(Math.atan(ndcX * tanH)));
        MC.player.setPitch(MC.player.getPitch() - (float) Math.toDegrees(Math.atan(ndcY * tanV)));
        // the last tick's angles too: a frame draws between them, so for the rest of the tick the picture and the cursor
        // ray (taken from the camera) disagreed
        MC.player.prevYaw = MC.player.getYaw();
        MC.player.prevPitch = MC.player.getPitch();
        seen.append(String.format(Locale.ROOT, " viewport %d..%d", vb.x, vb.x + vb.width));
    }

    public static void add(List<Case> CASES) {
        // 선택 끌기 — 선택 도구로 바닥 (2,2)를 누르고 (7,5)까지 끌어 놓으면 시작점이 (2,2), 끝점이 (7,5)다.
        CASES.add(new Case("mouse.box_select_drag", 222,
            () -> scene(222, STAND),
            () -> {
                begin();
                SelectionCommandHelper.sendClearSelectionCommand();
                EditorState.get().activateBoxSelectTool();
                step(20, () -> { });   // the teleport and the frames after it
                step(10, () -> aimAtViewport());
                drag(tool(), floorTop(222, 2, 2), floorTop(222, 7, 5), 4);
            },
            () -> { },
            MouseCases::run,
            () -> {
                EditorState st = EditorState.get();
                String got = pos(st.selectionPos1) + " -> " + pos(st.selectionPos2);
                String want = pos(floorBlock(222, 2, 2)) + " -> " + pos(floorBlock(222, 7, 5));
                st.deactivateActiveTool();
                return (got.equals(want) ? "PASS pressed at (2,2), dragged to (7,5): the box runs from the press to the release: "
                    : "FAIL want " + want + " got ") + got + seen;
            }, 1));

        // 이어서 하는 선택 — 첫 상자 (1,1)-(3,3) 다음에 (8,8)을 누르고 (11,3)까지 끌면 새 상자가 그 둘을 잇는다. 이어서
        //     첫 상자 위(가운데)에서 시작한 끌기가 무엇을 했는지도 적는다.
        CASES.add(new Case("mouse.box_select_second", 223,
            () -> scene(223, STAND),
            () -> {
                begin();
                SelectionCommandHelper.sendClearSelectionCommand();
                EditorState.get().activateBoxSelectTool();
                step(20, () -> { });
                step(10, () -> aimAtViewport());
                drag(tool(), floorTop(223, 1, 1), floorTop(223, 3, 3), 2);
                step(1, () -> m1 = box(223));
                drag(tool(), floorTop(223, 8, 8), floorTop(223, 11, 3), 4);
                step(1, () -> m2 = box(223));
                drag(tool(), floorTop(223, 9, 6), floorTop(223, 5, 10), 4);   // from inside the second box's top
                step(1, () -> m3 = box(223));
            },
            () -> { },
            MouseCases::run,
            () -> {
                EditorState.get().deactivateActiveTool();
                boolean first = "1,1,1..3,1,3".equals(m1), second = "8,1,3..11,1,8".equals(m2);
                return (first && second ? "PASS the first box 1,1..3,3, then a second drag made 8,3..11,8 (start and end both followed); "
                    : "FAIL first " + m1 + " second " + m2 + "; ") + "a drag begun on the second box's top made " + m3 + seen;
            }, 1));

        // 선택 도구로 면 끌기 — 상자 (4..6, 2..4, 4..6)의 +X 면 판을 2칸 밖으로 끌면 상자가 x 4..8 이 된다.
        CASES.add(new Case("mouse.box_face_resize", 224,
            () -> scene(224, STAND),
            () -> {
                begin();
                BlockPos r = regionMin(224);
                GuiEditorPackets.selectPos(1, r.add(4, 2, 4));
                GuiEditorPackets.selectPos(2, r.add(6, 4, 6));
                EditorState.get().activateBoxSelectTool();
                step(20, () -> { });
                step(10, () -> aimAtViewport());
                step(1, () -> {
                    GizmoLayout l = layout();
                    double[] fc = l.faceCenter(0, 1);
                    drag2 = new Vec3d[]{v(fc), v(fc).add(2, 0, 0)};
                });
                stepDrag(0, 4);
            },
            () -> { },
            MouseCases::run,
            () -> {
                String b = box(224);
                EditorState.get().deactivateActiveTool();
                return ("4,2,4..8,4,6".equals(b) ? "PASS the box tool's +X face dragged out 2: the box is x 4..8 " : "FAIL box ") + b + seen;
            }, 1));

        // 도구 없이 면 끌기 — 금 3x3x3 의 +X 면 판을 2칸 밖으로 끌면 밀어내기(45개).
        CASES.add(new Case("mouse.face_extrudes", 225,
            () -> {
                scene(225, STAND);
                BlockPos r = regionMin(225);
                GuiEditorPackets.selectPos(1, r.add(4, 2, 4));
                GuiEditorPackets.selectPos(2, r.add(6, 4, 6));
                GuiEditorPackets.op("set", "gold_block");
            },
            () -> {
                begin();
                step(20, () -> { });
                step(10, () -> aimAtViewport());
                step(1, () -> {
                    double[] fc = layout().faceCenter(0, 1);
                    drag2 = new Vec3d[]{v(fc), v(fc).add(2, 0, 0)};
                });
                stepDrag(0, 4);
                step(10, () -> { });
            },
            () -> { },
            MouseCases::run,
            () -> {
                int gold = countOf(MC, 225, "minecraft:gold_block");
                return (gold == 45 ? "PASS with no tool the +X face dragged out 2 extruded the gold (45) " : "FAIL gold " + gold + " ") + seen;
            }, 3));

        // undo puts the selection back with the blocks: the +X face of a gold 3x3x3 dragged out 2 (the selection grows
        // to x 4..8 with the gold), Ctrl+Z: the gold back to 27 and the selection back to x 4..6; the Y arrow dragged
        // up 2 (the selection goes with it), Ctrl+Z: the gold back at y 2..4 and the selection with it
        CASES.add(new Case("mouse.undo_puts_selection_back", 238,
            () -> {
                scene(238, STAND);
                BlockPos r = regionMin(238);
                GuiEditorPackets.selectPos(1, r.add(4, 2, 4));
                GuiEditorPackets.selectPos(2, r.add(6, 4, 6));
                GuiEditorPackets.op("set", "gold_block");
            },
            () -> {
                begin();
                step(20, () -> { });
                step(10, () -> aimAtViewport());
                step(1, () -> {
                    double[] fc = layout().faceCenter(0, 1);
                    drag2 = new Vec3d[]{v(fc), v(fc).add(2, 0, 0)};
                });
                stepDrag(0, 4);
                ToolSweepCases.waitMs(1500);
                step(1, () -> seen.append(" extruded ").append(countOf(MC, 238, "minecraft:gold_block")).append(" box ").append(selBox(238)));
                KeyCases.key(org.lwjgl.glfw.GLFW.GLFW_KEY_Z, KeyCases.CTRL);
                ToolSweepCases.waitMs(1500);
                step(1, () -> seen.append(" undone ").append(countOf(MC, 238, "minecraft:gold_block")).append(" box ").append(selBox(238)));
                step(1, () -> {
                    GizmoLayout l = layout();
                    int side = l.arrowSide(1, MC.gameRenderer.getCamera().getPos());
                    double[] p = l.arrowPoint(1, side, (l.arrowStart() + l.arrowShaftEnd()) / 2);
                    drag2 = new Vec3d[]{v(p), v(p).add(0, 2, 0)};
                });
                stepDrag(0, 4);
                ToolSweepCases.waitMs(1500);
                step(1, () -> seen.append(" moved box ").append(selBox(238)));
                KeyCases.key(org.lwjgl.glfw.GLFW.GLFW_KEY_Z, KeyCases.CTRL);
                ToolSweepCases.waitMs(1500);
                step(1, () -> seen.append(" back ").append(isBlock(regionMin(238).add(5, 2, 5), "minecraft:gold_block"))
                    .append(" box ").append(selBox(238)));
            },
            () -> { },
            MouseCases::run,
            () -> {
                String s = seen.toString();
                boolean ok = s.contains(" extruded 45 box 4,2,4..8,4,6") && s.contains(" undone 27 box 4,2,4..6,4,6")
                    && s.contains(" moved box 4,4,4..6,6,6") && s.contains(" back true box 4,2,4..6,4,6");
                return (ok ? "PASS extruded (45, box to x 8) and undone: 27 and the box back to x 6; moved up 2 and undone: the gold and the box back at y 2..4"
                    : "FAIL") + s;
            }, 6));

        // 도구 없이 화살표 끌기 — 금 3x3x3 의 X 화살표를 3칸 -X 로 끌면 블록이 서쪽으로 3칸 옮겨진다.
        CASES.add(new Case("mouse.arrow_moves", 226,
            () -> {
                scene(226, STAND);
                BlockPos r = regionMin(226);
                GuiEditorPackets.selectPos(1, r.add(5, 2, 4));
                GuiEditorPackets.selectPos(2, r.add(7, 4, 6));
                GuiEditorPackets.op("set", "gold_block");
            },
            () -> {
                begin();
                step(20, () -> { });
                step(10, () -> aimAtViewport());
                step(1, () -> {
                    GizmoLayout l = layout();
                    int side = l.arrowSide(0, MC.gameRenderer.getCamera().getPos());
                    double[] p = l.arrowPoint(0, side, (l.arrowStart() + l.arrowShaftEnd()) / 2);
                    drag2 = new Vec3d[]{v(p), v(p).add(-3, 0, 0)};
                });
                stepDrag(0, 4);
                step(10, () -> { });
            },
            () -> { },
            MouseCases::run,
            () -> {
                BlockPos r = regionMin(226);
                boolean moved = isBlock(r.add(2, 3, 5), "minecraft:gold_block") && !isBlock(r.add(7, 3, 5), "minecraft:gold_block");
                return (moved ? "PASS with no tool the X arrow dragged 3 west moved the blocks 3 west " : "FAIL at x2 "
                    + isBlock(r.add(2, 3, 5), "minecraft:gold_block") + " still at x7 " + isBlock(r.add(7, 3, 5), "minecraft:gold_block") + " ") + seen;
            }, 3));

        // up its own height's worth less one: a 3-high gold cube's Y arrow dragged up 2 - the moved cube over its own cells.
        // All 27 arrive at y 4..6, the two layers below are emptied, and the selection goes with them (a short move
        // came out as air where it overlapped itself, and the box stayed on the emptied cells)
        CASES.add(new Case("mouse.arrow_moves_up_over_itself", 236,
            () -> {
                scene(236, STAND);
                BlockPos r = regionMin(236);
                GuiEditorPackets.selectPos(1, r.add(5, 2, 4));
                GuiEditorPackets.selectPos(2, r.add(7, 4, 6));
                GuiEditorPackets.op("set", "gold_block");
            },
            () -> {
                begin();
                step(20, () -> { });
                step(10, () -> aimAtViewport());
                step(1, () -> {
                    GizmoLayout l = layout();
                    int side = l.arrowSide(1, MC.gameRenderer.getCamera().getPos());
                    double[] p = l.arrowPoint(1, side, (l.arrowStart() + l.arrowShaftEnd()) / 2);
                    drag2 = new Vec3d[]{v(p), v(p).add(0, 2, 0)};
                });
                stepDrag(0, 4);
                step(25, () -> { });
            },
            () -> { },
            MouseCases::run,
            () -> {
                BlockPos r = regionMin(236);
                int at = 0, below = 0;
                for (int x = 5; x <= 7; x++) for (int z = 4; z <= 6; z++) {
                    for (int y = 4; y <= 6; y++) if (isBlock(r.add(x, y, z), "minecraft:gold_block")) at++;
                    for (int y = 2; y <= 3; y++) if (isBlock(r.add(x, y, z), "minecraft:gold_block")) below++;
                }
                EditorState st = EditorState.get();
                boolean followed = st.selectionPos1 != null && st.selectionPos2 != null
                    && Math.min(st.selectionPos1.getY(), st.selectionPos2.getY()) == r.getY() + 4
                    && Math.max(st.selectionPos1.getY(), st.selectionPos2.getY()) == r.getY() + 6;
                return (at == 27 && below == 0 && followed ? "PASS the Y arrow dragged up 2 moved all 27 to y 4..6 over their own cells, emptied the 2 layers below, the selection with them "
                    : "FAIL at y4..6 " + at + "/27, left below " + below + ", selection followed " + followed + " ") + seen;
            }, 3));

        // 고리 끌기 — 가운데를 지나는 x 방향 금 줄(3칸)을 Y 고리를 따라 90° 돌리면 z 방향 줄이 된다.
        CASES.add(new Case("mouse.ring_turns", 227,
            () -> {
                scene(227, STAND);
                BlockPos r = regionMin(227);
                GuiEditorPackets.selectPos(1, r.add(5, 2, 6));
                GuiEditorPackets.selectPos(2, r.add(7, 2, 6));
                GuiEditorPackets.op("set", "gold_block");
                GuiEditorPackets.selectPos(1, r.add(5, 2, 5));
                GuiEditorPackets.selectPos(2, r.add(7, 2, 7));
            },
            () -> {
                begin();
                step(20, () -> { });
                step(10, () -> aimAtViewport());
                // along the Y ring, from its point toward the camera round a quarter turn
                for (int i = 0; i <= 6; i++) {
                    final int k = i;
                    step(i == 0 ? 3 : 2, () -> {
                        GizmoLayout l = layout();
                        double rad = l.ringRadius(1), a0 = Math.atan2(-1, 1);   // toward +X, -Z: the camera's side
                        double a = a0 + Math.toRadians(15 * k);
                        cursorAt(new Vec3d(l.center[0] + Math.cos(a) * rad, l.center[1], l.center[2] + Math.sin(a) * rad));
                        if (k == 0) seen.append(" ring r ").append(String.format(Locale.ROOT, "%.1f", rad));
                        else seen.append(" sweep ").append(String.format(Locale.ROOT, "%.0f",
                            SelectionGrabDragController.ringSweep()))
                            .append(SelectionGrabHandler.isGrabbing() ? "g" : "-");
                        double gx = MC.mouse.getX() * MC.getWindow().getScaledWidth() / MC.getWindow().getWidth();
                        double gy = MC.mouse.getY() * MC.getWindow().getScaledHeight() / MC.getWindow().getHeight();
                        Vec3d rd = ViewportRaycastManager.getCurrentRayDirection();
                        seen.append(String.format(Locale.ROOT, "@%.0f,%.0f%s(%.2f,%.2f,%.2f)", gx, gy,
                            ViewportRaycastManager.isCursorInViewport() ? "in" : "out",
                            rd == null ? 0 : rd.x, rd == null ? 0 : rd.y, rd == null ? 0 : rd.z));
                    });
                    if (i == 0) step(2, () -> {
                        SelectionGrabHandler.tick();
                        seen.append(" hover ring ").append(SelectionGrabHandler.getHoveredRing())
                            .append(" axis ").append(SelectionGrabHandler.getHoveredAxis())
                            .append(" face ").append(SelectionGrabHandler.getHoveredFace());
                        button(0, true);
                        seen.append(" ring grab ").append(SelectionGrabHandler.isRingGrab());
                    });
                }
                step(6, () -> {
                    seen.append(" degrees ").append(SelectionGrabHandler.builderRotateDegrees());
                    button(0, false);
                });
                step(10, () -> { });
            },
            () -> { },
            MouseCases::run,
            () -> {
                BlockPos r = regionMin(227);
                boolean zLine = isBlock(r.add(6, 2, 5), "minecraft:gold_block") && isBlock(r.add(6, 2, 7), "minecraft:gold_block");
                boolean xGone = !isBlock(r.add(5, 2, 6), "minecraft:gold_block") && !isBlock(r.add(7, 2, 6), "minecraft:gold_block");
                return (zLine && xGone ? "PASS the Y ring dragged a quarter round turned the x line to a z line " : "FAIL z line " + zLine
                    + " x ends gone " + xGone + " ") + seen;
            }, 4));

        // turned out past its own box: a 3x2x1 selection (gold on its bottom row, air above) turned a quarter on the Y ring
        // comes out 1x2x3 - its air row lands on (6,3,5) and (6,3,7), outside the old box, where stone stands. The gold
        // makes a z line; the stone stays (the turned selection's air cleared what stood there)
        CASES.add(new Case("mouse.ring_turn_keeps_round_it", 237,
            () -> {
                scene(237, STAND);
                BlockPos r = regionMin(237);
                GuiEditorPackets.selectPos(1, r.add(5, 2, 6));
                GuiEditorPackets.selectPos(2, r.add(7, 2, 6));
                GuiEditorPackets.op("set", "gold_block");
                for (int z : new int[]{5, 7}) {
                    GuiEditorPackets.selectPos(1, r.add(6, 3, z));
                    GuiEditorPackets.selectPos(2, r.add(6, 3, z));
                    GuiEditorPackets.op("set", "stone");
                }
                GuiEditorPackets.selectPos(1, r.add(5, 2, 6));
                GuiEditorPackets.selectPos(2, r.add(7, 3, 6));
            },
            () -> {
                begin();
                step(20, () -> { });
                step(10, () -> aimAtViewport());
                for (int i = 0; i <= 6; i++) {
                    final int k = i;
                    step(i == 0 ? 3 : 2, () -> {
                        GizmoLayout l = layout();
                        double rad = l.ringRadius(1), a = Math.atan2(-1, 1) + Math.toRadians(15 * k);
                        cursorAt(new Vec3d(l.center[0] + Math.cos(a) * rad, l.center[1], l.center[2] + Math.sin(a) * rad));
                    });
                    if (i == 0) step(2, () -> {
                        SelectionGrabHandler.tick();
                        button(0, true);
                        seen.append(" ring grab ").append(SelectionGrabHandler.isRingGrab());
                    });
                }
                step(6, () -> {
                    seen.append(" degrees ").append(SelectionGrabHandler.builderRotateDegrees());
                    button(0, false);
                });
                step(25, () -> { });
            },
            () -> { },
            MouseCases::run,
            () -> {
                BlockPos r = regionMin(237);
                boolean zLine = isBlock(r.add(6, 2, 5), "minecraft:gold_block") && isBlock(r.add(6, 2, 6), "minecraft:gold_block")
                    && isBlock(r.add(6, 2, 7), "minecraft:gold_block");
                boolean xEnds = !isBlock(r.add(5, 2, 6), "minecraft:gold_block") && !isBlock(r.add(7, 2, 6), "minecraft:gold_block");
                boolean stone = isBlock(r.add(6, 3, 5), "minecraft:stone") && isBlock(r.add(6, 3, 7), "minecraft:stone");
                return (zLine && xEnds && stone ? "PASS the quarter turn made the z line and left the stone its air row came out over "
                    : "FAIL z line " + zLine + " x ends gone " + xEnds + " stone kept " + stone + " ") + seen;
            }, 6));

        // 손잡이 우클릭과 면 클릭 — X 화살표 우클릭도, 끌지 않고 클릭만 한 면도 블록과 선택 영역을 바꾸지 않는다
        //     (선택 작업은 뷰포트 선택 바에만 있다, GS-AREA-04).
        CASES.add(new Case("mouse.handle_menu_and_click", 228,
            () -> {
                scene(228, STAND);
                BlockPos r = regionMin(228);
                GuiEditorPackets.selectPos(1, r.add(5, 2, 4));
                GuiEditorPackets.selectPos(2, r.add(7, 4, 6));
                GuiEditorPackets.op("set", "gold_block");
            },
            () -> {
                begin();
                step(20, () -> { });
                step(10, () -> aimAtViewport());
                step(1, () -> {
                    GizmoLayout l = layout();
                    int side = l.arrowSide(0, MC.gameRenderer.getCamera().getPos());
                    drag2 = new Vec3d[]{v(l.arrowPoint(0, side, (l.arrowStart() + l.arrowShaftEnd()) / 2)), v(l.faceCenter(0, 1))};
                });
                step(3, () -> cursorAt(drag2[0]));
                step(2, () -> button(1, true));
                step(4, () -> button(1, false));
                step(3, () -> cursorAt(drag2[1]));
                step(2, () -> button(0, true));
                step(4, () -> button(0, false));
                step(10, () -> seen.append(" box ").append(box(228)));
            },
            () -> { },
            MouseCases::run,
            () -> {
                int gold = countOf(MC, 228, "minecraft:gold_block");
                boolean ok = gold == 27 && seen.toString().contains(" box 5,2,4..7,4,6");
                return (ok ? "PASS a right click on the X arrow and a click on the +X face without moving changed nothing (27 gold, box kept):"
                    : "FAIL gold " + gold + ":") + seen;
            }, 2));

        // 브러시 끌기 — 반지름 1 금 구 브러시로 바닥 (2,6)에서 (10,6)까지 끌면 그 사이가 이어서 칠해진다(9칸 모두).
        CASES.add(new Case("mouse.brush_stroke", 229,
            () -> scene(229, STAND),
            () -> {
                begin();
                SelectionCommandHelper.sendClearSelectionCommand();
                GuiEditorPackets.configureBrush("sphere", "gold_block", 1, 1, "");
                EditorState.get().activateBrushPaintTool("sphere", "gold_block", 1);
                step(20, () -> { });
                step(10, () -> aimAtViewport());
                drag(tool(), floorTop(229, 2, 6), floorTop(229, 10, 6), 16);
                step(10, () -> { });
            },
            () -> { },
            MouseCases::run,
            () -> {
                EditorState.get().deactivateActiveTool();
                BlockPos r = regionMin(229);
                int painted = 0;
                for (int x = 2; x <= 10; x++) if (isBlock(r.add(x, 1, 6), "minecraft:gold_block") || isBlock(r.add(x, 2, 6), "minecraft:gold_block")) painted++;
                return (painted == 9 ? "PASS the brush dragged (2,6)..(10,6) painted all 9 columns " : "FAIL painted " + painted + " of 9 ") + seen;
            }, 2));

        // 블록 묶음 — 스포이트로 금 블록을 누르면 재질이 금이 되고 도구가 꺼진다. 클릭 교체로 흙 블록을 누르면 선택
        //     영역 안의 흙(두 칸)만 금으로 바뀌고, 밖의 흙과 돌은 그대로다.
        CASES.add(new Case("mouse.eyedropper_and_click_replace", 231,
            () -> {
                scene(231, STAND);
                BlockPos r = regionMin(231);
                for (int[] c : new int[][]{{6, 6, 0}, {3, 3, 1}, {9, 9, 1}, {11, 11, 1}}) {
                    GuiEditorPackets.selectPos(1, r.add(c[0], 1, c[1]));
                    GuiEditorPackets.selectPos(2, r.add(c[0], 1, c[1]));
                    GuiEditorPackets.op("set", c[2] == 0 ? "gold_block" : "dirt");
                }
                CurrentMaterial.set("stone");
            },
            () -> {
                begin();
                SelectionCommandHelper.sendClearSelectionCommand();
                step(20, () -> { });
                step(2, () -> {
                    // eyedropper moved from the 12-tool quick grid to the command palette (PaletteCatalog)
                    EditorState.get().deactivateActiveTool();
                    EditorState.get().activeTool = "eyedropper";
                    seen.append(" eyedropper armed ").append("eyedropper".equals(EditorState.get().activeTool));
                });
                // the tool's options open the left dock if it was shut, moving the viewport: aimed once that is done
                step(15, () -> aimAtViewport());
                step(3, () -> cursorAt(floorTop(231, 6, 6)));
                step(2, () -> {
                    var h = ViewportRaycastManager.getCurrentHit();
                    seen.append(" tool ").append(EditorState.get().activeTool).append(" hit ")
                        .append(h == null ? "null" : h.getType() + " " + h.getBlockPos().subtract(regionMin(231)).toShortString())
                        .append(" in ").append(ViewportRaycastManager.isCursorInViewport())
                        .append(String.format(Locale.ROOT, " mouse %.0f,%.0f of %dx%d screen %s cam %s",
                            MC.mouse.getX() * MC.getWindow().getScaledWidth() / MC.getWindow().getWidth(),
                            MC.mouse.getY() * MC.getWindow().getScaledHeight() / MC.getWindow().getHeight(),
                            MC.getWindow().getScaledWidth(), MC.getWindow().getScaledHeight(),
                            MC.currentScreen == null ? "none" : MC.currentScreen.getClass().getSimpleName(),
                            EditorCameraManager.isActive()));
                });
                click(tool(), floorTop(231, 6, 6));   // the scene's middle: an edge near the camera can fall off a narrow viewport
                step(2, () -> {
                    EditorState st = EditorState.get();
                    seen.append(" material ").append(CurrentMaterial.get())
                        .append(" tool off ").append(st.activeTool == null || st.activeTool.isBlank());
                    BlockPos r = regionMin(231);
                    GuiEditorPackets.selectPos(1, r.add(1, 1, 1));
                    GuiEditorPackets.selectPos(2, r.add(10, 1, 10));   // (11,11)'s dirt stays outside
                });
                step(20, () -> {   // the selection back from the server first: click replace needs it
                    seen.append(" selection ").append(EditorState.get().hasSelection);
                    EditorState.get().deactivateActiveTool();
                    EditorState.get().activeTool = "click_replace";
                });
                step(3, () -> cursorAt(floorTop(231, 3, 3)));
                step(1, () -> {
                    seen.append(" on handle ").append(SelectionGrabHandler.onHandle());
                });
                step(2, () -> button(tool(), true));
                step(4, () -> button(tool(), false));
                step(12, () -> EditorState.get().deactivateActiveTool());
            },
            () -> { },
            MouseCases::run,
            () -> {
                BlockPos r = regionMin(231);
                boolean in1 = isBlock(r.add(3, 1, 3), "minecraft:gold_block"), in2 = isBlock(r.add(9, 1, 9), "minecraft:gold_block");
                boolean outside = isBlock(r.add(11, 1, 11), "minecraft:dirt"), stone = isBlock(r.add(5, 1, 5), "minecraft:stone");
                boolean ok = seen.toString().contains("material gold_block tool off true") && in1 && in2 && outside && stone;
                return (ok ? "PASS the eyedropper took gold from the block clicked and went off; click replace turned the selection's dirt (2) to gold, the dirt outside and the stone kept:"
                    : "FAIL dirt in -> gold " + in1 + "/" + in2 + ", outside kept " + outside + ", stone kept " + stone + ":") + seen;
            }, 6));

        CASES.add(controlSchemes());
        // the eyedropper takes the block as it stands: an upside-down stair facing east, placed again with the same states
        CASES.add(new Case("mouse.eyedropper_takes_state", 430,
            () -> {
                scene(430, STAND);
                BlockPos r = regionMin(430);
                GuiEditorPackets.selectPos(1, r.add(6, 1, 6));
                GuiEditorPackets.selectPos(2, r.add(6, 1, 6));
                GuiEditorPackets.op("set", "oak_stairs[facing=east,half=top]");
                CurrentMaterial.set("stone");
            },
            () -> {
                begin();
                SelectionCommandHelper.sendClearSelectionCommand();
                step(20, () -> { });
                step(2, () -> {
                    EditorState.get().deactivateActiveTool();
                    EditorState.get().activeTool = "eyedropper";
                });
                step(15, () -> aimAtViewport());
                click(tool(), floorTop(430, 6, 6));
                step(2, () -> {
                    seen.append(" material ").append(CurrentMaterial.get());
                    BlockPos r = regionMin(430);
                    GuiEditorPackets.selectPos(1, r.add(2, 1, 2));
                    GuiEditorPackets.selectPos(2, r.add(2, 1, 2));
                });
                step(20, () -> GuiEditorPackets.op("set", CurrentMaterial.get()));
                step(20, () -> { });
            },
            () -> { },
            MouseCases::run,
            () -> {
                BlockState placed = MC.world.getBlockState(regionMin(430).add(2, 1, 2));
                boolean ok = placed.isOf(Blocks.OAK_STAIRS) && placed.get(Properties.HORIZONTAL_FACING) == Direction.EAST
                    && placed.get(Properties.BLOCK_HALF) == BlockHalf.TOP;
                return (ok ? "PASS the picked stair was placed again with its states:" : "FAIL placed " + placed + ":") + seen;
            }, 2));

        // 도형 클릭 — 금 구(반지름 2) 도형 도구로 바닥 가운데를 한 번 누르면 그 위에 구가 하나 놓인다.
        CASES.add(new Case("mouse.shape_click", 230,
            () -> scene(230, STAND),
            () -> {
                begin();
                SelectionCommandHelper.sendClearSelectionCommand();
                EditorState st = EditorState.get();
                // the shape takes the material slot (activateShapeTool reads it), so the slot is set, not the field
                CurrentMaterial.set("gold_block");
                st.shapePreviewRadius = 2;
                st.activateShapeTool("sphere", CurrentMaterial.get(), st.shapePreviewRadius, st.shapePreviewHeight);
                step(20, () -> { });
                step(10, () -> aimAtViewport());
                click(tool(), floorTop(230, 6, 6));
                step(10, () -> { });
            },
            () -> { },
            MouseCases::run,
            () -> {
                EditorState.get().deactivateActiveTool();
                int gold = countOf(MC, 230, "minecraft:gold_block");
                return (gold == 81 /* centres within 2.5 of the middle, CMD-SHAPE-08 */ ? "PASS one click with the shape tool placed one sphere (" + gold + " gold) "
                    : "FAIL gold " + gold + " ") + seen;
            }, 2));
    }

    private static final List<String> controlProblems = new ArrayList<>();
    private static float yawBefore, homeYaw, homePitch;

    /** A drag across the floor, and whether the view should have turned by it. */
    private static void looks(String what, int button, boolean want) {
        step(6, () -> yawBefore = MC.gameRenderer.getCamera().getYaw());
        drag(button, floorTop(411, 3, 3), floorTop(411, 8, 6), 4);
        step(6, () -> {
            boolean turned = Math.abs(MC.gameRenderer.getCamera().getYaw() - yawBefore) > 0.5f;
            if (turned != want) controlProblems.add(what + (want ? " did not turn the view" : " turned the view"));
        });
        step(10, () -> {   // back to the scene
            MC.player.setYaw(homeYaw);
            MC.player.setPitch(homePitch);
            MC.player.prevYaw = homeYaw;
            MC.player.prevPitch = homePitch;
        });
    }

    /**
     * The two control schemes with a real mouse: which button looks and which one uses the tool, the swap, the handle
     * the left button always takes, and the first run's question.
     */
    private static Case controlSchemes() {
        return new Case("mouse.control_schemes", 411,
            () -> scene(411, STAND),
            () -> {
                begin();
                controlProblems.clear();
                EditorState st = EditorState.get();
                st.deactivateActiveTool();
                SelectionCommandHelper.sendClearSelectionCommand();
                KeymapPresetManager.applyControls(st, KeymapPresetManager.Preset.STANDARD);
                step(20, () -> { });
                step(10, () -> aimAtViewport());
                step(1, () -> {
                    homeYaw = MC.player.getYaw();
                    homePitch = MC.player.getPitch();
                });
                looks("standard, no tool, left", 0, true);
                step(2, () -> KeymapPresetManager.applyControls(st, KeymapPresetManager.Preset.BLENDER));
                looks("blender, no tool, left", 0, false);
                looks("blender, right", 1, true);
                step(2, () -> {
                    KeymapPresetManager.applyControls(st, KeymapPresetManager.Preset.STANDARD);
                    st.activateBoxSelectTool();
                });
                looks("standard, a tool, left", 0, true);
                step(2, () -> {
                    if (!"none".equals(selBox(411))) controlProblems.add("the look drag selected " + selBox(411));
                });
                drag(1, floorTop(411, 3, 3), floorTop(411, 6, 6), 4);
                step(20, () -> {
                    if (!selBox(411).startsWith("3,") || !selBox(411).contains("..6,")) controlProblems.add("the right drag selected " + selBox(411));
                });
                step(3, () -> cursorAt(v(layout().faceCenter(1, 1))));
                step(2, () -> button(0, true));
                step(2, () -> {
                    if (!SelectionGrabHandler.isGrabbing()) controlProblems.add("the left button did not take the handle");
                });
                step(10, () -> button(0, false));
                step(2, () -> st.viewportBindings = ViewportBindings.swap(st.controlScheme, st.viewportBindings));
                looks("swapped, right", 1, true);
                step(2, () -> {
                    if (!KeymapPresetManager.controlsModified(st)) controlProblems.add("swapped buttons not told as a change");
                    st.viewportBindings = ViewportBindings.swap(st.controlScheme, st.viewportBindings);
                    if (KeymapPresetManager.controlsModified(st)) controlProblems.add("swapped back still told as a change");
                    st.deactivateActiveTool();
                    ImGuiOverlayPanels.onboardingInTests = true;
                    st.onboardingCompleted = Boolean.FALSE;
                });
                step(10, () -> { });
                step(2, () -> {
                    screenshot("editor-first-run.png");
                    ImGuiOverlayPanels.onboardingInTests = false;
                    st.onboardingCompleted = Boolean.TRUE;
                });
            },
            () -> { },
            MouseCases::run,
            () -> controlProblems.isEmpty() ? "PASS standard looks with the left button and uses the tool with the right, Blender the other way, the swap and a handle's left grab work"
                : "FAIL " + controlProblems, 2);
    }

    /** The two points the next {@link #stepDrag} runs between, set by a step (the gizmo's layout is known only then). */
    public static Vec3d[] drag2 = new Vec3d[2];

    /** A drag between {@link #drag2}'s points, read when its steps run. */
    /** The client's selection box in region {@code idx}'s cells, "x,y,z..x,y,z" (min..max), or "none". */
    public static String selBox(int idx) {
        EditorState st = EditorState.get();
        if (st.selectionPos1 == null || st.selectionPos2 == null) return "none";
        BlockPos r = regionMin(idx), a = st.selectionPos1, b = st.selectionPos2;
        return (Math.min(a.getX(), b.getX()) - r.getX()) + "," + (Math.min(a.getY(), b.getY()) - r.getY()) + "," + (Math.min(a.getZ(), b.getZ()) - r.getZ())
            + ".." + (Math.max(a.getX(), b.getX()) - r.getX()) + "," + (Math.max(a.getY(), b.getY()) - r.getY()) + "," + (Math.max(a.getZ(), b.getZ()) - r.getZ());
    }

    public static void stepDrag(int button, int moves) {
        step(3, () -> cursorAt(drag2[0]));
        step(2, () -> button(button, true));
        for (int i = 1; i <= moves; i++) {
            final double t = (double) i / moves;
            step(2, () -> cursorAt(drag2[0].add(drag2[1].subtract(drag2[0]).multiply(t))));
        }
        step(4, () -> button(button, false));
    }
}

