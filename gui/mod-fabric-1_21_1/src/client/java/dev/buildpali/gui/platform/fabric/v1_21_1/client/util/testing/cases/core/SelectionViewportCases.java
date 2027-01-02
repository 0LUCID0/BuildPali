package dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.cases.core;

import dev.buildpali.api.region.BlockSetRegion;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.core.logic.edit.mask.Mask;
import dev.buildpali.core.logic.edit.mask.MaskBinding;
import dev.buildpali.core.logic.edit.mask.MaskParser;
import dev.buildpali.core.platform.fabric.v1_21_1.BuildPaliCoreFabricMod;
import dev.buildpali.core.platform.fabric.v1_21_1.io.FabricWorldAccess;
import java.util.HashSet;
import java.util.Set;
import net.minecraft.registry.Registries;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.cases.ui.MouseCases;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.EditorInteractionTestHarness;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.HarnessFiles;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.HarnessLight;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.HarnessPlayer;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.HarnessUi;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.HarnessWorld;
import java.nio.file.Files;
import dev.buildpali.gui.integration.GuiEditorPackets;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.EditorUiSurface;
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
import dev.buildpali.gui.common.math.CameraOffsetHelper;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.camera.PrecisionZoom;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.gizmo.GizmoLayout;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.gizmo.SelectionGrabDragController;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.input.InputGate;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.input.InteractionReach;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.render.BuilderGhosts;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.ClipboardGhostStore;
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
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.cases.core.SelectionCases.*;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.cases.ui.UiCases.grabPixels;

/**
 * Editor harness cases: viewport reach and cursor ray, editor camera, magic/lasso/freehand selection, ring rotate,
 * builder ghosts.
 * <p>Parts: viewport reach, zoom and cursor ray · editor camera (chunk loading, view movement, T teleport) · magic,
 * lasso, filter and freehand selection · trim, wand report and union fill · ring rotate and builder ghosts
 */
public final class SelectionViewportCases {
    /** Blocks {@code selection connected} chose without options. */
    private static int connectedByFace;
    private SelectionViewportCases() {}

    /** {@code mask} with the biome of the filter cases' place in it. */
    private static String filterMask(String mask) {
        return mask.contains("%s") ? mask.replace("%s", onServer(sv -> sv.getOverworld().getBiome(regionMin(94)).getKey()
            .map(k -> k.getValue().toString()).orElse("minecraft:plains"), "minecraft:plains")) : mask;
    }

    /** Whether the selection is exactly the cells of the box that match {@code text} when the world itself is asked. */
    private static String filteredAsInTheWorld(String text, BlockPos lo, BlockPos hi) {
        return onServer(sv -> {
            BlockPos3i min = BlockPos3i.of(lo.getX(), lo.getY(), lo.getZ()), max = BlockPos3i.of(hi.getX(), hi.getY(), hi.getZ());
            String playerId = MC.player.getUuidAsString();
            Mask mask = MaskBinding.bind(MaskParser.parse(text), new FabricWorldAccess(sv.getOverworld(), false), min, max, min, playerId);
            Set<BlockPos3i> want = new HashSet<>();
            for (BlockPos p : BlockPos.iterate(lo, hi)) {
                BlockPos3i at = BlockPos3i.of(p.getX(), p.getY(), p.getZ());
                if (mask.test(at, Registries.BLOCK.getId(sv.getOverworld().getBlockState(p).getBlock()).toString())) want.add(at);
            }
            Set<BlockPos3i> got = new HashSet<>();
            if (BuildPaliCoreFabricMod.getPlayerSelection(playerId).getActiveRegion() instanceof BlockSetRegion found) {
                for (BlockPos3i p : found.positions()) got.add(p);
            }
            int cells = (hi.getX() - lo.getX() + 1) * (hi.getY() - lo.getY() + 1) * (hi.getZ() - lo.getZ() + 1);
            if (want.isEmpty() || want.size() == cells) return "FAIL " + text + " tells nothing here: " + want.size() + " of " + cells;
            Set<BlockPos3i> missing = new HashSet<>(want), extra = new HashSet<>(got);
            missing.removeAll(got);
            extra.removeAll(want);
            return missing.isEmpty() && extra.isEmpty() ? "PASS " + text + ": the same " + want.size() + " of " + cells + " cells"
                : "FAIL " + text + ": " + missing.size() + " missing " + missing.stream().limit(3).toList() + ", " + extra.size()
                    + " extra " + extra.stream().limit(3).toList() + " of " + want.size();
        }, "FAIL no server");
    }

    public static void add(List<Case> CASES) {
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
                var in = InteractionReach.class;
                double reach = InteractionReach.reach();
                double render = InteractionReach.renderBlocks();
                double px = InteractionReach.pixelReach();
                rzSeen += String.format(Locale.ROOT, "reach %.0f = min(render %.0f, 1.5px %.0f (at least 160));", reach, render, px);
                BlockPos p1 = new BlockPos(0, 100, 0), p2 = new BlockPos(2, 102, 2);
                double nearTip = GizmoLayout.of(p1, p2, new Vec3d(1.5, 101.5, -10)).arrowTip();
                double farTip = GizmoLayout.of(p1, p2, new Vec3d(1.5, 101.5, -100)).arrowTip();
                rzSeen += String.format(Locale.ROOT, " arrow %.2f at 10, %.2f at 100;", nearTip, farTip);
                EditorCameraManager.enable(MC);
                EditorCameraManager.setView(MC.player.getEyePos().add(0, 6, 0), -90f, 60f);
            },
            () -> { },
            () -> {
                rzTicks++;
                switch (rzStep) {
                    case 0 -> {   // the cursor off the middle, on the ground below: what it is on
                        if (rzTicks < 10) return false;
                        var bounds = MC.currentScreen instanceof EditorUiSurface scr ? scr.getViewportBounds() : null;
                        int w = MC.getWindow().getScaledWidth(), h = MC.getWindow().getScaledHeight();
                        double mx = bounds != null ? bounds.x + bounds.width * 0.7 : w * 0.7, my = bounds != null ? bounds.y + bounds.height * 0.65 : h * 0.65;
                        ViewportRaycastManager.update(MC, mx, my, w, h, bounds);
                        var hit = ViewportRaycastManager.getCurrentHit();
                        rzBefore = hit == null ? null : hit.getBlockPos();
                        Vec3d rd = ViewportRaycastManager.getCurrentRayDirection();
                        rzBeforeDir = rd;
                        rzSeen += " before " + (hit == null ? "none" : hit.getType()) + ";";
                        rzSeen += " before " + rzBefore + String.format(Locale.ROOT, " ray %.1f/%.1f cam %.1f/%.1f;",
                            Math.toDegrees(Math.atan2(-rd.x, rd.z)), Math.toDegrees(-Math.asin(rd.y)), EditorCameraManager.getYaw(1f), EditorCameraManager.getPitch(1f));
                        rzMouse = new double[]{ mx, my, w, h };
                        // the real cursor overwrites a synthetic one every frame: the zoom is told where it is
                        PrecisionZoom.setHeldForTest(true, 2.0 * mx / w - 1.0, 1.0 - 2.0 * my / h);
                    }
                    case 1 -> {   // zoomed: the reach grew, the same block under the cursor
                        if (rzTicks < 20) return false;
                        var bounds = MC.currentScreen instanceof EditorUiSurface scr ? scr.getViewportBounds() : null;
                        ViewportRaycastManager.update(MC, rzMouse[0], rzMouse[1], (int) rzMouse[2], (int) rzMouse[3], bounds);
                        var hit = ViewportRaycastManager.getCurrentHit();
                        BlockPos now = hit == null ? null : hit.getBlockPos();
                        double px = InteractionReach.pixelReach();
                        // the same direction under the cursor (the block may differ: zoomed, the ray reaches further)
                        Vec3d after = ViewportRaycastManager.getCurrentRayDirection();
                        double turned = Math.toDegrees(Math.acos(Math.max(-1, Math.min(1, after.normalize().dotProduct(rzBeforeDir.normalize())))));
                        rzSeen += String.format(Locale.ROOT, " zoomed: fov %.1f, 1.5px reach %.0f, under the cursor %s, %s (%.2f degrees off);",
                            InteractionReach.fov(), px, now,
                            turned < 0.5 ? "same direction" : "moved", turned);
                        screenshot("editor-test-precision-zoom.png");
                        PrecisionZoom.setHeldForTest(false);
                    }
                    case 2 -> {
                        if (rzTicks < 15) return false;
                        rzSeen += " released: zoom " + CameraOffsetHelper.getFovMultiplier()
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
                PrecisionZoom.setHeldForTest(false);
                if (EditorCameraManager.isActive()) EditorCameraManager.disable(MC);
                Matcher m = Pattern.compile("reach (\\d+) = min\\(render (\\d+), 1.5px (\\d+) \\(at least 160\\)\\);").matcher(rzSeen);
                boolean reachOk = m.find() && Integer.parseInt(m.group(1)) == Math.min(Integer.parseInt(m.group(2)), Math.max(160, Integer.parseInt(m.group(3))));
                Matcher a = Pattern.compile("arrow ([0-9.]+) at 10, ([0-9.]+) at 100").matcher(rzSeen);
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
                        ccCam = new ChunkPos(BlockPos.ofFloored(eye));
                        ccPlayer = MC.player.getChunkPos();
                    }
                    case 1 -> {   // the camera's chunk arrives; the camera comes down over the ground there
                        if (!cm.isChunkLoaded(ccCam.x, ccCam.z) && ccTicks < 300) return false;
                        boolean kept = onServer(sv -> sv.getOverworld().isChunkLoaded(ccPlayer.x, ccPlayer.z), false);
                        ccSeen += " camera chunk " + cm.isChunkLoaded(ccCam.x, ccCam.z) + " after " + ccTicks + " ticks, player chunk kept on the server " + kept + ";";
                        Vec3d eye = EditorCameraManager.getPos();
                        int gx = (int) Math.floor(eye.x), gz = (int) Math.floor(eye.z);
                        int ground = onServer(sv -> sv.getOverworld().getTopY(Heightmap.Type.WORLD_SURFACE, gx, gz), 80);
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
                Matcher far = Pattern.compile("far: C: (\\d+)/").matcher(ccSeen);
                int farDrawn = far.find() ? Integer.parseInt(far.group(1)) : 0;
                boolean ok = ccSeen.contains(" camera chunk true") && ccSeen.contains("player chunk kept on the server true;")
                    && farDrawn > 0 && ccSeen.endsWith(" off: player chunk true, camera chunk dropped true");
                return (ok ? "PASS the camera 700 blocks off got its chunks and drew them, the player's stayed loaded, turning it off brought them back: "
                    : "FAIL ") + ccSeen;
            }, 0));

        // outside the chunks: no distance fog, no ring where the sky disc ends, no black disc with the player underground
        CASES.add(new Case("camera.plain_backdrop", 80,
            () -> {
                ccStep = 0;
                ccTicks = 0;
                ccSeen = "";
                bdPlayer = MC.player.getPos();
                bdTime = onServer(sv -> sv.getOverworld().getTimeOfDay(), 6000L);
            },
            () -> {
                runRaw("time set noon");
                // room to stand in: inside a block the game covers the view with that block
                runRaw("fill ~-1 -40 ~-1 ~1 -38 ~1 air");
                runRaw("tp @s ~ -40 ~");
                EditorCameraManager.enable(MC, true);
            },
            () -> { },
            () -> {
                if (++ccTicks < (ccStep == 1 ? 100 : 20)) return false;
                ccTicks = 0;
                if (ccStep++ == 0) {   // the camera went down with the teleported player: up over the ground, by its height there
                    int gx = (int) Math.floor(bdPlayer.x), gz = (int) Math.floor(bdPlayer.z);
                    int ground = onServer(sv -> sv.getOverworld().getTopY(Heightmap.Type.WORLD_SURFACE, gx, gz), 80);
                    EditorCameraManager.setView(new Vec3d(bdPlayer.x, ground + 60, bdPlayer.z), -90f, 15f);
                    return false;
                }
                if (ccStep == 2) {   // the terrain's edge, for the eye; then far above it all: only sky and background
                    grabPixels("editor-test-backdrop-edge.png");
                    EditorCameraManager.setView(bdPlayer.add(0, 4000, 0), -90f, 0f);
                    return false;
                }
                int[] px = grabPixels("editor-test-backdrop.png");
                int w = MC.getFramebuffer().textureWidth, h = MC.getFramebuffer().textureHeight;
                int spread = 0;
                for (int shift = 0; px != null && shift < 24; shift += 8) {   // a column beside the middle: clear of the crosshair
                    int min = 255, max = 0;
                    for (int y = h / 5; y < h * 3 / 4; y++) {
                        int v = px[y * w + w * 3 / 8] >> shift & 255;
                        min = Math.min(min, v);
                        max = Math.max(max, v);
                    }
                    spread = Math.max(spread, max - min);
                }
                ccSeen = "player at y " + (int) MC.player.getY() + ", spread " + (px == null ? 999 : spread);
                return true;
            },
            () -> {
                EditorCameraManager.disable(MC, true);
                runRaw("fill ~-1 -40 ~-1 ~1 -38 ~1 deepslate");
                runRaw("time set " + bdTime);
                runRaw(String.format(Locale.ROOT, "tp @s %.3f %.3f %.3f", bdPlayer.x, bdPlayer.y, bdPlayer.z));
                Matcher m = Pattern.compile("y (-?\\d+), spread (\\d+)").matcher(ccSeen);
                boolean ok = m.find() && Integer.parseInt(m.group(1)) < 63 && Integer.parseInt(m.group(2)) <= 2;
                return (ok ? "PASS from sky to ground the background is one colour: " : "FAIL the background changes colour (0-2 wanted): ") + ccSeen;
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

        // /bp selection connected: two blocks touching at a corner are joined only with connect=corner
        CASES.add(new Case("selection.connected_options", 381,
            () -> {
                GuiEditorPackets.selectPos(1, regionMin(381).add(3, 2, 3));
                GuiEditorPackets.selectPos(2, regionMin(381).add(3, 2, 3));
                GuiEditorPackets.op("set", "gold_block");
                extraStep = 0;
            },
            () -> {
                GuiEditorPackets.selectPos(1, regionMin(381).add(4, 1, 4));
                GuiEditorPackets.selectPos(2, regionMin(381).add(4, 1, 4));
                GuiEditorPackets.op("set", "gold_block");
            },
            () -> { },
            () -> {
                BlockPos r = regionMin(381);
                int step = extraStep++;
                if (step == 0) {
                    if (!serverHas(r.add(3, 2, 3), "minecraft:gold_block") || !serverHas(r.add(4, 1, 4), "minecraft:gold_block")) {
                        extraStep = 0;
                        return false;
                    }
                    teleportLooking(r.add(3, 6, 3), 0f, 90f);
                    runCommand("selection clear");   // so that a failed choice sets nothing
                }
                if (step == 10) { runCommand("selection connected"); runCommand("edit set emerald_block"); }
                if (step == 25) { runCommand("edit set gold_block"); }
                if (step == 40) { runCommand("selection connected connect=corner match=block"); runCommand("edit set diamond_block"); }
                if (step == 20) connectedByFace = countOf(MC, 381, "minecraft:emerald_block");
                return step > 55;
            },
            () -> {
                extraStep = 0;
                int byCorner = countOf(MC, 381, "minecraft:diamond_block");
                return connectedByFace == 1 && byCorner == 2
                    ? "PASS by face the block alone, with connect=corner both"
                    : "FAIL by face " + connectedByFace + " (1), by corner " + byCorner + " (2)";
            }, 5));

        // 마법 선택 — 클릭한 블록과 이어진 같은 블록만. 금 5칸짜리 ㄱ자(상자 3x3 중 4칸은 빈칸)를
        //     고른 뒤 다이아로 채우면 5칸만 바뀌어야 한다. 예전 /bp selection connected 는 이어진 블록을 찾고도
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
                    MC.currentScreen.mouseClicked(cx, cy, MouseCases.tool());
                    MC.currentScreen.mouseReleased(cx, cy, MouseCases.tool());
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
                camTpTarget = new Vec3d(cam.x, cam.y - MC.player.getStandingEyeHeight(), cam.z);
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
                    ? "PASS T moved the player " + String.format(Locale.ROOT, "%.1f", rose) + " blocks up to the free camera"
                    : "FAIL player at " + got + " camera spot " + camTpTarget + " (off " + String.format(Locale.ROOT, "%.2f", off)
                        + "; unmoved = the teleport never ran)";
            }, 0));

        // 올가미 — /bp selection lasso 는 점을 모으고 "다각형 안에만 적용" 이라 했지만 어떤 편집도 그 점을
        //     읽지 않았다. 이제 올가미가 선택 영역이 된다: 세 점 삼각형을 금으로 채우면 대각선까지의
        //     45칸만 금이고, 삼각형 밖 모서리는 비어 있다.
        CASES.add(new Case("selection.lasso_triangle", 93,
            () -> {},
            () -> {
                BlockPos r = regionMin(93);
                GuiEditorPackets.lasso(List.of(r.add(1, 1, 1), r.add(9, 1, 1), r.add(1, 1, 9)), r.getY() + 1, r.getY() + 1);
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
            () -> { },
            () -> {
                BlockPos r = regionMin(94);
                GuiEditorPackets.selectPos(1, r.add(1, 1, 1));
                GuiEditorPackets.selectPos(2, r.add(3, 2, 3));
                GuiEditorPackets.selFilter("dirt");
                GuiEditorPackets.op("set", "gold_block");
                // A second filter waits behind the edit. Nothing matches it, so the gold must survive.
                GuiEditorPackets.selFilter("emerald_block");
                GuiEditorPackets.op("set", "diamond_block");
            },
            // a filter reads the world as it is, also with edits still to come: the floor has to lie there first
            () -> serverHas(regionMin(94).add(1, 1, 1), "minecraft:dirt") && serverHas(regionMin(94).add(3, 1, 2), "minecraft:dirt"),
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

        // the filter is worked out from copies of the chunks beside the server: every kind of mask has to pick the cells
        // it picks in the world itself, across chunk borders and from deep below to above the ground
        for (String[] one : new String[][]{{"block", "grass_block|stone"}, {"neighbour", "above(stone)&!stone"},
            {"surface", "surface()"}, {"far", "near(dirt,3)&!dirt"}, {"state", "grass_block[snowy=false]"},
            {"biome", "biome(" + "%s" + ")&solid()"}, {"expression", "expr(y%3==0 && is('air',0,1,0))"}, {"light", "brightness(15..15,sky)"}}) {
            CASES.add(new Case("selection.filter_as_in_the_world_" + one[0], 94,
                () -> {   // a ground of its own: the place hangs in the air
                    BlockPos r = regionMin(94);
                    for (Object[] part : new Object[][]{{r.add(-9, -24, -9), r.add(22, -3, 22), "stone"},
                        {r.add(-9, -2, -9), r.add(22, -1, 10), "dirt"}, {r.add(-4, 0, -4), r.add(15, 0, 10), "grass_block"}}) {
                        GuiEditorPackets.selectPos(1, (BlockPos) part[0]);
                        GuiEditorPackets.selectPos(2, (BlockPos) part[1]);
                        GuiEditorPackets.op("set", (String) part[2]);
                    }
                },
                () -> {
                    BlockPos r = regionMin(94);
                    GuiEditorPackets.selectPos(1, r.add(-9, -24, -9));
                    GuiEditorPackets.selectPos(2, r.add(22, 12, 22));
                    GuiEditorPackets.selFilter(filterMask(one[1]));
                },
                () -> filteredAsInTheWorld(filterMask(one[1]), regionMin(94).add(-9, -24, -9), regionMin(94).add(22, 12, 22)), 3));
        }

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
                    boolean inside = d1 <= 6 || d2 <= 6;   // radius 2 reaches 2.5 (BlockSampling.reachSquared)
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
                runCommand("selection pos1 " + xyz(r).replace(',', ' '));
                runCommand("selection pos2 " + xyz(r.add(11, 11, 11)).replace(',', ' '));
                runCommand("selection trim");
            },
            () -> {
                trimFirst = selBounds();
                runCommand("selection trim minecraft:gold_block");
            },
            () -> {
                BlockPos r = regionMin(129);
                double[] second = selBounds();
                double[] wantFirst = {r.getX() + 2, r.getY() + 3, r.getZ() + 4, r.getX() + 8, r.getY() + 6, r.getZ() + 10};
                double[] wantSecond = {r.getX() + 5, r.getY() + 4, r.getZ() + 6, r.getX() + 6, r.getY() + 5, r.getZ() + 7};
                boolean first = Arrays.equals(trimFirst, wantFirst);
                boolean gold = Arrays.equals(second, wantSecond);
                return (first && gold)
                    ? "PASS sel trim shrank 12³ to the 6×3×6 box around the three blocks; trim gold_block to the one gold block"
                    : "FAIL trim " + Arrays.toString(trimFirst) + " want " + Arrays.toString(wantFirst)
                        + " / gold " + Arrays.toString(second) + " want " + Arrays.toString(wantSecond);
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
                runCommand("selection pos2 " + xyz(regionMin(141).add(1, 1, 1)).replace(',', ' '));
                runCommand("selection wand off");
                runCommand("selection wand off");
                runCommand("system report");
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
                                 runCommand("selection wand on"); }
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
                runCommand("selection pos1 " + xyz(regionMin(60).add(1, 1, 1)).replace(',', ' '));
                runCommand("selection pos2 " + xyz(regionMin(60).add(2, 2, 2)).replace(',', ' '));
                runCommand("selection region save harness_box_a");
            },
            () -> {
                runCommand("selection pos1 " + xyz(regionMin(60).add(5, 1, 1)).replace(',', ' '));
                runCommand("selection pos2 " + xyz(regionMin(60).add(6, 2, 2)).replace(',', ' '));
                runCommand("selection union");
                GuiEditorPackets.op("set", "gold_block");               // packet: after the commands
            },
            () -> {
                int gold = countOf(MC, 60, "minecraft:gold_block");
                boolean gapEmpty = !isBlock(regionMin(60).add(3, 1, 1), "minecraft:gold_block")
                        && !isBlock(regionMin(60).add(4, 2, 2), "minecraft:gold_block");
                runCommand("selection region clear");
                return (gold == 16 && gapEmpty)
                    ? "PASS union of two boxes filled just the boxes (16), not the gap"
                    : "FAIL gold=" + gold + " gapEmpty=" + gapEmpty + " (24 = filled the bounding box)";
            }, 1));

        // 미리 생성 — 편집이 한 번도 생성된 적 없는 땅을 만나면 그 자리에서 청크를 만들며 느려진다. /bp world pregenerate 은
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
                rayZoomWas = CameraOffsetHelper.getFovMultiplier();
                // -PeditorTestFlag=rayNoZoom: at zoom 1, what the report was about (the flying FOV and the truncation only)
                CameraOffsetHelper.setFovMultiplier(
                    Boolean.getBoolean("buildpali.editorTest.rayNoZoom") ? 1f : 1.4f);
            },
            () -> {
                rayMoved = false;
                rayResult = null;
                rayRetries = 0;
                rayInterfered = false;
                if (!(MC.currentScreen instanceof EditorUiSurface scr)) return;
                var vb = scr.getViewportBounds();
                double s = (double) MC.getWindow().getWidth() / MC.currentScreen.width;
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
                        rayResult = String.format(Locale.ROOT,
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
                CameraOffsetHelper.setFovMultiplier(rayZoomWas);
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
                    Map<BlockPos, Integer> cells = new HashMap<>();
                    for (BlockPos q : BlockPos.iterate(min, max)) {
                        BlockPos qq = q.toImmutable();
                        var bs = onServer(sv -> sv.getOverworld().getBlockState(qq), null);
                        if (bs != null && !bs.isAir()) cells.put(qq.subtract(min), Block.getRawIdFromState(bs));
                    }
                    int[] size = {3, 1, 2};
                    var axis = ClipboardTransform.RotationAxis.Y;
                    BlockPos anchor = BuilderGhosts.rotatedMin(min, size, axis, 30.0);
                    for (var e : BuilderGhosts.rotatedFree(cells, size, axis, 30.0).entrySet()) {
                        ringPredicted.put(anchor.add(e.getKey()), e.getValue());
                    }
                    // the ring: grabbed where the ray meets it from above, dragged 30 degrees round, let go
                    String toolWas = st.builderTool;
                    st.builderTool = "rotate";
                    var plain = GizmoLayout.of(min, max);
                    Vec3d c = new Vec3d(plain.center[0], plain.center[1], plain.center[2]);
                    Vec3d camera = c.add(0, 12, -6);
                    // the ring as drawn from there (the handles keep their size on screen: scaled by the distance)
                    var lay = GizmoLayout.of(min, max, camera);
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
                    var expect = ringPredicted.getOrDefault(qq, Blocks.AIR.getDefaultState());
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
                // the seven structures (every corner of BUILDER_GHOSTS but 1,7,6), one edit per block: an edit each came to
                // 35 with the operations, past the 20 a player can undo
                BlockPos r = regionMin(212);
                for (String[] b : BUILDER_BLOCKS) {
                    String[] xyz = b[0].split(",");
                    runCommand("edit set " + b[1] + " at=" + (r.getX() + 1 + Integer.parseInt(xyz[0])) + "+$x*5,"
                        + (r.getY() + 1 + Integer.parseInt(xyz[1])) + "+$y*6," + (r.getZ() + 1 + Integer.parseInt(xyz[2]))
                        + "+$z*5 for=(x=0..1,y=0..1,z=0..1,where=$x*4+$y*2+$z!=3)");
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
                    var st = EditorState.get();
                    BlockPos r0 = regionMin(212);
                    if (builderShot != -50) {
                        if (!serverHas(r0.add(1, 1, 1), "minecraft:oak_stairs")) return t > 200;
                        GuiEditorPackets.selectPos(1, r0.add(1, 1, 1));
                        GuiEditorPackets.selectPos(2, r0.add(8, 3, 7));
                        builderShotCam = EditorCameraManager.isActive();
                        if (builderShotCam) EditorCameraManager.disable(MC);
                        st.showGizmo = true;
                        st.gizmoRenderStyle = EditorState.GizmoRenderStyle.ARROW;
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
                    if (builderShotCam) EditorCameraManager.enable(MC);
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
                    ClipboardGhostStore.setBlocks(Map.of(), false);
                    GuiEditorPackets.selectPos(1, min);
                    GuiEditorPackets.selectPos(2, min.add(2, 1, 1));
                    GuiEditorPackets.builderSnapshot();
                    builderStep++;
                    builderAt = 0;
                } else if (phase == 1) {
                    var drag = ClipboardGhostStore.getDragBlocks();
                    if (drag.size() < BUILDER_BLOCKS.length) return t > 200;   // this structure's snapshot back
                    // -PeditorTestFlag=builderShots: the rotate/flip ghost on screen, through a real grab, before the op
                    if (Boolean.getBoolean("buildpali.editorTest.builderShots") && !"extrude_sel".equals(g[1]) && builderShot != -2 - k) {
                        var st = EditorState.get();
                        if (builderShot != k) {
                            if (k == 0) {
                                builderShotCam = EditorCameraManager.isActive();
                                if (builderShotCam) EditorCameraManager.disable(MC);
                            }
                            teleportLooking(min.add(1, 4, -6), 0f, 30f);
                            st.showGizmo = false;   // the handles in front of the ghost
                            st.builderTool = "rotate_sel".equals(g[1]) ? "rotate" : "flip";
                            String a = (String) g[3];
                            SelectionGrabHandler.setAxisConstraint(
                                "x".equals(a) ? SelectionGrabHandler.Axis.X
                                    : "z".equals(a) ? SelectionGrabHandler.Axis.Z
                                    : SelectionGrabHandler.Axis.Y);
                            SelectionGrabHandler.onMouseMove(45, 0);   // a quarter turn / armed
                            builderShot = k;
                            builderAt = 0;
                            return false;
                        }
                        if (t < 25) return false;
                        screenshot("editor-test-builder-" + g[1].toString().replace("_sel", "") + "-" + g[3] + ".png");
                        SelectionGrabHandler.cancelGrab();
                        st.builderTool = "";
                        st.showGizmo = true;
                        builderShot = -2 - k;   // this one's taken
                        if (k == 3 && builderShotCam) EditorCameraManager.enable(MC);
                    }
                    Map<BlockPos, BlockState> cells = new HashMap<>();
                    BlockPos anchor = min;
                    BlockPos boxMin = min, boxMax = min.add(2, 1, 1);
                    String op = (String) g[1];
                    if ("rotate_sel".equals(op)) {
                        var axis = ClipboardTransform.RotationAxis.parse((String) g[3]);
                        if (Boolean.getBoolean("buildpali.editorTest.builderControl") && "x".equals(g[3])) {
                            axis = ClipboardTransform.RotationAxis.Y;   // the old turn
                        }
                        double deg = ((Number) g[2]).doubleValue();
                        cells = BuilderGhosts.rotatedFree(drag, size, axis, deg);
                        anchor = BuilderGhosts.rotatedMin(min, size, axis, deg);
                        int[] n = ClipboardTransform.freeRotatedSize(3, 2, 2, axis, deg);
                        boxMin = anchor;
                        boxMax = anchor.add(n[0] - 1, n[1] - 1, n[2] - 1);
                    } else if ("flip_sel".equals(op)) {
                        cells = BuilderGhosts.flipped(drag, size,
                            ClipboardTransform.FlipAxis.valueOf(((String) g[3]).toUpperCase(Locale.ROOT)));
                    } else {   // extrude east: the original plus the east layer repeated
                        for (var e : drag.entrySet()) {
                            var st = ClipboardGhostStore.resolveState(e.getValue());
                            if (st != null) cells.put(e.getKey(), st);
                        }
                        cells.putAll(BuilderGhosts.extruded(drag, size,
                            SelectionGrabHandler.Face.X_MAX, (int) g[2]));
                        boxMax = min.add(2 + (int) g[2], 1, 1);
                    }
                    Map<BlockPos, BlockState> world = new HashMap<>();
                    for (var e : cells.entrySet()) world.put(anchor.add(e.getKey()), e.getValue());
                    builderPredicted.add(world);
                    builderBox.add(new BlockPos[]{boxMin, boxMax});
                    if (g[2] instanceof Double d) {   // a fraction travels as text, its whole degrees beside it
                        GuiEditorPackets.op((String) g[1], SelectionGrabDragController.formatDegrees(d),
                            (int) Math.round(d), (String) g[3], "");
                    } else {
                        GuiEditorPackets.op((String) g[1], (int) g[2], (String) g[3]);
                    }
                    builderStep++;
                    builderAt = 0;
                } else {
                    if (t < 15) return false;   // the op done before the next structure's selection
                    var st = EditorState.get();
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
                        BlockState expect = want.getOrDefault(q, Blocks.AIR.getDefaultState());
                        BlockState got = onServer(sv -> sv.getOverworld().getBlockState(q), null);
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
            }, BUILDER_BLOCKS.length + BUILDER_GHOSTS.length));
    }
}
