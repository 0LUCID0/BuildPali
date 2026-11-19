package dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.cases.core;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.EditorInteractionTestHarness;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.HarnessFiles;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.HarnessLight;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.HarnessPlayer;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.HarnessUi;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.HarnessWorld;

import java.nio.file.Files;

import dev.buildpali.gui.integration.GuiEditorPackets;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.BuildPaliOwoMainScreen;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.util.math.BlockPos;
import java.util.List;
import dev.buildpali.gui.integration.SelectionCommandHelper;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.camera.EditorCameraManager;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.gizmo.SelectionGrabHandler;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.input.ViewportRaycastManager;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.EditorState;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.SelectionShapeStore;
import net.minecraft.item.Items;
import net.minecraft.util.math.Vec3d;

import static dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.EditorInteractionTestHarness.*;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.HarnessFiles.*;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.HarnessLight.*;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.HarnessPlayer.*;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.HarnessUi.*;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.HarnessWorld.*;
import dev.buildpali.core.logic.clipboard.transform.ClipboardTransform;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.camera.CameraOffsetHelper;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.camera.PrecisionZoom;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.gizmo.GizmoLayout;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.gizmo.SelectionGrabDragController;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.input.InputGate;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.input.InteractionReach;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.render.BuilderGhosts;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.ClipboardGhostStore;
import io.wispforest.owo.ui.component.ButtonComponent;
import io.wispforest.owo.ui.core.Component;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.client.Mouse;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.world.Heightmap;
import org.joml.Vector3f;
import org.joml.Vector4f;

/**
 * Editor harness cases: Selections, the selection gizmo, the editor camera and the viewport cursor ray.
 * <p>Cases are defined here and run in {@link EditorInteractionTestHarness#RUN_ORDER}; order matters (an
 * undo reaches two steps past its own edits, and some cases consume what the one before left).</p>
 */
public final class SelectionCases {

    private SelectionCases() {}

    /** sel.trim_to_blocks: the client selection after the first trim. */
    public static double[] trimFirst;
    /** sel.toggleeditwand_report: stepper step, pos2 after the wand-off click, reports before. */
    public static int wandStep = -1;
    public static BlockPos wandPos2Off = null;
    public static int reportsBefore = 0;

    public static Path reportDir() {
        return net.fabricmc.loader.api.FabricLoader.getInstance().getGameDir().resolve("buildpali").resolve("reports");
    }

    public static int reportCount() {
        try (var files = Files.list(reportDir())) {
            return (int) files.count();
        } catch (Exception e) {
            return 0;
        }
    }

    public static String newestReport() {
        try (var files = Files.list(reportDir())) {
            var newest = files.max(Comparator.comparing(p -> p.getFileName().toString()));
            return newest.isPresent() ? Files.readString(newest.get()) : "";
        } catch (Exception e) {
            return "";
        }
    }

    // ------------------------------------------------------ gizmo drag driver
    /**
     * Drives the real gizmo code path with a synthetic cursor: aims the ray at a
     * handle, lets SelectionGrabHandler's own hover detection pick it, grabs,
     * moves the ray {@code blocks} along {@code dir}, and releases. Only the
     * pointer is simulated — grab, projection, preview state and the packet sent
     * on release are all the production code. Must run on the client thread.
     *
     * @return false if hover detection did not land on a handle
     */
    public static boolean simulateHandleDrag(boolean faceHandle, Vec3d handle,
                                              Vec3d dir, int blocks,
                                              Vec3d camera) {
        try {
            ViewportRaycastManager
                .setTestRay(camera, handle.subtract(camera).normalize());
            SelectionGrabHandler.tick();
            boolean grabbed = faceHandle
                ? SelectionGrabHandler.startGrab(0, 0)
                : SelectionGrabHandler.startObjectGrab(0, 0);
            if (!grabbed) {
                LOGGER.warn("[EditorTest] simulated grab found no {} handle", faceHandle ? "face" : "axis");
                return false;
            }
            Vec3d target = handle.add(dir.multiply(blocks));
            ViewportRaycastManager
                .setTestRay(camera, target.subtract(camera).normalize());
            SelectionGrabHandler.onMouseMove(0, 0);
            SelectionGrabHandler.endGrab();
            return true;
        } finally {
            ViewportRaycastManager.setTestRay(null, null);
        }
    }
    /** gizmo.no_tool_* / gizmo.menu_flip: what they saw. */
    public static boolean gizmoNoToolRings;
    public static String gizmoModeAfter = "", gizmoMenuSeen = "";
    public static double camSpeedWas = 1.0;
    public static int camWait;
    public static float rayZoomWas = 1f;

    /** Where a camera-relative direction lands on screen in the last world frame, in GUI units ({x, y}). */
    public static double[] onScreen(Vec3d dir) {
        Vector4f v = new Vector4f((float) dir.x, (float) dir.y, (float) dir.z, 1f);
        worldView.transform(v);
        worldProj.transform(v);
        double ndcX = v.x / v.w, ndcY = v.y / v.w;
        int sw = MC.getWindow().getScaledWidth(), sh = MC.getWindow().getScaledHeight();
        return new double[]{(ndcX + 1) / 2 * sw, (1 - ndcY) / 2 * sh};
    }

    /** The cursor ray the way it was made before 09-28: the FOV setting and the int GUI coordinates. */
    public static Vec3d oldCursorRay(double guiX, double guiY) {
        int sw = MC.getWindow().getScaledWidth(), sh = MC.getWindow().getScaledHeight();
        double ndcX = 2.0 * Math.floor(guiX) / sw - 1.0, ndcY = 1.0 - 2.0 * Math.floor(guiY) / sh;
        double tan = Math.tan(Math.toRadians(MC.options.getFov().getValue() * 0.5));
        Vector3f d = new Vector3f((float) (ndcX * tan * sw / sh), (float) (ndcY * tan), -1f);
        MC.gameRenderer.getCamera().getRotation().transform(d);
        d.normalize();
        return new Vec3d(d.x, d.y, d.z);
    }

    /** Block-bounds extents of the client's selection: {minX,minY,minZ,maxX+1,maxY+1,maxZ+1}. */
    public static double[] selBounds() {
        var st = EditorState.get();
        if (st.selectionPos1 == null || st.selectionPos2 == null) return null;
        BlockPos a = st.selectionPos1, b = st.selectionPos2;
        return new double[]{
            Math.min(a.getX(), b.getX()), Math.min(a.getY(), b.getY()), Math.min(a.getZ(), b.getZ()),
            Math.max(a.getX(), b.getX()) + 1.0, Math.max(a.getY(), b.getY()) + 1.0, Math.max(a.getZ(), b.getZ()) + 1.0};
    }

    /** Where the player stood when camera.editor_cam_moves_view switched the free camera on. */
    public static Vec3d camPlayerStart = Vec3d.ZERO;

    /** camera.t_teleports_player: where 'T' should put the player. */
    public static Vec3d camTpTarget = Vec3d.ZERO;

    /** viewport.cursor_ray_on_cursor: whether its act found the editor screen and moved the cursor. */
    public static boolean rayMoved = false;

    /**
     * builder.ghosts_match: each structure's corner in the region, the op ("rotate_sel" / "flip_sel" / "extrude_sel"),
     * its amount and its axis or direction. Each structure is 3 x 2 x 2: east-facing bottom stairs, an x log, an
     * up-facing observer, a bottom slab.
     */
    public static final Object[][] BUILDER_GHOSTS = {
        {new int[]{1, 1, 1}, "rotate_sel", 90, "x"},
        {new int[]{6, 1, 1}, "rotate_sel", 90, "z"},
        {new int[]{1, 1, 6}, "rotate_sel", 90, "y"},
        {new int[]{6, 1, 6}, "flip_sel", 1, "y"},
        {new int[]{1, 7, 1}, "extrude_sel", 2, "east"},
        {new int[]{6, 7, 6}, "rotate_sel", 30, "y"},          // any angle: resampled, cell by cell as the ghost
        {new int[]{6, 7, 1}, "rotate_sel", 22.5, "x"}};       // and a fraction, sent as text
    public static final String[][] BUILDER_BLOCKS = {
        {"0,0,0", "oak_stairs[facing=east,half=bottom]"}, {"2,0,0", "oak_log[axis=x]"},
        {"0,1,1", "observer[facing=up]"}, {"2,1,1", "stone_slab[type=bottom]"}};
    public static int builderStep, builderAt;
    /** -PeditorTestFlag=builderShots: the structure whose ghost is on screen (-1 none), and whether the camera was on. */
    public static int builderShot = -1;
    public static boolean builderShotCam;
    public static String builderSeen = "";
    /** Each structure's predicted cells (world position to state) and box {min, max} after its op. */
    public static final List<Map<BlockPos, BlockState>> builderPredicted = new ArrayList<>();
    public static final List<BlockPos[]> builderBox = new ArrayList<>();

    /** gizmo.ring_rotate: its step, ticks in it, what it saw, the turn the ring took, the cells predicted. */
    public static int ringStep, ringAt;
    public static String ringSeen = "";
    public static double ringDegrees = Double.NaN;
    public static Map<BlockPos, BlockState> ringPredicted = new HashMap<>();

    /** camera.chunks_follow_camera: step, ticks, the camera's chunk, the player's, what it saw. */
    public static int ccStep, ccTicks;
    public static ChunkPos ccCam, ccPlayer;
    public static String ccSeen = "";

    /** viewport.reach_and_zoom: step, ticks, what it saw, the block under the cursor before the zoom. */
    public static int rzStep, rzTicks;
    public static String rzSeen = "";
    public static BlockPos rzBefore;
    public static double[] rzMouse;
    public static Vec3d rzBeforeDir;

    public static void add(List<Case> CASES) {
        // 3) 선택영역 set (박스셀렉트 → 영역 op)
        CASES.add(new Case("selection.set", 3,
            () -> selRegion(3, 1, 7),  // 8^3 = 512
            () -> GuiEditorPackets.op("set", "stone"),
            () -> {
                int stone = countOf(MC, 3, "minecraft:stone");
                return (stone >= 400) ? "PASS stone=" + stone : "FAIL stone=" + stone + " (expected >=400)";
            }, 1));

        // 4) 선택영역 walls
        CASES.add(new Case("selection.walls", 4,
            () -> { selRegion(4, 1, 7); GuiEditorPackets.op("set", "dirt"); },
            () -> GuiEditorPackets.op("walls", "stone"),
            () -> {
                int stone = countOf(MC, 4, "minecraft:stone");
                int dirt = countOf(MC, 4, "minecraft:dirt");
                return (stone >= 100 && dirt > 0)
                    ? "PASS stone=" + stone + " dirt=" + dirt
                    : "FAIL stone=" + stone + " dirt=" + dirt;
            }, 2));

        // 6) 선택영역 stack
        CASES.add(new Case("selection.stack", 6,
            () -> { selRegion(6, 1, 3); GuiEditorPackets.op("set", "stone"); }, // 4^3
            () -> GuiEditorPackets.op("stack", 2, "up"),
            () -> {
                int stone = countOf(MC, 6, "minecraft:stone");
                return (stone >= 120) ? "PASS stone=" + stone : "FAIL stone=" + stone + " (expected >=120, 3x64)";
            }, 2));

        // 7) 선택영역 move
        CASES.add(new Case("selection.move", 7,
            () -> { selRegion(7, 1, 3); GuiEditorPackets.op("set", "stone"); },
            () -> GuiEditorPackets.op("move", 4, "up"),
            () -> {
                // 원위치(하단)는 비고, 위로 4칸 이동한 자리에 존재
                BlockPos origin = regionMin(7).add(2, 2, 2);
                BlockPos moved = origin.add(0, 4, 0);
                boolean originAir = MC.world != null && MC.world.getBlockState(origin).isAir();
                boolean movedSolid = MC.world != null && !MC.world.getBlockState(moved).isAir();
                return (originAir && movedSolid)
                    ? "PASS moved up 4 (origin cleared)"
                    : "FAIL originAir=" + originAir + " movedSolid=" + movedSolid;
            }, 2));

        // 9b) 선택영역 expand — 방향 인자가 실린 sel op 검증 (op() dir 수정 확인)
        CASES.add(new Case("selection.expand", 11,
            () -> { selRegion(11, 1, 3); GuiEditorPackets.op("set", "stone"); }, // 4^3 = 64
            () -> { GuiEditorPackets.op("expand", 3, "up"); GuiEditorPackets.op("set", "dirt"); },
            () -> {
                int dirt = countOf(MC, 11, "minecraft:dirt");
                // 4 x (4+3) x 4 = 112
                return (dirt >= 100) ? "PASS dirt=" + dirt + " (expanded +3 up)"
                                     : "FAIL dirt=" + dirt + " (expected >=100)";
            }, 3));

        // 9c) 선택영역 clone — 원본은 그대로, 오프셋 위치에 사본만 추가되는지 확인
        CASES.add(new Case("selection.clone", 12,
            () -> { selRegion(12, 1, 3); GuiEditorPackets.op("set", "stone"); }, // 4^3 = 64, x[1..4]
            () -> GuiEditorPackets.op("clone", 3, "east"),                       // copy to x[4..7]
            () -> {
                int stone = countOf(MC, 12, "minecraft:stone");
                // 원본 64 + 사본 64 - 겹치는 x=4 평면 16 = 112. 원본이 지워지지 않았는지가 핵심.
                return (stone >= 100) ? "PASS stone=" + stone + " (source kept + clone placed)"
                                      : "FAIL stone=" + stone + " (expected >=100)";
            }, 2));

        // 9l) 제자리 회전 기즈모 — 4x1x2 금블록 막대를 90° 돌리면 2x1x4 로 바뀌어야 한다.
        //     금블록을 쓰는 이유: 먼 영역은 자연 지형(돌)과 겹칠 수 있어 돌 개수로는 판정이 오염된다.
        //     rotate_sel/flip_sel 은 워크큐가 아니라 서버 스레드에서 바로 실행되므로
        //     같은 틱의 selectPos 뒤에 보내도 경쟁이 없다.
        CASES.add(new Case("gizmo.rotate_inplace", 26,
            () -> {
                GuiEditorPackets.selectPos(1, regionMin(26).add(1, 1, 1));
                GuiEditorPackets.selectPos(2, regionMin(26).add(4, 1, 2));   // x 4칸, z 2칸
                GuiEditorPackets.op("set", "gold_block");
            },
            () -> GuiEditorPackets.op("rotate_sel", 90),
            () -> {
                int gold = countOf(MC, 26, "minecraft:gold_block");
                // 중심 고정: 새 발자국은 x 2..3, z 0..3 (영역 상대좌표).
                boolean oldEndGone = !isBlock(regionMin(26).add(4, 1, 1), "minecraft:gold_block");
                boolean newEndThere = isBlock(regionMin(26).add(2, 1, 0), "minecraft:gold_block");
                if (gold != 8) return "FAIL gold=" + gold + " (expected 8 conserved)";
                return (oldEndGone && newEndThere)
                    ? "PASS 4x2 -> 2x4 about centre, 8 blocks conserved"
                    : "FAIL oldEndGone=" + oldEndGone + " newEndThere=" + newEndThere;
            }, 2));

        // 9m) 제자리 반전 기즈모 — 6칸 선택의 왼쪽 2칸에만 금블록 → X 반전 후 오른쪽 2칸으로.
        CASES.add(new Case("gizmo.flip_inplace", 27,
            () -> {
                GuiEditorPackets.selectPos(1, regionMin(27).add(1, 1, 1));
                GuiEditorPackets.selectPos(2, regionMin(27).add(2, 1, 1));
                GuiEditorPackets.op("set", "gold_block");
            },
            () -> {
                // 선택을 6칸으로 넓힌 뒤 반전 (둘 다 서버 스레드에서 순서대로 처리됨)
                GuiEditorPackets.selectPos(1, regionMin(27).add(1, 1, 1));
                GuiEditorPackets.selectPos(2, regionMin(27).add(6, 1, 1));
                GuiEditorPackets.op("flip_sel", 1, "x");
            },
            () -> {
                int gold = countOf(MC, 27, "minecraft:gold_block");
                boolean leftGone = !isBlock(regionMin(27).add(1, 1, 1), "minecraft:gold_block");
                boolean rightThere = isBlock(regionMin(27).add(6, 1, 1), "minecraft:gold_block");
                if (gold != 2) return "FAIL gold=" + gold + " (expected 2 conserved)";
                return (leftGone && rightThere)
                    ? "PASS mirrored across X within the selection"
                    : "FAIL leftGone=" + leftGone + " rightThere=" + rightThere;
            }, 2));

        // 9q) Extrude 바깥으로 — 3^3 금블록의 동쪽 면(9칸)을 2층 밀어내면 27 + 18 = 45.
        CASES.add(new Case("gizmo.extrude_out", 31,
            () -> { selRegion(31, 1, 2); GuiEditorPackets.op("set", "gold_block"); },   // x 1..3
            () -> GuiEditorPackets.op("extrude_sel", 2, "east"),
            () -> {
                int gold = countOf(MC, 31, "minecraft:gold_block");
                boolean reached = isBlock(regionMin(31).add(5, 2, 2), "minecraft:gold_block");
                boolean stopped = !isBlock(regionMin(31).add(6, 2, 2), "minecraft:gold_block");
                return (gold == 45 && reached && stopped)
                    ? "PASS east face pushed out 2 layers (45 = 27 + 9x2)"
                    : "FAIL gold=" + gold + " reached=" + reached + " stopped=" + stopped;
            }, 2));

        // 9r) Extrude 음수 = 안으로 깎기 — 윗면 1층(9칸)을 깎으면 27 - 9 = 18.
        CASES.add(new Case("gizmo.extrude_carve", 32,
            () -> { selRegion(32, 1, 2); GuiEditorPackets.op("set", "gold_block"); },   // y 1..3
            () -> GuiEditorPackets.op("extrude_sel", -1, "up"),
            () -> {
                int gold = countOf(MC, 32, "minecraft:gold_block");
                boolean topGone = !isBlock(regionMin(32).add(2, 3, 2), "minecraft:gold_block");
                boolean belowKept = isBlock(regionMin(32).add(2, 2, 2), "minecraft:gold_block");
                return (gold == 18 && topGone && belowKept)
                    ? "PASS top layer carved (18 = 27 - 9)"
                    : "FAIL gold=" + gold + " topGone=" + topGone + " belowKept=" + belowKept;
            }, 2));

        // 9s) 기즈모 축 드래그를 "음(-) 방향"으로 — 부호 버그 회귀 테스트.
        //     예전 코드는 부호를 두 번 곱해 어느 쪽으로 끌든 +X 로 움직였다.
        //     실제 SelectionGrabHandler 경로(호버 → 잡기 → 광선 투영 → 릴리스 → 패킷)를 그대로 탄다.
        CASES.add(new Case("gizmo.drag_move_negative", 33,
            () -> {
                GuiEditorPackets.selectPos(1, regionMin(33).add(7, 1, 1));
                GuiEditorPackets.selectPos(2, regionMin(33).add(9, 3, 3));   // x 7..9
                GuiEditorPackets.op("set", "gold_block");
            },
            () -> {
                double[] b = selBounds();
                if (b == null) { LOGGER.warn("[EditorTest] no client selection for drag"); return; }
                double cx = (b[0] + b[3]) / 2, cy = (b[1] + b[4]) / 2, cz = (b[2] + b[5]) / 2;
                double xLen = Math.max(1.2, (b[3] - b[0]) / 2 + 0.8);            // = detectNearestAxis
                var handle = new Vec3d(cx + xLen, cy, cz);
                var camera = new Vec3d(cx, cy, cz - 12);  // looking +Z
                var st = EditorState.get();
                String prevTool = st.builderTool;
                st.builderTool = "move";
                try {
                    simulateHandleDrag(false, handle, new Vec3d(1, 0, 0), -4, camera);
                } finally {
                    st.builderTool = prevTool;
                }
            },
            () -> {
                // -4 → x 3..5. +4(버그) 였다면 x 11..13 으로 가서 아래 판정이 전부 뒤집힌다.
                boolean movedWest = isBlock(regionMin(33).add(4, 2, 2), "minecraft:gold_block");
                boolean vacated = !isBlock(regionMin(33).add(8, 2, 2), "minecraft:gold_block");
                boolean notEast = !isBlock(regionMin(33).add(11, 2, 2), "minecraft:gold_block");
                return (movedWest && vacated && notEast)
                    ? "PASS dragged -4 on X moved the object west (sign-correct)"
                    : "FAIL movedWest=" + movedWest + " vacated=" + vacated + " notEast=" + notEast;
            }, 2));

        // 9t) 기즈모 면 드래그 "안쪽" = 축소 — 예전엔 죽은 코드였던 contract 분기.
        CASES.add(new Case("gizmo.drag_face_contract", 34,
            () -> selRegion(34, 1, 3),                                           // 4^3 selection, no blocks
            () -> {
                double[] b = selBounds();
                if (b == null) { LOGGER.warn("[EditorTest] no client selection for drag"); return; }
                double my = (b[1] + b[4]) / 2, mz = (b[2] + b[5]) / 2;
                var handle = new Vec3d(b[3], my, mz);      // X_MAX face centre
                var camera = new Vec3d(b[3], my, mz - 12);
                var st = EditorState.get();
                String prevTool = st.builderTool;
                st.builderTool = "";
                st.activateBoxSelectTool();   // the selection tool's gizmo edits the box (with no tool a face extrudes)
                try {
                    simulateHandleDrag(true, handle, new Vec3d(1, 0, 0), -1, camera);
                } finally {
                    st.builderTool = prevTool;
                    st.deactivateActiveTool();
                }
            },
            () -> {
                double[] b = selBounds();
                if (b == null) return "FAIL no client selection";
                int width = (int) Math.round(b[3] - b[0]);
                // 4 → 3 이어야 한다. 예전 버그면 확장돼서 5.
                return width == 3
                    ? "PASS inward face drag contracted the selection (4 -> 3)"
                    : "FAIL width=" + width + " (expected 3; 5 = the old expand-only bug)";
            }, 1));

        // 9u) 기즈모 면 드래그 + Extrude — 면 핸들을 밖으로 2칸 끌어 밀어내기.
        CASES.add(new Case("gizmo.drag_extrude", 35,
            () -> { selRegion(35, 1, 2); GuiEditorPackets.op("set", "gold_block"); },   // 3^3, x 1..3
            () -> {
                double[] b = selBounds();
                if (b == null) { LOGGER.warn("[EditorTest] no client selection for drag"); return; }
                double my = (b[1] + b[4]) / 2, mz = (b[2] + b[5]) / 2;
                var handle = new Vec3d(b[3], my, mz);
                var camera = new Vec3d(b[3], my, mz - 12);
                var st = EditorState.get();
                String prevTool = st.builderTool;
                st.builderTool = "extrude";
                try {
                    simulateHandleDrag(true, handle, new Vec3d(1, 0, 0), 2, camera);
                } finally {
                    st.builderTool = prevTool;
                }
            },
            () -> {
                int gold = countOf(MC, 35, "minecraft:gold_block");
                boolean reached = isBlock(regionMin(35).add(5, 2, 2), "minecraft:gold_block");
                return (gold == 45 && reached)
                    ? "PASS dragging the face out 2 extruded it (45 = 27 + 9x2)"
                    : "FAIL gold=" + gold + " reached=" + reached;
            }, 2));

        // 도구 없는 기즈모 — 이동·변형 도구를 고르지 않아도 뷰포트에서 바로: 화살표를 끌면 블록이 옮겨지고(선택 상자만이
        //     아니라), 끝나면 모드가 다시 비어 있다. 고리도 보인다.
        CASES.add(new Case("gizmo.no_tool_drag_moves", 218,
            () -> {
                GuiEditorPackets.selectPos(1, regionMin(218).add(7, 1, 1));
                GuiEditorPackets.selectPos(2, regionMin(218).add(9, 3, 3));   // x 7..9
                GuiEditorPackets.op("set", "gold_block");
            },
            () -> {
                double[] b = selBounds();
                if (b == null) { LOGGER.warn("[EditorTest] no client selection for drag"); return; }
                double cx = (b[0] + b[3]) / 2, cy = (b[1] + b[4]) / 2, cz = (b[2] + b[5]) / 2;
                double xLen = Math.max(1.2, (b[3] - b[0]) / 2 + 0.8);
                var st = EditorState.get();
                st.deactivateActiveTool();
                st.builderTool = "";
                gizmoNoToolRings = SelectionGrabHandler.ringsShown() && SelectionGrabHandler.arrowsShown();
                simulateHandleDrag(false, new Vec3d(cx + xLen, cy, cz), new Vec3d(1, 0, 0), -4, new Vec3d(cx, cy, cz - 12));
                gizmoModeAfter = st.builderTool;
            },
            () -> {
                boolean movedWest = isBlock(regionMin(218).add(4, 2, 2), "minecraft:gold_block");
                boolean vacated = !isBlock(regionMin(218).add(8, 2, 2), "minecraft:gold_block");
                boolean ok = movedWest && vacated && gizmoNoToolRings && "".equals(gizmoModeAfter);
                return (ok ? "PASS with no tool picked the arrow moved the blocks 4 west; rings and arrows both shown; the mode went back to none"
                    : "FAIL movedWest=" + movedWest + " vacated=" + vacated + " rings+arrows=" + gizmoNoToolRings + " mode after='" + gizmoModeAfter + "'");
            }, 2));

        // 도구 없는 기즈모 — 면을 밖으로 2칸 끌면 밀어내기(선택 도구가 켜져 있을 때만 상자 크기 조절).
        CASES.add(new Case("gizmo.no_tool_face_extrudes", 219,
            () -> { selRegion(219, 1, 2); GuiEditorPackets.op("set", "gold_block"); },   // 3^3, x 1..3
            () -> {
                double[] b = selBounds();
                if (b == null) { LOGGER.warn("[EditorTest] no client selection for drag"); return; }
                double my = (b[1] + b[4]) / 2, mz = (b[2] + b[5]) / 2;
                var st = EditorState.get();
                st.deactivateActiveTool();
                st.builderTool = "";
                simulateHandleDrag(true, new Vec3d(b[3], my, mz), new Vec3d(1, 0, 0), 2, new Vec3d(b[3], my, mz - 12));
            },
            () -> {
                int gold = countOf(MC, 219, "minecraft:gold_block");
                boolean reached = isBlock(regionMin(219).add(5, 2, 2), "minecraft:gold_block");
                return (gold == 45 && reached)
                    ? "PASS with no tool picked the face dragged out 2 extruded it (45 = 27 + 9x2)"
                    : "FAIL gold=" + gold + " reached=" + reached;
            }, 2));

        // 도구 없는 기즈모 — Alt 를 누른 채 화살표를 상자 길이만큼 끌면 한 벌 쌓인다.
        CASES.add(new Case("gizmo.alt_drag_stacks", 220,
            () -> { selRegion(220, 1, 2); GuiEditorPackets.op("set", "gold_block"); },   // 3^3, x 1..3
            () -> {
                double[] b = selBounds();
                if (b == null) { LOGGER.warn("[EditorTest] no client selection for drag"); return; }
                double cx = (b[0] + b[3]) / 2, cy = (b[1] + b[4]) / 2, cz = (b[2] + b[5]) / 2;
                double xLen = Math.max(1.2, (b[3] - b[0]) / 2 + 0.8);
                var st = EditorState.get();
                st.deactivateActiveTool();
                st.builderTool = "";
                SelectionGrabHandler.testAlt = true;
                try {
                    simulateHandleDrag(false, new Vec3d(cx + xLen, cy, cz), new Vec3d(1, 0, 0), 3, new Vec3d(cx, cy, cz - 12));
                } finally {
                    SelectionGrabHandler.testAlt = false;
                }
            },
            () -> {
                int gold = countOf(MC, 220, "minecraft:gold_block");
                boolean copy = isBlock(regionMin(220).add(5, 2, 2), "minecraft:gold_block");
                return (gold == 54 && copy)
                    ? "PASS Alt held, the arrow dragged a box's length stacked one copy east (54 = 27 x 2)"
                    : "FAIL gold=" + gold + " copy at +3=" + copy;
            }, 2));

        // 기즈모 메뉴 — X 화살표 위에서 우클릭한 자리에 메뉴가 열리고, "뒤집기"를 누르면 블록이 X 축으로 뒤집힌다
        //     (금은 서쪽 끝, 흙은 동쪽 끝 → 서로 자리를 바꾼다).
        CASES.add(new Case("gizmo.menu_flip", 221,
            () -> {
                GuiEditorPackets.selectPos(1, regionMin(221).add(1, 1, 1));
                GuiEditorPackets.selectPos(2, regionMin(221).add(1, 3, 3));
                GuiEditorPackets.op("set", "gold_block");
                GuiEditorPackets.selectPos(1, regionMin(221).add(3, 1, 1));
                GuiEditorPackets.selectPos(2, regionMin(221).add(3, 3, 3));
                GuiEditorPackets.op("set", "dirt");
                GuiEditorPackets.selectPos(1, regionMin(221).add(1, 1, 1));
                GuiEditorPackets.selectPos(2, regionMin(221).add(3, 3, 3));
            },
            () -> {
                gizmoMenuSeen = "";
                double[] b = selBounds();
                if (b == null) { gizmoMenuSeen = "no selection"; return; }
                double cx = (b[0] + b[3]) / 2, cy = (b[1] + b[4]) / 2, cz = (b[2] + b[5]) / 2;
                double xLen = Math.max(1.2, (b[3] - b[0]) / 2 + 0.8);
                var st = EditorState.get();
                st.deactivateActiveTool();
                st.builderTool = "";
                Vec3d camera = new Vec3d(cx, cy, cz - 12), handle = new Vec3d(cx + xLen, cy, cz);
                try {
                    ViewportRaycastManager.setTestRay(camera, handle.subtract(camera).normalize());
                    boolean on = SelectionGrabHandler.onHandle();
                    String[] t = SelectionGrabHandler.handleTarget();
                    gizmoMenuSeen += "on handle " + on + " " + t[0] + " " + t[1] + "; ";
                    boolean bar = findById(Component.class, "viewport.selection_context_bar") != null;
                    gizmoMenuSeen += "bar " + bar + "; ";
                    if (findById(Component.class, "vp.sel.flip") instanceof ButtonComponent btn) btn.onPress();
                } finally {
                    ViewportRaycastManager.setTestRay(null, null);
                }
            },
            () -> {
                boolean goldEast = isBlock(regionMin(221).add(3, 2, 2), "minecraft:gold_block");
                boolean dirtWest = isBlock(regionMin(221).add(1, 2, 2), "minecraft:dirt");
                boolean ok = goldEast && dirtWest && gizmoMenuSeen.equals("on handle true x east; bar true; ");
                return (ok ? "PASS ViewportSelectionBar flip swapped the gold and dirt ends: "
                    : "FAIL goldEast=" + goldEast + " dirtWest=" + dirtWest + " ") + gizmoMenuSeen;
            }, 3));

        // 자유 에디터 카메라(F4) — 켜면 "활성화" 안내가 떴지만 GUI 믹스인 설정이 등록조차 안 돼
        //     실제 화면 카메라는 그대로였다. 켜고 15칸 위로 날린 뒤: 화면 카메라가 따라가고,
        //     플레이어 몸은 제자리여야 한다.
        SelectionViewportCases.add(CASES);
    }

    /** Where viewport.cursor_ray_on_cursor puts the cursor (window pixels), its tries, and what it measured. */
    public static double rayPx, rayPy;
    public static int rayRetries;
    public static String rayResult;
    public static boolean rayInterfered;

    public interface Send { void run() throws ReflectiveOperationException; }

    /** Harness cursor moves that did not take (for failure lines), and the last one. */
    public static int cursorMisses;
    public static String lastMiss = "";

    public static String gateDiag() {
        return " [gate blocked " + InputGate.blocked + " passed "
            + InputGate.passed + " cursor misses " + cursorMisses + " " + lastMiss
            + " focused " + MC.isWindowFocused() + "]";
    }

    /** The harness's own input event: let through while the real mouse and keyboard are left out (InputGate). */
    public static void injectInput(Send send) throws ReflectiveOperationException {
        ReflectiveOperationException[] err = new ReflectiveOperationException[1];
        InputGate.inject(() -> {
            try {
                send.run();
            } catch (ReflectiveOperationException e) {
                err[0] = e;
            }
        });
        if (err[0] != null) throw err[0];
    }

    /** Moves the cursor the way a real mouse event does (Minecraft's own handler), and starts the frame count. */
    public static void moveCursor(double px, double py) {
        try {
            var m = Mouse.class.getDeclaredMethod("onCursorPos", long.class, double.class, double.class);
            m.setAccessible(true);
            injectInput(() -> m.invoke(MC.mouse, MC.getWindow().getHandle(), px, py));
            if (Math.abs(MC.mouse.getX() - px) > 0.5 || Math.abs(MC.mouse.getY() - py) > 0.5) {
                cursorMisses++;
                lastMiss = String.format(Locale.ROOT, "%.0f,%.0f->%.0f,%.0f", px, py, MC.mouse.getX(), MC.mouse.getY());
            }
        } catch (ReflectiveOperationException e) {
            throw new RuntimeException(e);
        }
        rayFramesAt = worldFrames;
    }

    /** The cursor ray against the last world frame's projection, as the case's result line. */
    public static String measureCursorRay() {
        double gx = MC.mouse.getX() * MC.getWindow().getScaledWidth() / MC.getWindow().getWidth();
        double gy = MC.mouse.getY() * MC.getWindow().getScaledHeight() / MC.getWindow().getHeight();
        Vec3d ray = ViewportRaycastManager.getCurrentRayDirection();
        String out;
        if (ray == null || !ViewportRaycastManager.isCursorInViewport()) {
            String where = "?";
            if (MC.currentScreen instanceof BuildPaliOwoMainScreen scr) {
                var vb = scr.getViewportBounds();
                where = String.format(Locale.ROOT, "viewport %d,%d %dx%d, dim=%s anyModal=%s",
                    vb.x, vb.y, vb.width, vb.height, scr.getModalCoordinator().isModalDimActive(),
                    scr.getModalCoordinator().isAnyModalOpen());
            }
            out = "FAIL no cursor ray (inViewport=" + ViewportRaycastManager.isCursorInViewport() + ") cursor "
                + String.format(Locale.ROOT, "%.2f,%.2f", gx, gy) + " screen "
                + (MC.currentScreen == null ? "none" : MC.currentScreen.getClass().getSimpleName()) + " "
                + MC.getWindow().getScaledWidth() + "x" + MC.getWindow().getScaledHeight() + " scale "
                + MC.getWindow().getScaleFactor() + ", " + where + ", frames since move " + (worldFrames - rayFramesAt)
                + ", moved " + rayMoved;
        } else {
            double[] now = onScreen(ray), old = onScreen(oldCursorRay(gx, gy));
            double err = Math.hypot(now[0] - gx, now[1] - gy), oldErr = Math.hypot(old[0] - gx, old[1] - gy);
            boolean ok = err < 0.3 && (oldErr > 1.0 || Boolean.getBoolean("buildpali.editorTest.rayNoZoom"));
            out = (ok ? "PASS " : "FAIL ") + String.format(Locale.ROOT,
                "cursor at (%.2f, %.2f) GUI, zoom %.1f: the ray lands %.2f units off (old way %.2f off, at %.1f, %.1f)",
                gx, gy, CameraOffsetHelper.getFovMultiplier(), err, oldErr, old[0], old[1]);
        }
        return out;


    }
}

