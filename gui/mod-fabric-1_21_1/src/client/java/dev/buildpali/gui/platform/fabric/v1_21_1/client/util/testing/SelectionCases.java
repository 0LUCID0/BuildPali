package dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing;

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

/**
 * Editor harness cases: Selections, the selection gizmo, the editor camera and the viewport cursor ray.
 * <p>Cases are defined here and run in {@link EditorInteractionTestHarness#RUN_ORDER}; order matters (an
 * undo reaches two steps past its own edits, and some cases consume what the one before left).</p>
 */
final class SelectionCases {

    private SelectionCases() {}

    /** sel.trim_to_blocks: the client selection after the first trim. */
    static double[] trimFirst;
    /** sel.toggleeditwand_report: stepper step, pos2 after the wand-off click, reports before. */
    static int wandStep = -1;
    static BlockPos wandPos2Off = null;
    static int reportsBefore = 0;

    static java.nio.file.Path reportDir() {
        return net.fabricmc.loader.api.FabricLoader.getInstance().getGameDir().resolve("buildpali").resolve("reports");
    }

    static int reportCount() {
        try (var files = java.nio.file.Files.list(reportDir())) {
            return (int) files.count();
        } catch (Exception e) {
            return 0;
        }
    }

    static String newestReport() {
        try (var files = java.nio.file.Files.list(reportDir())) {
            var newest = files.max(java.util.Comparator.comparing(p -> p.getFileName().toString()));
            return newest.isPresent() ? java.nio.file.Files.readString(newest.get()) : "";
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
    static boolean simulateHandleDrag(boolean faceHandle, Vec3d handle,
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
    static boolean gizmoNoToolRings;
    static String gizmoModeAfter = "", gizmoMenuSeen = "";
    static double camSpeedWas = 1.0;
    static int camWait;
    static float rayZoomWas = 1f;

    /** Where a camera-relative direction lands on screen in the last world frame, in GUI units ({x, y}). */
    static double[] onScreen(Vec3d dir) {
        org.joml.Vector4f v = new org.joml.Vector4f((float) dir.x, (float) dir.y, (float) dir.z, 1f);
        worldView.transform(v);
        worldProj.transform(v);
        double ndcX = v.x / v.w, ndcY = v.y / v.w;
        int sw = MC.getWindow().getScaledWidth(), sh = MC.getWindow().getScaledHeight();
        return new double[]{(ndcX + 1) / 2 * sw, (1 - ndcY) / 2 * sh};
    }

    /** The cursor ray the way it was made before 09-28: the FOV setting and the int GUI coordinates. */
    static Vec3d oldCursorRay(double guiX, double guiY) {
        int sw = MC.getWindow().getScaledWidth(), sh = MC.getWindow().getScaledHeight();
        double ndcX = 2.0 * Math.floor(guiX) / sw - 1.0, ndcY = 1.0 - 2.0 * Math.floor(guiY) / sh;
        double tan = Math.tan(Math.toRadians(MC.options.getFov().getValue() * 0.5));
        org.joml.Vector3f d = new org.joml.Vector3f((float) (ndcX * tan * sw / sh), (float) (ndcY * tan), -1f);
        MC.gameRenderer.getCamera().getRotation().transform(d);
        d.normalize();
        return new Vec3d(d.x, d.y, d.z);
    }

    /** Block-bounds extents of the client's selection: {minX,minY,minZ,maxX+1,maxY+1,maxZ+1}. */
    static double[] selBounds() {
        var st = EditorState.get();
        if (st.selectionPos1 == null || st.selectionPos2 == null) return null;
        BlockPos a = st.selectionPos1, b = st.selectionPos2;
        return new double[]{
            Math.min(a.getX(), b.getX()), Math.min(a.getY(), b.getY()), Math.min(a.getZ(), b.getZ()),
            Math.max(a.getX(), b.getX()) + 1.0, Math.max(a.getY(), b.getY()) + 1.0, Math.max(a.getZ(), b.getZ()) + 1.0};
    }

    /** Where the player stood when camera.editor_cam_moves_view switched the free camera on. */
    static Vec3d camPlayerStart = Vec3d.ZERO;

    /** camera.t_teleports_player: where 'T' should put the player. */
    static Vec3d camTpTarget = Vec3d.ZERO;

    /** viewport.cursor_ray_on_cursor: whether its act found the editor screen and moved the cursor. */
    static boolean rayMoved = false;

    /**
     * builder.ghosts_match: each structure's corner in the region, the op ("rotate_sel" / "flip_sel" / "extrude_sel"),
     * its amount and its axis or direction. Each structure is 3 x 2 x 2: east-facing bottom stairs, an x log, an
     * up-facing observer, a bottom slab.
     */
    static final Object[][] BUILDER_GHOSTS = {
        {new int[]{1, 1, 1}, "rotate_sel", 90, "x"},
        {new int[]{6, 1, 1}, "rotate_sel", 90, "z"},
        {new int[]{1, 1, 6}, "rotate_sel", 90, "y"},
        {new int[]{6, 1, 6}, "flip_sel", 1, "y"},
        {new int[]{1, 7, 1}, "extrude_sel", 2, "east"},
        {new int[]{6, 7, 6}, "rotate_sel", 30, "y"},          // any angle: resampled, cell by cell as the ghost
        {new int[]{6, 7, 1}, "rotate_sel", 22.5, "x"}};       // and a fraction, sent as text
    static final String[][] BUILDER_BLOCKS = {
        {"0,0,0", "oak_stairs[facing=east,half=bottom]"}, {"2,0,0", "oak_log[axis=x]"},
        {"0,1,1", "observer[facing=up]"}, {"2,1,1", "stone_slab[type=bottom]"}};
    static int builderStep, builderAt;
    /** -PeditorTestFlag=builderShots: the structure whose ghost is on screen (-1 none), and whether the camera was on. */
    static int builderShot = -1;
    static boolean builderShotCam;
    static String builderSeen = "";
    /** Each structure's predicted cells (world position to state) and box {min, max} after its op. */
    static final java.util.List<java.util.Map<BlockPos, net.minecraft.block.BlockState>> builderPredicted = new java.util.ArrayList<>();
    static final java.util.List<BlockPos[]> builderBox = new java.util.ArrayList<>();

    /** gizmo.ring_rotate: its step, ticks in it, what it saw, the turn the ring took, the cells predicted. */
    static int ringStep, ringAt;
    static String ringSeen = "";
    static double ringDegrees = Double.NaN;
    static java.util.Map<BlockPos, net.minecraft.block.BlockState> ringPredicted = new java.util.HashMap<>();

    /** camera.chunks_follow_camera: step, ticks, the camera's chunk, the player's, what it saw. */
    static int ccStep, ccTicks;
    static net.minecraft.util.math.ChunkPos ccCam, ccPlayer;
    static String ccSeen = "";

    /** viewport.reach_and_zoom: step, ticks, what it saw, the block under the cursor before the zoom. */
    static int rzStep, rzTicks;
    static String rzSeen = "";
    static BlockPos rzBefore;
    static double[] rzMouse;
    static Vec3d rzBeforeDir;

    static void add(List<Case> CASES) {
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
                    if (MC.currentScreen instanceof BuildPaliOwoMainScreen scr) scr.modals().openGizmoMenu(100, 80);
                } finally {
                    ViewportRaycastManager.setTestRay(null, null);
                }
                boolean open = findById(io.wispforest.owo.ui.core.Component.class, "gizmo.menu") != null;
                gizmoMenuSeen += "menu " + open + "; ";
                if (findById(io.wispforest.owo.ui.core.Component.class, "gizmo.menu.flip") instanceof io.wispforest.owo.ui.component.ButtonComponent btn) btn.onPress();
                gizmoMenuSeen += "closed " + (findById(io.wispforest.owo.ui.core.Component.class, "gizmo.menu") == null);
            },
            () -> {
                boolean goldEast = isBlock(regionMin(221).add(3, 2, 2), "minecraft:gold_block");
                boolean dirtWest = isBlock(regionMin(221).add(1, 2, 2), "minecraft:dirt");
                boolean ok = goldEast && dirtWest && gizmoMenuSeen.equals("on handle true x east; menu true; closed true");
                return (ok ? "PASS a right click on the +X arrow opened the selection's menu; its flip swapped the gold and dirt ends: "
                    : "FAIL goldEast=" + goldEast + " dirtWest=" + dirtWest + " ") + gizmoMenuSeen;
            }, 3));

        // 자유 에디터 카메라(F4) — 켜면 "활성화" 안내가 떴지만 GUI 믹스인 설정이 등록조차 안 돼
        //     실제 화면 카메라는 그대로였다. 켜고 15칸 위로 날린 뒤: 화면 카메라가 따라가고,
        //     플레이어 몸은 제자리여야 한다.
        // 카메라를 따라오는 청크 — 에디터 카메라를 플레이어에게서 700블록 떨어진 곳으로 옮기면 그곳 청크가 클라이언트에
        //     와서(뷰포트가 비지 않는다, 스크린샷) 플레이어의 청크는 서버에 남아 있고, 카메라를 끄면 청크가 플레이어에게
        //     돌아온다(카메라 쪽은 내려간다).
        // 뷰포트 거리와 정밀 줌 — 닿는 거리는 렌더 거리와 "블록이 1.5픽셀" 거리 중 짧은 쪽이고, 줌(3배)이면 늘어난다. 기즈모 손잡이는
        //     거리에 비례해 커져 화면 크기가 같다. 에디터 카메라에서 정밀 줌을 누르고 있으면 커서 밑 블록이 커서 밑에 남고, 떼면 원래대로.
        CASES.add(new Case("viewport.reach_and_zoom", 80,
            () -> {
                rzStep = 0;
                rzTicks = 0;
                rzSeen = "";
            },
            () -> {
                var in = dev.buildpali.gui.platform.fabric.v1_21_1.client.input.InteractionReach.class;
                double reach = dev.buildpali.gui.platform.fabric.v1_21_1.client.input.InteractionReach.reach();
                double render = dev.buildpali.gui.platform.fabric.v1_21_1.client.input.InteractionReach.renderBlocks();
                double px = dev.buildpali.gui.platform.fabric.v1_21_1.client.input.InteractionReach.pixelReach();
                rzSeen += String.format(java.util.Locale.ROOT, "reach %.0f = min(render %.0f, 1.5px %.0f (at least 160));", reach, render, px);
                BlockPos p1 = new BlockPos(0, 100, 0), p2 = new BlockPos(2, 102, 2);
                double nearTip = dev.buildpali.gui.platform.fabric.v1_21_1.client.gizmo.GizmoLayout.of(p1, p2, new Vec3d(1.5, 101.5, -10)).arrowTip();
                double farTip = dev.buildpali.gui.platform.fabric.v1_21_1.client.gizmo.GizmoLayout.of(p1, p2, new Vec3d(1.5, 101.5, -100)).arrowTip();
                rzSeen += String.format(java.util.Locale.ROOT, " arrow %.2f at 10, %.2f at 100;", nearTip, farTip);
                EditorCameraManager.enable(MC);
                EditorCameraManager.setView(MC.player.getEyePos().add(0, 6, 0), -90f, 60f);
            },
            () -> { },
            () -> {
                rzTicks++;
                switch (rzStep) {
                    case 0 -> {   // the cursor off the middle, on the ground below: what it is on
                        if (rzTicks < 10) return false;
                        var bounds = MC.currentScreen instanceof BuildPaliOwoMainScreen scr ? scr.getViewportBounds() : null;
                        int w = MC.getWindow().getScaledWidth(), h = MC.getWindow().getScaledHeight();
                        double mx = bounds != null ? bounds.x + bounds.width * 0.7 : w * 0.7, my = bounds != null ? bounds.y + bounds.height * 0.65 : h * 0.65;
                        ViewportRaycastManager.update(MC, mx, my, w, h, bounds);
                        var hit = ViewportRaycastManager.getCurrentHit();
                        rzBefore = hit == null ? null : hit.getBlockPos();
                        Vec3d rd = ViewportRaycastManager.getCurrentRayDirection();
                        rzBeforeDir = rd;
                        rzSeen += " before " + (hit == null ? "none" : hit.getType()) + ";";
                        rzSeen += " before " + rzBefore + String.format(java.util.Locale.ROOT, " ray %.1f/%.1f cam %.1f/%.1f;",
                            Math.toDegrees(Math.atan2(-rd.x, rd.z)), Math.toDegrees(-Math.asin(rd.y)), EditorCameraManager.getYaw(1f), EditorCameraManager.getPitch(1f));
                        rzMouse = new double[]{ mx, my, w, h };
                        // the real cursor overwrites a synthetic one every frame: the zoom is told where it is
                        dev.buildpali.gui.platform.fabric.v1_21_1.client.camera.PrecisionZoom.setHeldForTest(true, 2.0 * mx / w - 1.0, 1.0 - 2.0 * my / h);
                    }
                    case 1 -> {   // zoomed: the reach grew, the same block under the cursor
                        if (rzTicks < 20) return false;
                        var bounds = MC.currentScreen instanceof BuildPaliOwoMainScreen scr ? scr.getViewportBounds() : null;
                        ViewportRaycastManager.update(MC, rzMouse[0], rzMouse[1], (int) rzMouse[2], (int) rzMouse[3], bounds);
                        var hit = ViewportRaycastManager.getCurrentHit();
                        BlockPos now = hit == null ? null : hit.getBlockPos();
                        double px = dev.buildpali.gui.platform.fabric.v1_21_1.client.input.InteractionReach.pixelReach();
                        // the same direction under the cursor (the block may differ: zoomed, the ray reaches further)
                        Vec3d after = ViewportRaycastManager.getCurrentRayDirection();
                        double turned = Math.toDegrees(Math.acos(Math.max(-1, Math.min(1, after.normalize().dotProduct(rzBeforeDir.normalize())))));
                        rzSeen += String.format(java.util.Locale.ROOT, " zoomed: fov %.1f, 1.5px reach %.0f, under the cursor %s, %s (%.2f degrees off);",
                            dev.buildpali.gui.platform.fabric.v1_21_1.client.input.InteractionReach.fov(), px, now,
                            turned < 0.5 ? "same direction" : "moved", turned);
                        screenshot("editor-test-precision-zoom.png");
                        dev.buildpali.gui.platform.fabric.v1_21_1.client.camera.PrecisionZoom.setHeldForTest(false);
                    }
                    case 2 -> {
                        if (rzTicks < 15) return false;
                        rzSeen += " released: zoom " + dev.buildpali.gui.platform.fabric.v1_21_1.client.camera.CameraOffsetHelper.getFovMultiplier()
                            + ", pitch " + Math.round(EditorCameraManager.getPitch(1f));
                        return true;
                    }
                    default -> { return true; }
                }
                rzStep++;
                rzTicks = 0;
                return false;
            },
            () -> {
                dev.buildpali.gui.platform.fabric.v1_21_1.client.camera.PrecisionZoom.setHeldForTest(false);
                if (EditorCameraManager.isActive()) EditorCameraManager.disable(MC);
                java.util.regex.Matcher m = java.util.regex.Pattern.compile("reach (\\d+) = min\\(render (\\d+), 1.5px (\\d+) \\(at least 160\\)\\);").matcher(rzSeen);
                boolean reachOk = m.find() && Integer.parseInt(m.group(1)) == Math.min(Integer.parseInt(m.group(2)), Math.max(160, Integer.parseInt(m.group(3))));
                java.util.regex.Matcher a = java.util.regex.Pattern.compile("arrow ([0-9.]+) at 10, ([0-9.]+) at 100").matcher(rzSeen);
                boolean arrowOk = a.find() && Double.parseDouble(a.group(2)) > Double.parseDouble(a.group(1)) * 5;
                boolean zoomOk = rzSeen.contains("same direction") && rzSeen.contains("released: zoom 1.0, pitch 60");
                return (reachOk && arrowOk && zoomOk ? "PASS reach is the shorter of render and 1.5 px, the gizmo grows with distance, the zoom kept the cursor on the same spot: "
                    : "FAIL reach " + reachOk + " arrow " + arrowOk + " zoom " + zoomOk + ": ") + rzSeen;
            }, 0));

        CASES.add(new Case("camera.chunks_follow_camera", 80,
            () -> {
                ccStep = 0;
                ccTicks = 0;
                ccSeen = "";
            },
            () -> {
                EditorCameraManager.enable(MC);
                EditorCameraManager.setView(MC.player.getEyePos(), -90f, 50f);
            },
            () -> { },
            () -> {
                ccTicks++;
                var cm = MC.world.getChunkManager();
                switch (ccStep) {
                    case 0 -> {   // the control: the camera at the player draws the grid; then 700 blocks off
                        if (ccTicks < 20) return false;
                        ccSeen += "near: " + MC.worldRenderer.getChunksDebugString().split(" \\(")[0] + ";";
                        screenshot("editor-test-camera-near.png");
                        Vec3d eye = MC.player.getEyePos().add(700, 0, 0);
                        EditorCameraManager.setView(eye, -90f, 50f);
                        ccCam = new net.minecraft.util.math.ChunkPos(BlockPos.ofFloored(eye));
                        ccPlayer = MC.player.getChunkPos();
                    }
                    case 1 -> {   // the camera's chunk arrives; the camera comes down over the ground there
                        if (!cm.isChunkLoaded(ccCam.x, ccCam.z) && ccTicks < 300) return false;
                        boolean kept = onServer(sv -> sv.getOverworld().isChunkLoaded(ccPlayer.x, ccPlayer.z), false);
                        ccSeen += " camera chunk " + cm.isChunkLoaded(ccCam.x, ccCam.z) + " after " + ccTicks + " ticks, player chunk kept on the server " + kept + ";";
                        Vec3d eye = EditorCameraManager.getPos();
                        int gx = (int) Math.floor(eye.x), gz = (int) Math.floor(eye.z);
                        int ground = onServer(sv -> sv.getOverworld().getTopY(net.minecraft.world.Heightmap.Type.WORLD_SURFACE, gx, gz), 80);
                        EditorCameraManager.setView(new Vec3d(eye.x, ground + 25, eye.z), -90f, 50f);
                    }
                    case 2 -> {
                        if (ccTicks < 60) return false;   // the meshes built
                        ccSeen += " far: " + MC.worldRenderer.getChunksDebugString().split(" \\(")[0] + ";";
                        screenshot("editor-test-camera-chunks.png");
                        EditorCameraManager.disable(MC);
                    }
                    case 3 -> {   // back to the player
                        boolean back = cm.isChunkLoaded(ccPlayer.x, ccPlayer.z) && !cm.isChunkLoaded(ccCam.x, ccCam.z);
                        if (!back && ccTicks < 300) return false;
                        ccSeen += " off: player chunk " + cm.isChunkLoaded(ccPlayer.x, ccPlayer.z) + ", camera chunk dropped " + !cm.isChunkLoaded(ccCam.x, ccCam.z);
                        return true;
                    }
                    default -> { return true; }
                }
                ccStep++;
                ccTicks = 0;
                return false;
            },
            () -> {
                if (EditorCameraManager.isActive()) EditorCameraManager.disable(MC);
                // drawn: "C: 4899/101400" - the sections drawn of all, near and far
                java.util.regex.Matcher far = java.util.regex.Pattern.compile("far: C: (\\d+)/").matcher(ccSeen);
                int farDrawn = far.find() ? Integer.parseInt(far.group(1)) : 0;
                boolean ok = ccSeen.contains(" camera chunk true") && ccSeen.contains("player chunk kept on the server true;")
                    && farDrawn > 0 && ccSeen.endsWith(" off: player chunk true, camera chunk dropped true");
                return (ok ? "PASS the camera 700 blocks off got its chunks and drew them, the player's stayed loaded, turning it off brought them back: "
                    : "FAIL ") + ccSeen;
            }, 0));

        CASES.add(new Case("camera.editor_cam_moves_view", 80,
            () -> {},
            () -> {
                camPlayerStart = MC.player.getPos();
                camSpeedWas = EditorState.get().flightSpeed;
                EditorState.get().flightSpeed = 1.0;   // the saved speed drifts with the scroll cases before this
                EditorCameraManager.enable(MC);
                EditorCameraManager
                        .moveFlight(false, false, false, false, true, false, false, 1.0f);   // straight up
                camWait = 0;
            },
            () -> { },
            () -> {   // one push flies far on an idle client and 1.4 blocks on a busy one: keep pushing until it is up
                double climbed = MC.gameRenderer.getCamera().getPos().y - MC.player.getEyePos().y;
                if (climbed > 5) return true;
                EditorCameraManager.moveFlight(false, false, false, false, true, false, false, 1.0f);
                return ++camWait > 200;
            },
            () -> {
                var cam = MC.gameRenderer.getCamera().getPos();
                var want = EditorCameraManager.getInterpolatedPos(1f);
                double rise = cam.y - MC.player.getEyePos().y;
                double playerMoved = MC.player.getPos().distanceTo(camPlayerStart);
                EditorCameraManager.disable(MC);
                EditorState.get().flightSpeed = camSpeedWas;
                boolean follows = cam.distanceTo(want) < 0.5 && rise > 5;
                return (follows && playerMoved < 0.5)
                    ? "PASS the free camera flew " + String.format("%.1f", rise) + " blocks up and the view went with it; the player stayed"
                    : "FAIL camera " + cam + " editor camera " + want + " rise=" + String.format("%.1f", rise)
                        + " playerMoved=" + String.format("%.2f", playerMoved) + " (rise 0 = the camera mixin is not applied)";
            }, 0));

        // 마법 선택 — 클릭한 블록과 이어진 같은 블록만. 금 5칸짜리 ㄱ자(상자 3x3 중 4칸은 빈칸)를
        //     고른 뒤 다이아로 채우면 5칸만 바뀌어야 한다. 예전 /bp sel fuzzy 는 이어진 블록을 찾고도
        //     상자만 선택으로 남겨 9칸을 채웠다. 도구를 켜고 화면 클릭 경로로 누른다.
        CASES.add(new Case("selection.magic_select_exact", 81,
            () -> {
                GuiEditorPackets.selectPos(1, regionMin(81).add(1, 1, 1));
                GuiEditorPackets.selectPos(2, regionMin(81).add(3, 1, 1));
                GuiEditorPackets.op("set", "gold_block");                        // ——
            },
            () -> {
                GuiEditorPackets.selectPos(1, regionMin(81).add(3, 2, 1));
                GuiEditorPackets.selectPos(2, regionMin(81).add(3, 3, 1));
                GuiEditorPackets.op("set", "gold_block");                        //   |  → an L of 5
                teleportLooking(regionMin(81).add(2, 3, -5), 0f, 15f);            // facing the L, for the screenshot
            },
            () -> {
                // the deselect button first: the camera now faces the old selection, and a click on
                // its gizmo handle would (rightly) grab the gizmo instead of reaching the tool
                SelectionCommandHelper.sendClearSelectionCommand();
                EditorState.get().activateMagicSelectTool();
                BlockPos r = regionMin(81);
                ViewportRaycastManager.setTestRay(
                        new Vec3d(r.getX() + 1.5, r.getY() + 10, r.getZ() + 1.5),
                        new Vec3d(0, -1, 0));          // top of the L's end, +(1,1,1)
                try {
                    double cx = MC.currentScreen.width / 2.0, cy = MC.currentScreen.height / 2.0;
                    MC.currentScreen.mouseClicked(cx, cy, 0);
                    MC.currentScreen.mouseReleased(cx, cy, 0);
                } finally {
                    ViewportRaycastManager.setTestRay(null, null);
                }
                GuiEditorPackets.op("set", "diamond_block");                      // after the select packet
            },
            () -> isBlock(regionMin(81).add(3, 3, 1), "minecraft:gold_block"),
            () -> {
                screenshot("editor-test-magic.png");
                EditorState.get().deactivateActiveTool();
                int diamond = countOf(MC, 81, "minecraft:diamond_block");
                int gold = countOf(MC, 81, "minecraft:gold_block");
                boolean gapsEmpty = MC.world.getBlockState(regionMin(81).add(1, 2, 1)).isAir()
                        && MC.world.getBlockState(regionMin(81).add(2, 3, 1)).isAir();
                // the viewport shows the selected blocks, not their box
                int shape = SelectionShapeStore.size();
                boolean shapeRight = shape == 5
                        && SelectionShapeStore.contains(regionMin(81).add(3, 3, 1))
                        && !SelectionShapeStore.contains(regionMin(81).add(1, 2, 1));
                return (diamond == 5 && gold == 0 && gapsEmpty && shapeRight)
                    ? "PASS magic select took exactly the 5 connected gold blocks (the viewport shows those 5);"
                        + " the 4 empty cells of their box stayed empty"
                    : "FAIL diamond=" + diamond + " gold=" + gold + " gapsEmpty=" + gapsEmpty + " clientShape=" + shape
                        + " (9 diamond = the box was selected, not the blocks)";
            }, 3));

        // 자유 카메라 'T' — 카메라 자리로 플레이어를 옮기는 키가 없는 /bp tp 를 채팅에 보냈다.
        //     이제 teleport 패킷(서버가 플레이어의 /tp 로 실행): 카메라를 띄우고 T, 서버 쪽 플레이어가
        //     카메라 칸에 있어야 한다. 끝나면 제자리로.
        CASES.add(new Case("camera.t_teleports_player", 87,
            () -> {},
            () -> {
                camPlayerStart = MC.player.getPos();
                onServer(server -> {
                    ServerPlayerEntity sp = server.getPlayerManager().getPlayer(MC.player.getUuid());
                    if (sp != null) { sp.getAbilities().flying = true; sp.sendAbilitiesUpdate(); }
                    return true;
                }, false);
                EditorCameraManager.enable(MC);
                EditorCameraManager
                        .moveFlight(false, false, false, false, true, false, false, 1.0f);   // up
            },
            () -> {
                var cam = EditorCameraManager.getInterpolatedPos(1f);
                camTpTarget = new Vec3d(Math.floor(cam.x) + 0.5, Math.floor(cam.y), Math.floor(cam.z) + 0.5);
                EditorCameraManager.teleportPlayerToCamera(MC);
            },
            () -> {
                Vec3d got = onServer(server -> {
                    ServerPlayerEntity sp = server.getPlayerManager().getPlayer(MC.player.getUuid());
                    return sp == null ? Vec3d.ZERO : sp.getPos();
                }, Vec3d.ZERO);
                EditorCameraManager.disable(MC);
                double off = got.distanceTo(camTpTarget);
                double rose = camTpTarget.y - camPlayerStart.y;
                teleportLooking(BlockPos.ofFloored(camPlayerStart), 0f, 0f);   // back where it stood
                return (off < 0.6 && rose > 3)
                    ? "PASS T moved the player " + String.format(java.util.Locale.ROOT, "%.1f", rose) + " blocks up to the free camera"
                    : "FAIL player at " + got + " camera spot " + camTpTarget + " (off " + String.format(java.util.Locale.ROOT, "%.2f", off)
                        + "; unmoved = the teleport never ran)";
            }, 0));

        // 올가미 — /bp sel lasso 는 점을 모으고 "다각형 안에만 적용" 이라 했지만 어떤 편집도 그 점을
        //     읽지 않았다. 이제 올가미가 선택 영역이 된다: 세 점 삼각형을 금으로 채우면 대각선까지의
        //     45칸만 금이고, 삼각형 밖 모서리는 비어 있다.
        CASES.add(new Case("selection.lasso_triangle", 93,
            () -> {},
            () -> {
                BlockPos r = regionMin(93);
                GuiEditorPackets.lasso(java.util.List.of(r.add(1, 1, 1), r.add(9, 1, 1), r.add(1, 1, 9)), r.getY() + 1, r.getY() + 1);
                GuiEditorPackets.op("set", "gold_block");
            },
            () -> {
                BlockPos r = regionMin(93);
                int gold = 0;
                for (int x = 0; x < REGION; x++) for (int z = 0; z < REGION; z++) {
                    if (serverHas(r.add(x, 1, z), "minecraft:gold_block")) gold++;
                }
                boolean corners = serverHas(r.add(1, 1, 1), "minecraft:gold_block") && serverHas(r.add(9, 1, 1), "minecraft:gold_block")
                        && serverHas(r.add(1, 1, 9), "minecraft:gold_block");
                boolean diagonal = serverHas(r.add(5, 1, 5), "minecraft:gold_block");
                boolean outside = !serverHas(r.add(8, 1, 8), "minecraft:gold_block");
                return (gold == 45 && corners && diagonal && outside)
                    ? "PASS the lasso triangle was the selection: 45 blocks up to the diagonal, the corner past it untouched"
                    : "FAIL gold=" + gold + " (want 45) corners=" + corners + " diagonal=" + diagonal + " outsideEmpty=" + outside
                        + " (81 = the box was filled: the lasso never reached the edit)";
            }, 1));

        // 선택 거르기 — Axiom 의 Filter Selection. 돌 바닥 3x3 에 흙 두 칸, 그 위 공기까지 고른 뒤
        //     "흙만" 으로 거르고 금으로 채우면 흙 두 칸만 금이 된다.
        CASES.add(new Case("selection.filter_mask", 94,
            () -> {
                BlockPos r = regionMin(94);
                GuiEditorPackets.selectPos(1, r.add(1, 1, 1));
                GuiEditorPackets.selectPos(2, r.add(3, 1, 3));
                GuiEditorPackets.op("set", "stone");
                GuiEditorPackets.selectPos(1, r.add(1, 1, 1));
                GuiEditorPackets.selectPos(2, r.add(1, 1, 1));
                GuiEditorPackets.op("set", "dirt");
                GuiEditorPackets.selectPos(1, r.add(3, 1, 2));
                GuiEditorPackets.selectPos(2, r.add(3, 1, 2));
                GuiEditorPackets.op("set", "dirt");
            },
            () -> {
                BlockPos r = regionMin(94);
                GuiEditorPackets.selectPos(1, r.add(1, 1, 1));
                GuiEditorPackets.selectPos(2, r.add(3, 2, 3));
                GuiEditorPackets.selFilter("dirt");
                GuiEditorPackets.op("set", "gold_block");
            },
            () -> {
                BlockPos r = regionMin(94);
                int gold = 0, stone = 0, air = 0;
                for (int x = 1; x <= 3; x++) for (int z = 1; z <= 3; z++) {
                    if (serverHas(r.add(x, 1, z), "minecraft:gold_block")) gold++;
                    if (serverHas(r.add(x, 1, z), "minecraft:stone")) stone++;
                    if (serverHas(r.add(x, 2, z), "minecraft:air")) air++;
                }
                boolean onDirt = serverHas(r.add(1, 1, 1), "minecraft:gold_block") && serverHas(r.add(3, 1, 2), "minecraft:gold_block");
                return (gold == 2 && onDirt && stone == 7 && air == 9)
                    ? "PASS filtered to the two dirt blocks: only they turned gold; stone and the air above untouched"
                    : "FAIL gold=" + gold + " onDirt=" + onDirt + " stone=" + stone + " (want 7) airAbove=" + air + " (want 9)";
            }, 4));

        // 붓 선택 — Axiom 의 Freehand Select. 돌 바닥 위를 두 번 찍어(첫 번째는 새로, 두 번째는 더하기)
        //     고른 뒤 금으로 채우면 두 구 안의 돌만 금이 되고, 위의 공기와 구 밖의 돌은 그대로다.
        CASES.add(new Case("selection.freehand_paint", 100,
            () -> {
                GuiEditorPackets.selectPos(1, regionMin(100).add(0, 1, 0));
                GuiEditorPackets.selectPos(2, regionMin(100).add(11, 1, 11));
                GuiEditorPackets.op("set", "stone");
            },
            () -> {
                BlockPos r = regionMin(100);
                GuiEditorPackets.selPaint(r.add(3, 1, 3), 2, true);
                GuiEditorPackets.selPaint(r.add(8, 1, 8), 2, false);
                GuiEditorPackets.op("set", "gold_block");
            },
            () -> {
                BlockPos r = regionMin(100);
                int gold = 0, want = 0, air = 0;
                for (int x = 0; x < REGION; x++) for (int z = 0; z < REGION; z++) {
                    int d1 = (x - 3) * (x - 3) + (z - 3) * (z - 3), d2 = (x - 8) * (x - 8) + (z - 8) * (z - 8);
                    boolean inside = d1 <= 4 || d2 <= 4;
                    if (inside) want++;
                    if (serverHas(r.add(x, 1, z), "minecraft:gold_block")) {
                        if (inside) gold++; else gold -= 1000;          // a stray gold block fails it
                    }
                    if (serverHas(r.add(x, 2, z), "minecraft:air")) air++;
                }
                return (gold == want && air == REGION * REGION)
                    ? "PASS two dabs of the selection brush selected exactly the " + want + " stone blocks under them"
                    : "FAIL gold=" + gold + " (want " + want + "; negative = gold outside the dabs) airAbove=" + air;
            }, 2));

        // WorldEdit 의 //trim — 12³ 선택 안에 블록 셋(돌, 금, 돌)이 흩어져 있으면 sel trim 은 선택을
        //     셋을 감싸는 가장 작은 상자(2,3,4)~(7,5,9)로 줄이고, sel trim gold_block 은 금 한 칸으로 줄인다.
        CASES.add(new Case("sel.trim_to_blocks", 129,
            () -> {
                BlockPos r = regionMin(129);
                for (Object[] b : new Object[][]{{r.add(2, 3, 4), "stone"}, {r.add(5, 4, 6), "gold_block"}, {r.add(7, 5, 9), "stone"}}) {
                    GuiEditorPackets.selectPos(1, (BlockPos) b[0]);
                    GuiEditorPackets.selectPos(2, (BlockPos) b[0]);
                    GuiEditorPackets.op("set", (String) b[1]);
                }
            },
            () -> {
                BlockPos r = regionMin(129);
                runCommand("sel pos1 " + xyz(r).replace(',', ' '));
                runCommand("sel pos2 " + xyz(r.add(11, 11, 11)).replace(',', ' '));
                runCommand("sel trim");
            },
            () -> {
                trimFirst = selBounds();
                runCommand("sel trim minecraft:gold_block");
            },
            () -> {
                BlockPos r = regionMin(129);
                double[] second = selBounds();
                double[] wantFirst = {r.getX() + 2, r.getY() + 3, r.getZ() + 4, r.getX() + 8, r.getY() + 6, r.getZ() + 10};
                double[] wantSecond = {r.getX() + 5, r.getY() + 4, r.getZ() + 6, r.getX() + 6, r.getY() + 5, r.getZ() + 7};
                boolean first = java.util.Arrays.equals(trimFirst, wantFirst);
                boolean gold = java.util.Arrays.equals(second, wantSecond);
                return (first && gold)
                    ? "PASS sel trim shrank 12³ to the 6×3×6 box around the three blocks; trim gold_block to the one gold block"
                    : "FAIL trim " + java.util.Arrays.toString(trimFirst) + " want " + java.util.Arrays.toString(wantFirst)
                        + " / gold " + java.util.Arrays.toString(second) + " want " + java.util.Arrays.toString(wantSecond);
            }, 3));

        // WorldEdit 의 //toggleeditwand 와 /we report — 지팡이를 끄면 나무 도끼 우클릭이 pos2 를 안 바꾸고, 다시
        //     켜면 바꾼다. sys report 는 게임 폴더 buildpali/reports 에 보고서를 쓴다.
        CASES.add(new Case("sel.toggleeditwand_report", 141,
            () -> {
                wandStep = -1;
                GuiEditorPackets.selectPos(1, regionMin(141).add(5, 1, 5));
                GuiEditorPackets.selectPos(2, regionMin(141).add(5, 1, 5));
                GuiEditorPackets.op("set", "gold_block");
            },
            () -> {
                reportsBefore = reportCount();
                runRaw("item replace entity @s weapon.mainhand with minecraft:wooden_axe");
                teleportLooking(regionMin(141).add(5, 3, 2), 0f, 45f);
                runCommand("sel pos2 " + xyz(regionMin(141).add(1, 1, 1)).replace(',', ' '));
                runCommand("sel toggleeditwand");
                runCommand("sys report");
            },
            () -> {},
            () -> {
                BlockPos gold = regionMin(141).add(5, 1, 5);
                if (wandStep < 0) {
                    if (!(serverHas(gold, "minecraft:gold_block") && playerNear(gold, 4.5)
                        && MC.player.getMainHandStack().isOf(Items.WOODEN_AXE))) return false;
                    wandStep = 0;
                }
                switch (wandStep++) {
                    case 0 -> rightClickBlock(gold);                       // wand off: pos2 stays
                    case 12 -> { wandPos2Off = MC.player == null ? null : EditorState.get().selectionPos2;
                                 runCommand("sel toggleeditwand"); }
                    case 24 -> rightClickBlock(gold);                      // wand on: pos2 = the gold
                    default -> {}
                }
                return wandStep > 36;
            },
            () -> {
                BlockPos r = regionMin(141);
                BlockPos now = EditorState.get().selectionPos2;
                boolean offKept = r.add(1, 1, 1).equals(wandPos2Off);
                boolean onSet = r.add(5, 1, 5).equals(now);
                String report = newestReport();
                boolean reported = reportCount() > reportsBefore && report.contains("== You") && report.contains("placement:");
                runRaw("item replace entity @s weapon.mainhand with minecraft:air");
                return (offKept && onSet && reported)
                    ? "PASS wand off: right click left pos2 alone; on again: pos2 = the clicked block; sys report wrote a report"
                    : "FAIL pos2 with the wand off " + wandPos2Off + " (want " + r.add(1, 1, 1) + "), on " + now + ", report " + reported;
            }, 1));

        // 9u') 다중 선택 — 떨어진 두 상자를 union 한 뒤 채우기. 두 상자만 채워져야 한다(16).
        //      바운딩 박스(6x2x2=24)로 채워지면 사이 공간까지 채운 것.
        CASES.add(new Case("selection.union_fills_only_boxes", 60,
            () -> {
                runCommand("sel pos1 " + xyz(regionMin(60).add(1, 1, 1)).replace(',', ' '));
                runCommand("sel pos2 " + xyz(regionMin(60).add(2, 2, 2)).replace(',', ' '));
                runCommand("sel store harness_box_a");
            },
            () -> {
                runCommand("sel pos1 " + xyz(regionMin(60).add(5, 1, 1)).replace(',', ' '));
                runCommand("sel pos2 " + xyz(regionMin(60).add(6, 2, 2)).replace(',', ' '));
                runCommand("sel union");
                GuiEditorPackets.op("set", "gold_block");               // packet: after the commands
            },
            () -> {
                int gold = countOf(MC, 60, "minecraft:gold_block");
                boolean gapEmpty = !isBlock(regionMin(60).add(3, 1, 1), "minecraft:gold_block")
                        && !isBlock(regionMin(60).add(4, 2, 2), "minecraft:gold_block");
                runCommand("sel clearregions");
                return (gold == 16 && gapEmpty)
                    ? "PASS union of two boxes filled just the boxes (16), not the gap"
                    : "FAIL gold=" + gold + " gapEmpty=" + gapEmpty + " (24 = filled the bounding box)";
            }, 1));

        // 미리 생성 — 편집이 한 번도 생성된 적 없는 땅을 만나면 그 자리에서 청크를 만들며 느려진다. /bp util pregen 은
        //     선택 영역의 청크를 청크 작업 스레드에 미리 맡기고, 청크가 생기는 즉시 티켓을 놓는다(월드를 붙잡지 않으니
        //     곧 언로드된다 — 그래서 "지금 로드되어 있나"로는 확인할 수 없다). 매 실행마다 다른 먼 자리(아무도 가 본 적
        //     없는 리전)를 골라 돌리면, 명령 전에는 없던 리전 파일이 디스크에 생겨야 한다.
        // 커서 광선 — 고스트 미리보기가 커서보다 조금 왼쪽 위에 그려졌다(사용자 보고 09-28). 광선이 (1) GUI 좌표를
        //     int 로 잘라 늘 왼쪽 위로 최대 한 칸(배율 3~4 에서 3~4 픽셀) 밀렸고, (2) 설정 FOV 를 써서 줌·동적 FOV 로
        //     실제 그려진 FOV 와 달랐다. 진짜 마우스 이벤트로 커서를 소수 GUI 좌표에 두고(줌 1.4 배) 한 프레임 뒤,
        //     광선을 그 프레임이 실제로 쓴 투영 행렬로 화면에 되돌리면 커서 위에 떨어져야 한다. 같은 자리에서 예전
        //     방식 광선은 눈에 띄게 어긋나야 한다(이 검사가 그 버그를 잡는다는 대조군).
        CASES.add(new Case("viewport.cursor_ray_on_cursor", 209,
            () -> {
                ViewportRaycastManager.setTestRay(null, null);
                rayZoomWas = dev.buildpali.gui.platform.fabric.v1_21_1.client.camera.CameraOffsetHelper.getFovMultiplier();
                // -PeditorTestFlag=rayNoZoom: at zoom 1, what the report was about (the flying FOV and the truncation only)
                dev.buildpali.gui.platform.fabric.v1_21_1.client.camera.CameraOffsetHelper.setFovMultiplier(
                    Boolean.getBoolean("buildpali.editorTest.rayNoZoom") ? 1f : 1.4f);
            },
            () -> {
                rayMoved = false;
                rayResult = null;
                rayRetries = 0;
                rayInterfered = false;
                if (!(MC.currentScreen instanceof BuildPaliOwoMainScreen scr)) return;
                var vb = scr.getViewportBounds();
                double s = (double) MC.getWindow().getWidth() / scr.width;
                // lower right of the viewport, 0.7 of a GUI unit past a whole unit: both old errors pull up-left here
                rayPx = Math.floor(vb.x + vb.width * 0.8) * s + 0.7 * s;
                rayPy = Math.floor(vb.y + vb.height * 0.8) * s + 0.7 * s;
                moveCursor(rayPx, rayPy);
                rayMoved = true;
            },
            () -> {},
            // Measure a few frames after the move, and only while the cursor is still where the case put it: a real
            // cursor event (the OS pointer over the window) overwrote it before the old check ran, 320 frames later
            // ("no cursor ray", cursor 368,83 outside the viewport). Put it back and wait again if that happened.
            () -> {
                if (!rayMoved) return true;
                // -PeditorTestFlag=rayInterfere: a "real" cursor event lands right after the move (the failure seen)
                if (Boolean.getBoolean("buildpali.editorTest.rayInterfere") && !rayInterfered) {
                    rayInterfered = true;
                    int movedAt = rayFramesAt;
                    moveCursor(20, 20);   // top left, outside the viewport
                    rayFramesAt = movedAt;
                }
                if (worldFrames < rayFramesAt + 3) return false;
                if (Math.abs(MC.mouse.getX() - rayPx) > 0.01 || Math.abs(MC.mouse.getY() - rayPy) > 0.01) {
                    if (++rayRetries > 20) {
                        rayResult = String.format(java.util.Locale.ROOT,
                            "FAIL real cursor events kept moving the cursor off the target (now %.1f,%.1f, target %.1f,%.1f window px)",
                            MC.mouse.getX(), MC.mouse.getY(), rayPx, rayPy);
                        return true;
                    }
                    moveCursor(rayPx, rayPy);
                    return false;
                }
                rayResult = measureCursorRay() + (rayRetries > 0 ? " (cursor put back " + rayRetries + "x after real cursor events)" : "");
                return true;
            },
            () -> {
                dev.buildpali.gui.platform.fabric.v1_21_1.client.camera.CameraOffsetHelper.setFovMultiplier(rayZoomWas);
                if (!rayMoved) return "FAIL the editor screen wasn't open to move the cursor in";
                return rayResult != null ? rayResult : "FAIL the cursor ray was never measured";
            }, 0));

        // 회전 링 — 회전 도구의 링을 진짜 호버 판정으로 잡고(합성 광선) 링을 따라 30° 돌려 놓으면, 15° 스냅으로 30°가
        //     되고, 서버가 놓은 블록이 고스트의 예측(BuilderGhosts.rotatedFree)과 칸·상태까지 같아야 한다.
        CASES.add(new Case("gizmo.ring_rotate", 213,
            () -> {
                String[][] blocks = {{"0,0,0", "gold_block"}, {"1,0,0", "gold_block"}, {"2,0,0", "oak_log[axis=x]"}, {"0,0,1", "oak_stairs[facing=east]"}};
                for (String[] b : blocks) {
                    String[] xyz = b[0].split(",");
                    BlockPos at = regionMin(213).add(4 + Integer.parseInt(xyz[0]), 2 + Integer.parseInt(xyz[1]), 4 + Integer.parseInt(xyz[2]));
                    GuiEditorPackets.selectPos(1, at);
                    GuiEditorPackets.selectPos(2, at);
                    GuiEditorPackets.op("set", b[1]);
                }
            },
            () -> {
                ringStep = 0;
                ringAt = 0;
                ringSeen = "";
                ringDegrees = Double.NaN;
                ringPredicted.clear();
            },
            () -> {},
            () -> {
                int t = ++ringAt;
                BlockPos min = regionMin(213).add(4, 2, 4), max = min.add(2, 0, 1);
                var st = EditorState.get();
                if (ringStep == 0) {
                    if (!serverHas(min.add(0, 0, 1), "minecraft:oak_stairs")) return t > 200;
                    GuiEditorPackets.selectPos(1, min);
                    GuiEditorPackets.selectPos(2, max);
                    ringStep = 1;
                    ringAt = 0;
                } else if (ringStep == 1) {
                    if (!min.equals(st.selectionPos1) || !max.equals(st.selectionPos2)) return t > 200;   // the selection back
                    // the prediction: what the ghost shows for 30 degrees about Y, from the blocks as placed
                    java.util.Map<BlockPos, Integer> cells = new java.util.HashMap<>();
                    for (BlockPos q : BlockPos.iterate(min, max)) {
                        BlockPos qq = q.toImmutable();
                        var bs = onServer(sv -> sv.getOverworld().getBlockState(qq), null);
                        if (bs != null && !bs.isAir()) cells.put(qq.subtract(min), net.minecraft.block.Block.getRawIdFromState(bs));
                    }
                    int[] size = {3, 1, 2};
                    var axis = dev.buildpali.core.logic.clipboard.transform.ClipboardTransform.RotationAxis.Y;
                    BlockPos anchor = dev.buildpali.gui.platform.fabric.v1_21_1.client.render.BuilderGhosts.rotatedMin(min, size, axis, 30.0);
                    for (var e : dev.buildpali.gui.platform.fabric.v1_21_1.client.render.BuilderGhosts.rotatedFree(cells, size, axis, 30.0).entrySet()) {
                        ringPredicted.put(anchor.add(e.getKey()), e.getValue());
                    }
                    // the ring: grabbed where the ray meets it from above, dragged 30 degrees round, let go
                    String toolWas = st.builderTool;
                    st.builderTool = "rotate";
                    var plain = dev.buildpali.gui.platform.fabric.v1_21_1.client.gizmo.GizmoLayout.of(min, max);
                    Vec3d c = new Vec3d(plain.center[0], plain.center[1], plain.center[2]);
                    Vec3d camera = c.add(0, 12, -6);
                    // the ring as drawn from there (the handles keep their size on screen: scaled by the distance)
                    var lay = dev.buildpali.gui.platform.fabric.v1_21_1.client.gizmo.GizmoLayout.of(min, max, camera);
                    double r = lay.ringRadius(1);
                    try {
                        Vec3d p0 = c.add(r, 0, 0);
                        ViewportRaycastManager.setTestRay(camera, p0.subtract(camera).normalize());
                        SelectionGrabHandler.tick();
                        boolean found = SelectionGrabHandler.getHoveredRing() == SelectionGrabHandler.Axis.Y;
                        boolean grabbed = found && SelectionGrabHandler.startRingGrab();
                        ringSeen += "hovered " + SelectionGrabHandler.getHoveredRing() + ", grabbed " + grabbed + ";";
                        if (grabbed) {
                            for (int a = 5; a <= 32; a += 5) {   // round the ring in steps, as a mouse goes
                                double ang = Math.toRadians(Math.min(a, 32));
                                Vec3d pa = c.add(r * Math.cos(ang), 0, r * Math.sin(ang));
                                ViewportRaycastManager.setTestRay(camera, pa.subtract(camera).normalize());
                                SelectionGrabHandler.onMouseMove(0, 0);
                            }
                            ringDegrees = SelectionGrabHandler.builderRotateDegrees();
                            SelectionGrabHandler.endGrab();
                        }
                    } finally {
                        ViewportRaycastManager.setTestRay(null, null);
                        st.builderTool = toolWas;
                    }
                    ringStep = 2;
                    ringAt = 0;
                } else {
                    return t > 30;
                }
                return false;
            },
            () -> {
                int bad = 0;
                String first = "";
                BlockPos lo = regionMin(213).add(2, 2, 2), hi = regionMin(213).add(8, 2, 8);
                for (BlockPos q : BlockPos.iterate(lo, hi)) {
                    BlockPos qq = q.toImmutable();
                    var expect = ringPredicted.getOrDefault(qq, net.minecraft.block.Blocks.AIR.getDefaultState());
                    var got = onServer(sv -> sv.getOverworld().getBlockState(qq), null);
                    if (got == null || !got.equals(expect)) {
                        if (bad++ == 0) first = qq.subtract(regionMin(213)).toShortString() + " ghost " + expect + " placed " + got;
                    }
                }
                boolean ok = ringDegrees == 30.0 && bad == 0 && !ringPredicted.isEmpty();
                return ok ? "PASS the Y ring, grabbed and dragged 30 degrees round, snapped to 30 and turned the selection as its ghost showed, cell and state"
                    : "FAIL turn " + ringDegrees + " (want 30), " + bad + " cells differ" + (first.isEmpty() ? "" : ", first " + first) + "; " + ringSeen;
            }, 5));

        // 빌더 고스트 = 실제 결과 — 회전(X·Y·Z 세 축), 뒤집기, 밀어내기를 고스트가 보여 줄 칸과 상태로 미리 계산하고
        //     (BuilderGhosts: 화면의 고스트가 쓰는 그 코드) 실제 op 를 보내 서버 결과와 칸·상태 단위로 맞춘다. 새 선택
        //     상자도 미리 본 상자와 같아야 한다. -PeditorTestFlag=builderControl: X 회전을 Y 로 예측(예전) — 실패해야 한다.
        CASES.add(new Case("builder.ghosts_match", 212,
            () -> {
                for (Object[] g : BUILDER_GHOSTS) {   // the structures, through history (undone with the case)
                    int[] c = (int[]) g[0];
                    for (String[] b : BUILDER_BLOCKS) {
                        String[] xyz = b[0].split(",");
                        BlockPos at = regionMin(212).add(c[0] + Integer.parseInt(xyz[0]), c[1] + Integer.parseInt(xyz[1]), c[2] + Integer.parseInt(xyz[2]));
                        GuiEditorPackets.selectPos(1, at);
                        GuiEditorPackets.selectPos(2, at);
                        GuiEditorPackets.op("set", b[1]);
                    }
                }
            },
            () -> {
                builderStep = 0;
                builderAt = 0;
                builderSeen = "";
                builderShot = -1;
                builderPredicted.clear();
                builderBox.clear();
            },
            () -> {},
            () -> {
                // per structure: select it, ask for its snapshot, predict from it, send the op, move on
                int t = ++builderAt;
                // -PeditorTestFlag=gizmoShot: first, a selection's gizmo seen at an angle, as editor-test-gizmo.png
                if (Boolean.getBoolean("buildpali.editorTest.gizmoShot") && builderShot > -100) {
                    var st = dev.buildpali.gui.platform.fabric.v1_21_1.client.state.EditorState.get();
                    BlockPos r0 = regionMin(212);
                    if (builderShot != -50) {
                        if (!serverHas(r0.add(1, 1, 1), "minecraft:oak_stairs")) return t > 200;
                        GuiEditorPackets.selectPos(1, r0.add(1, 1, 1));
                        GuiEditorPackets.selectPos(2, r0.add(8, 3, 7));
                        builderShotCam = dev.buildpali.gui.platform.fabric.v1_21_1.client.camera.EditorCameraManager.isActive();
                        if (builderShotCam) dev.buildpali.gui.platform.fabric.v1_21_1.client.camera.EditorCameraManager.disable(MC);
                        st.showGizmo = true;
                        st.gizmoRenderStyle = dev.buildpali.gui.platform.fabric.v1_21_1.client.state.EditorState.GizmoRenderStyle.ARROW;
                        teleportLooking(r0.add(-2, 7, -5), -60f, 30f);
                        builderShot = -50;
                        builderAt = 0;
                        return false;
                    }
                    if (t == 40) {
                        screenshot("editor-test-gizmo.png");
                        st.builderTool = "rotate";   // and the rotate tool's rings
                        return false;
                    }
                    if (t < 70) return false;
                    screenshot("editor-test-gizmo-rings.png");
                    st.builderTool = "";
                    if (builderShotCam) dev.buildpali.gui.platform.fabric.v1_21_1.client.camera.EditorCameraManager.enable(MC);
                    builderShot = -100;
                    builderAt = 0;
                    return false;
                }
                if (builderStep >= BUILDER_GHOSTS.length * 3) return t > 20;
                int k = builderStep / 3, phase = builderStep % 3;
                Object[] g = BUILDER_GHOSTS[k];
                int[] c = (int[]) g[0];
                BlockPos min = regionMin(212).add(c[0], c[1], c[2]);
                int[] size = {3, 2, 2};
                if (phase == 0) {
                    if (!serverHas(min, "minecraft:oak_stairs")) return t > 200;   // the structures placed
                    dev.buildpali.gui.platform.fabric.v1_21_1.client.state.ClipboardGhostStore.setBlocks(java.util.Map.of(), false);
                    GuiEditorPackets.selectPos(1, min);
                    GuiEditorPackets.selectPos(2, min.add(2, 1, 1));
                    GuiEditorPackets.builderSnapshot();
                    builderStep++;
                    builderAt = 0;
                } else if (phase == 1) {
                    var drag = dev.buildpali.gui.platform.fabric.v1_21_1.client.state.ClipboardGhostStore.getDragBlocks();
                    if (drag.size() < BUILDER_BLOCKS.length) return t > 200;   // this structure's snapshot back
                    // -PeditorTestFlag=builderShots: the rotate/flip ghost on screen, through a real grab, before the op
                    if (Boolean.getBoolean("buildpali.editorTest.builderShots") && !"extrude_sel".equals(g[1]) && builderShot != -2 - k) {
                        var st = dev.buildpali.gui.platform.fabric.v1_21_1.client.state.EditorState.get();
                        if (builderShot != k) {
                            if (k == 0) {
                                builderShotCam = dev.buildpali.gui.platform.fabric.v1_21_1.client.camera.EditorCameraManager.isActive();
                                if (builderShotCam) dev.buildpali.gui.platform.fabric.v1_21_1.client.camera.EditorCameraManager.disable(MC);
                            }
                            teleportLooking(min.add(1, 4, -6), 0f, 30f);
                            st.showGizmo = false;   // the handles in front of the ghost
                            st.builderTool = "rotate_sel".equals(g[1]) ? "rotate" : "flip";
                            String a = (String) g[3];
                            dev.buildpali.gui.platform.fabric.v1_21_1.client.gizmo.SelectionGrabHandler.setAxisConstraint(
                                "x".equals(a) ? dev.buildpali.gui.platform.fabric.v1_21_1.client.gizmo.SelectionGrabHandler.Axis.X
                                    : "z".equals(a) ? dev.buildpali.gui.platform.fabric.v1_21_1.client.gizmo.SelectionGrabHandler.Axis.Z
                                    : dev.buildpali.gui.platform.fabric.v1_21_1.client.gizmo.SelectionGrabHandler.Axis.Y);
                            dev.buildpali.gui.platform.fabric.v1_21_1.client.gizmo.SelectionGrabHandler.onMouseMove(45, 0);   // a quarter turn / armed
                            builderShot = k;
                            builderAt = 0;
                            return false;
                        }
                        if (t < 25) return false;
                        screenshot("editor-test-builder-" + g[1].toString().replace("_sel", "") + "-" + g[3] + ".png");
                        dev.buildpali.gui.platform.fabric.v1_21_1.client.gizmo.SelectionGrabHandler.cancelGrab();
                        st.builderTool = "";
                        st.showGizmo = true;
                        builderShot = -2 - k;   // this one's taken
                        if (k == 3 && builderShotCam) dev.buildpali.gui.platform.fabric.v1_21_1.client.camera.EditorCameraManager.enable(MC);
                    }
                    java.util.Map<BlockPos, net.minecraft.block.BlockState> cells = new java.util.HashMap<>();
                    BlockPos anchor = min;
                    BlockPos boxMin = min, boxMax = min.add(2, 1, 1);
                    String op = (String) g[1];
                    if ("rotate_sel".equals(op)) {
                        var axis = dev.buildpali.core.logic.clipboard.transform.ClipboardTransform.RotationAxis.parse((String) g[3]);
                        if (Boolean.getBoolean("buildpali.editorTest.builderControl") && "x".equals(g[3])) {
                            axis = dev.buildpali.core.logic.clipboard.transform.ClipboardTransform.RotationAxis.Y;   // the old turn
                        }
                        double deg = ((Number) g[2]).doubleValue();
                        cells = dev.buildpali.gui.platform.fabric.v1_21_1.client.render.BuilderGhosts.rotatedFree(drag, size, axis, deg);
                        anchor = dev.buildpali.gui.platform.fabric.v1_21_1.client.render.BuilderGhosts.rotatedMin(min, size, axis, deg);
                        int[] n = dev.buildpali.core.logic.clipboard.transform.ClipboardTransform.freeRotatedSize(3, 2, 2, axis, deg);
                        boxMin = anchor;
                        boxMax = anchor.add(n[0] - 1, n[1] - 1, n[2] - 1);
                    } else if ("flip_sel".equals(op)) {
                        cells = dev.buildpali.gui.platform.fabric.v1_21_1.client.render.BuilderGhosts.flipped(drag, size,
                            dev.buildpali.core.logic.clipboard.transform.ClipboardTransform.FlipAxis.valueOf(((String) g[3]).toUpperCase(java.util.Locale.ROOT)));
                    } else {   // extrude east: the original plus the east layer repeated
                        for (var e : drag.entrySet()) {
                            var st = dev.buildpali.gui.platform.fabric.v1_21_1.client.state.ClipboardGhostStore.resolveState(e.getValue());
                            if (st != null) cells.put(e.getKey(), st);
                        }
                        cells.putAll(dev.buildpali.gui.platform.fabric.v1_21_1.client.render.BuilderGhosts.extruded(drag, size,
                            dev.buildpali.gui.platform.fabric.v1_21_1.client.gizmo.SelectionGrabHandler.Face.X_MAX, (int) g[2]));
                        boxMax = min.add(2 + (int) g[2], 1, 1);
                    }
                    java.util.Map<BlockPos, net.minecraft.block.BlockState> world = new java.util.HashMap<>();
                    for (var e : cells.entrySet()) world.put(anchor.add(e.getKey()), e.getValue());
                    builderPredicted.add(world);
                    builderBox.add(new BlockPos[]{boxMin, boxMax});
                    if (g[2] instanceof Double d) {   // a fraction travels as text, its whole degrees beside it
                        GuiEditorPackets.op((String) g[1], dev.buildpali.gui.platform.fabric.v1_21_1.client.gizmo.SelectionGrabDragController.formatDegrees(d),
                            (int) Math.round(d), (String) g[3], "");
                    } else {
                        GuiEditorPackets.op((String) g[1], (int) g[2], (String) g[3]);
                    }
                    builderStep++;
                    builderAt = 0;
                } else {
                    if (t < 15) return false;   // the op done before the next structure's selection
                    var st = dev.buildpali.gui.platform.fabric.v1_21_1.client.state.EditorState.get();
                    BlockPos[] want = builderBox.get(k);
                    if (st.selectionPos1 != null && st.selectionPos2 != null) {
                        BlockPos lo = new BlockPos(Math.min(st.selectionPos1.getX(), st.selectionPos2.getX()), Math.min(st.selectionPos1.getY(), st.selectionPos2.getY()), Math.min(st.selectionPos1.getZ(), st.selectionPos2.getZ()));
                        BlockPos hi = new BlockPos(Math.max(st.selectionPos1.getX(), st.selectionPos2.getX()), Math.max(st.selectionPos1.getY(), st.selectionPos2.getY()), Math.max(st.selectionPos1.getZ(), st.selectionPos2.getZ()));
                        if (!lo.equals(want[0]) || !hi.equals(want[1])) {
                            builderSeen += " " + g[1] + " " + g[3] + ": box " + lo.subtract(regionMin(212)).toShortString() + ".." + hi.subtract(regionMin(212)).toShortString()
                                + " predicted " + want[0].subtract(regionMin(212)).toShortString() + ".." + want[1].subtract(regionMin(212)).toShortString() + ";";
                        }
                    }
                    builderStep++;
                    builderAt = 0;
                }
                return false;
            },
            () -> {
                StringBuilder wrong = new StringBuilder(builderSeen);
                int matched = 0;
                for (int k = 0; k < BUILDER_GHOSTS.length && k < builderPredicted.size(); k++) {
                    Object[] g = BUILDER_GHOSTS[k];
                    var want = builderPredicted.get(k);
                    BlockPos[] box = builderBox.get(k);
                    int[] c = (int[]) g[0];
                    BlockPos min = regionMin(212).add(c[0], c[1], c[2]);
                    // every cell of the old box and the new: the predicted state, or air
                    BlockPos lo = new BlockPos(Math.min(min.getX(), box[0].getX()), Math.min(min.getY(), box[0].getY()), Math.min(min.getZ(), box[0].getZ()));
                    BlockPos hi = new BlockPos(Math.max(min.getX() + 2, box[1].getX()), Math.max(min.getY() + 1, box[1].getY()), Math.max(min.getZ() + 1, box[1].getZ()));
                    int bad = 0;
                    String first = "";
                    for (BlockPos p : BlockPos.iterate(lo, hi)) {
                        BlockPos q = p.toImmutable();
                        net.minecraft.block.BlockState expect = want.getOrDefault(q, net.minecraft.block.Blocks.AIR.getDefaultState());
                        net.minecraft.block.BlockState got = onServer(sv -> sv.getOverworld().getBlockState(q), null);
                        if (got == null || !got.equals(expect)) {
                            if (bad++ == 0) first = q.subtract(min).toShortString() + " ghost " + expect + " placed " + got;
                        }
                    }
                    if (bad == 0) matched++;
                    else wrong.append(' ').append(g[1]).append(' ').append(g[3]).append(": ").append(bad).append(" cells differ, first ").append(first).append(';');
                }
                return (wrong.isEmpty() && matched == BUILDER_GHOSTS.length)
                    ? "PASS each builder ghost was what the op made, cell and state: rotate about X, Z and Y, flip Y, extrude east 2, 30 degrees about Y, 22.5 about X; the new boxes as previewed"
                    : "FAIL " + matched + "/" + BUILDER_GHOSTS.length + " matched;" + wrong;
            }, BUILDER_GHOSTS.length * BUILDER_BLOCKS.length + BUILDER_GHOSTS.length));
    }

    /** Where viewport.cursor_ray_on_cursor puts the cursor (window pixels), its tries, and what it measured. */
    static double rayPx, rayPy;
    static int rayRetries;
    static String rayResult;
    static boolean rayInterfered;

    interface Send { void run() throws ReflectiveOperationException; }

    /** Harness cursor moves that did not take (for failure lines), and the last one. */
    static int cursorMisses;
    static String lastMiss = "";

    static String gateDiag() {
        return " [gate blocked " + dev.buildpali.gui.platform.fabric.v1_21_1.client.input.InputGate.blocked + " passed "
            + dev.buildpali.gui.platform.fabric.v1_21_1.client.input.InputGate.passed + " cursor misses " + cursorMisses + " " + lastMiss
            + " focused " + MC.isWindowFocused() + "]";
    }

    /** The harness's own input event: let through while the real mouse and keyboard are left out (InputGate). */
    static void injectInput(Send send) throws ReflectiveOperationException {
        ReflectiveOperationException[] err = new ReflectiveOperationException[1];
        dev.buildpali.gui.platform.fabric.v1_21_1.client.input.InputGate.inject(() -> {
            try {
                send.run();
            } catch (ReflectiveOperationException e) {
                err[0] = e;
            }
        });
        if (err[0] != null) throw err[0];
    }

    /** Moves the cursor the way a real mouse event does (Minecraft's own handler), and starts the frame count. */
    static void moveCursor(double px, double py) {
        try {
            var m = net.minecraft.client.Mouse.class.getDeclaredMethod("onCursorPos", long.class, double.class, double.class);
            m.setAccessible(true);
            injectInput(() -> m.invoke(MC.mouse, MC.getWindow().getHandle(), px, py));
            if (Math.abs(MC.mouse.getX() - px) > 0.5 || Math.abs(MC.mouse.getY() - py) > 0.5) {
                cursorMisses++;
                lastMiss = String.format(java.util.Locale.ROOT, "%.0f,%.0f->%.0f,%.0f", px, py, MC.mouse.getX(), MC.mouse.getY());
            }
        } catch (ReflectiveOperationException e) {
            throw new RuntimeException(e);
        }
        rayFramesAt = worldFrames;
    }

    /** The cursor ray against the last world frame's projection, as the case's result line. */
    static String measureCursorRay() {
        double gx = MC.mouse.getX() * MC.getWindow().getScaledWidth() / MC.getWindow().getWidth();
        double gy = MC.mouse.getY() * MC.getWindow().getScaledHeight() / MC.getWindow().getHeight();
        Vec3d ray = ViewportRaycastManager.getCurrentRayDirection();
        String out;
        if (ray == null || !ViewportRaycastManager.isCursorInViewport()) {
            String where = "?";
            if (MC.currentScreen instanceof BuildPaliOwoMainScreen scr) {
                var vb = scr.getViewportBounds();
                where = String.format(java.util.Locale.ROOT, "viewport %d,%d %dx%d, dim=%s anyModal=%s",
                    vb.x, vb.y, vb.width, vb.height, scr.getModalCoordinator().isModalDimActive(),
                    scr.getModalCoordinator().isAnyModalOpen());
            }
            out = "FAIL no cursor ray (inViewport=" + ViewportRaycastManager.isCursorInViewport() + ") cursor "
                + String.format(java.util.Locale.ROOT, "%.2f,%.2f", gx, gy) + " screen "
                + (MC.currentScreen == null ? "none" : MC.currentScreen.getClass().getSimpleName()) + " "
                + MC.getWindow().getScaledWidth() + "x" + MC.getWindow().getScaledHeight() + " scale "
                + MC.getWindow().getScaleFactor() + ", " + where + ", frames since move " + (worldFrames - rayFramesAt)
                + ", moved " + rayMoved;
        } else {
            double[] now = onScreen(ray), old = onScreen(oldCursorRay(gx, gy));
            double err = Math.hypot(now[0] - gx, now[1] - gy), oldErr = Math.hypot(old[0] - gx, old[1] - gy);
            boolean ok = err < 0.3 && (oldErr > 1.0 || Boolean.getBoolean("buildpali.editorTest.rayNoZoom"));
            out = (ok ? "PASS " : "FAIL ") + String.format(java.util.Locale.ROOT,
                "cursor at (%.2f, %.2f) GUI, zoom %.1f: the ray lands %.2f units off (old way %.2f off, at %.1f, %.1f)",
                gx, gy, dev.buildpali.gui.platform.fabric.v1_21_1.client.camera.CameraOffsetHelper.getFovMultiplier(), err, oldErr, old[0], old[1]);
        }
        return out;


    }
}
