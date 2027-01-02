package dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.cases.tools;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.cases.ui.MouseCases;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.cases.core.EditCases;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.EditorInteractionTestHarness;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.HarnessFiles;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.HarnessLight;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.HarnessPlayer;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.HarnessUi;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.HarnessWorld;

import dev.buildpali.gui.integration.GuiEditorPackets;
import net.minecraft.util.math.BlockPos;
import java.nio.file.Files;
import net.minecraft.block.Blocks;
import net.minecraft.item.Items;
import net.minecraft.registry.Registries;
import net.minecraft.state.property.Properties;
import java.util.List;

import static dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.EditorInteractionTestHarness.*;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.HarnessFiles.*;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.HarnessLight.*;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.HarnessPlayer.*;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.HarnessUi.*;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.HarnessWorld.*;
import dev.buildpali.gui.integration.SelectionCommandHelper;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.camera.EditorCameraManager;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.input.StrokeSurface;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.input.ViewportRaycastManager;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.render.GhostPreviewRenderer;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.render.GhostStats;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.ClipboardGhostStore;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.EditorState;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.util.math.Vec3d;

/**
 * Editor harness cases: Brushes: shapes, masks, smoothing, blend, script and procedural brushes.
 * <p>Cases are defined here and run in {@link EditorInteractionTestHarness#RUN_ORDER}; order matters (an
 * undo reaches two steps past its own edits, and some cases consume what the one before left).</p>
 * <p>Parts: shape, mask, raise, flatten, paint and scatter brushes · blend, weld, melt, roughen, fillgaps and fluid
 * brushes · procedural brushes (forest, gravity, catenary, spline, sweep, image, shatter, script) · click, scroll and
 * item bindings, transform and save/load · stroke following the ground and ghost match
 */
public final class BrushCases {

    private BrushCases() {}

    public static int fluidWaterMid = -1;
    public static boolean fluidLoggedMid = false;

    /** brush.gravity_clipboard_fall: the stepper's tick. */
    public static int gravityStep = 0;

    /** brush.scroll_size: the stepper, and the hotbar slot after the two wheel-ups. */
    public static int scrollStep = 0;
    public static int scrollSlotAfter = -1;

    /** brush.item_hoe_tills: ticks since the click. */
    public static int itemStep = 0;

    /** brush.secondary_left_click: ticks since the left click. */
    public static int leftStep = 0;

    /** The two-click brushes' stepper: ticks since their dabs began. */
    public static int dabStep = 0;
    /** brush.sweep_clipboard's -PeditorTestFlag=sweepStall has stalled the game once. */
    public static boolean sweepStalled = false;

    /**
     * One GUI brush dab at each of {@code at}, at least 120 ms apart by the clock (the server drops
     * dabs closer than 40 ms apart); true 250 ms after the last.
     */
    public static boolean dabs(BlockPos... at) {
        // Spaced by the clock, not by ticks: after a stall (a sleeping PC: 50 minutes in one run) the client runs its
        // missed ticks back to back, "every other tick" became a few milliseconds, the server's 40 ms throttle dropped
        // the sweep's closing dab and nothing was swept (gold 6). dabStep counts the dabs sent.
        long now = System.nanoTime();
        if (dabStep < at.length) {
            if (dabStep == 0 || now - dabLastNanos >= 120_000_000L) {
                GuiEditorPackets.applyBrush(at[dabStep++], "");
                dabLastNanos = now;
            }
            return false;
        }
        return now - dabLastNanos >= 250_000_000L;
    }

    /** brush.stroke_follows_ground: the drag's step (dabs sent), when the last went, what it saw. */
    public static int strokeStep = 0;
    public static long strokeLastNanos = 0;
    public static String strokeSeen = "";

    /**
     * ghost.matches_placed: each shape the case places - type ("brush" for the sphere brush), radius, height, material,
     * centre in the region - and the cells its ghost showed, relative to the centre.
     */
    public static final Object[][] GHOST_SHAPES = {
        {"sphere", 2, 1, "gold_block", new int[]{3, 2, 3}},
        {"cylinder", 2, 4, "diamond_block", new int[]{8, 2, 3}},
        {"dome", 2, 1, "emerald_block", new int[]{3, 2, 8}},
        {"cone", 2, 4, "iron_block", new int[]{8, 2, 8}},
        {"hsphere", 2, 1, "lapis_block", new int[]{3, 8, 3}},
        {"brush", 2, 1, "redstone_block", new int[]{8, 8, 8}}};
    public static final List<LongOpenHashSet> ghostCells = new ArrayList<>();
    public static int ghostStep = 0;
    public static long ghostLastNanos = 0;

    /** ghost.matches_placed with -PeditorTestFlag=ghostShots: the screenshot step (0 = not started). */
    public static int ghostShot = 0;
    public static boolean ghostShotCam;
    /** The ghost bench's line (the render thread's time a frame for each load), or "". */
    public static String ghostBench = "";

    /**
     * -PeditorTestFlag=ghostShots: before the case places anything, a stone floor (outside history, taken away after),
     * the player looking at it, and a screenshot of three ghosts under the cursor - the gold sphere brush, a diamond
     * cylinder of height 4, an emerald dome - as editor-test-ghost-<name>.png. True once done.
     */
    public static boolean ghostShots(long now) {
        String[][] shots = {{"brush", "gold_block", "sphere", "2", "1"}, {"cylinder", "diamond_block", "cylinder", "2", "4"},
            {"dome", "emerald_block", "dome", "3", "1"}};
        BlockPos r = regionMin(211);
        var st = EditorState.get();
        if (ghostShot == 0) {
            onServer(sv -> {
                for (int x = 0; x < 12; x++) for (int z = 0; z < 12; z++)
                    sv.getOverworld().setBlockState(r.add(x, 0, z), Blocks.STONE.getDefaultState());
                return true;
            }, false);
            ghostShotCam = EditorCameraManager.isActive();
            if (ghostShotCam) EditorCameraManager.disable(MC);
            teleportLooking(r.add(6, 6, -4), 0f, 40f);
            ghostShot = 1;
            ghostLastNanos = now;
            return false;
        }
        if (ghostShot >= 10) return ghostBenchStep(now, r, st);
        if (now - ghostLastNanos < 700_000_000L) return false;
        int k = ghostShot - 1;
        if (k > 0 && k <= shots.length) screenshot("editor-test-ghost-" + shots[k - 1][0] + ".png");   // the one set up last step
        if (k < shots.length) {
            String[] g = shots[k];
            if ("brush".equals(g[0])) {
                st.shapePreviewActive = false;
                st.activeTool = "left_brush";
                st.brushType = g[2];
                st.brushBlock = g[1];
                st.brushRadius = Integer.parseInt(g[3]);
            } else {
                st.activeTool = "shape";
                st.shapePreviewActive = true;
                st.shapePreviewType = g[2];
                st.shapePreviewMaterial = g[1];
                st.shapePreviewRadius = Integer.parseInt(g[3]);
                st.shapePreviewHeight = Integer.parseInt(g[4]);
            }
            GhostPreviewRenderer.invalidateCache();
            Vec3d eye = MC.player.getEyePos();
            Vec3d target = new Vec3d(r.getX() + 6.5, r.getY() + 1.0, r.getZ() + 5.5);
            ViewportRaycastManager.setTestRay(eye, target.subtract(eye).normalize());
            ghostShot++;
            ghostLastNanos = now;
            return false;
        }
        if (ghostShot == shots.length + 1) {   // the screenshots taken: the bench next
            ghostShot = 10;
            ghostBench = "";
            ghostLastNanos = now;
            return false;
        }
        // done: the tools, the ray, the floor and the camera as they were
        st.shapePreviewActive = false;
        st.deactivateActiveTool();
        ViewportRaycastManager.setTestRay(null, null);
        GhostPreviewRenderer.invalidateCache();
        onServer(sv -> {
            for (int x = 0; x < 12; x++) for (int z = 0; z < 12; z++)
                sv.getOverworld().setBlockState(r.add(x, 0, z), Blocks.AIR.getDefaultState());
            return true;
        }, false);
        if (ghostShotCam) EditorCameraManager.enable(MC);
        ghostShot = 99;
        ghostLastNanos = now;
        return true;
    }

    /**
     * The ghost bench, after the screenshots: each load set up, 0.5 s to settle, 2 s measured (GhostStats: the
     * render thread's time a frame drawing ghosts) - a paste ghost of 4096 mixed blocks, a radius-12 and a
     * radius-16 sphere shape.
     */
    public static boolean ghostBenchStep(long now, BlockPos r, EditorState st) {
        int phase = (ghostShot - 10) / 3, sub = (ghostShot - 10) % 3;   // sub 0 set up, 1 settled (reset), 2 measured
        long wait = sub == 2 ? 2_000_000_000L : 500_000_000L;
        if (sub != 0 && now - ghostLastNanos < wait) return false;
        String[] names = {"paste 4096", "sphere r12", "sphere r16"};
        if (sub == 1) {
            GhostStats.reset();
        } else if (sub == 2) {
            ghostBench += String.format(Locale.ROOT, " %s: %.0f us a frame (%d frames);", names[phase],
                GhostStats.texturedMicros(),
                GhostStats.frames());
            ClipboardGhostStore.clear();
            st.clearClipboard();
            st.shapePreviewActive = false;
            st.deactivateActiveTool();
            if (phase == names.length - 1) {
                LOGGER.info("[EditorTest]   ghost bench:{}", ghostBench);
                ghostShot = 5;   // on to the clean-up (past the last screenshot)
                ghostLastNanos = now;
                return false;
            }
        } else if (phase == 0) {   // a 16 x 16 x 16 clipboard of four kinds of block (one with a facing)
            Map<BlockPos, Integer> blocks = new HashMap<>();
            BlockState[] kinds = {Blocks.STONE.getDefaultState(),
                Blocks.OAK_PLANKS.getDefaultState(), Blocks.GLASS.getDefaultState(),
                Blocks.OAK_STAIRS.getDefaultState()};
            for (int x = 0; x < 16; x++) for (int y = 0; y < 16; y++) for (int z = 0; z < 16; z++)
                blocks.put(new BlockPos(x, y, z), Block.getRawIdFromState(kinds[(x + y + z) % 4]));
            ClipboardGhostStore.setBlocks(blocks, true);
        } else {
            st.activeTool = "shape";
            st.shapePreviewActive = true;
            st.shapePreviewType = "sphere";
            st.shapePreviewMaterial = "stone";
            st.shapePreviewRadius = phase == 1 ? 12 : 16;
            GhostPreviewRenderer.invalidateCache();
        }
        ghostShot++;
        ghostLastNanos = now;
        return false;
    }

    /** When dabs() sent its last dab (System.nanoTime). */
    public static long dabLastNanos;

    public static void add(List<Case> CASES) {
        // 0) 브러시 — 구 (sphere) : configure + apply → 실제 블록 증가
        CASES.add(new Case("brush.sphere", 0,
            () -> {},
            () -> {
                GuiEditorPackets.configureBrush("sphere", "stone", 4, 2, "");
                GuiEditorPackets.applyBrush(regionCenter(0), "");
            },
            () -> {
                int solid = solidCount(MC, 0);
                return (solid >= 60) ? "PASS solid=" + solid : "FAIL solid=" + solid + " (expected >=60)";
            }, 1));

        // 5) 마스크 브러시 (replace: dirt→stone) — 비파괴 + 마스크
        CASES.add(new Case("brush.replace_mask", 5,
            () -> { selRegion(5, 1, 9); GuiEditorPackets.op("set", "dirt"); },
            () -> { },
            () -> {
                GuiEditorPackets.configureBrush("replace", "stone", 4, 0, "dirt");
                GuiEditorPackets.applyBrush(regionCenter(5), "dirt");
            },
            // a cold first run's 1000-block set outlasted the act's wait (2.08 s) and the brush found no dirt
            () -> countOf(MC, 5, "minecraft:dirt") >= 1000,
            () -> {
                int stone = countOf(MC, 5, "minecraft:stone");
                int dirt = countOf(MC, 5, "minecraft:dirt");
                return (stone >= 20 && dirt > 0)
                    ? "PASS stone=" + stone + " dirt(remain)=" + dirt
                    : "FAIL stone=" + stone + " dirt=" + dirt;
            }, 2));

        // 9a) 지형 브러시 — raise (표면을 밀어올림)
        CASES.add(new Case("brush.raise", 10,
            () -> {
                BlockPos a = regionMin(10).add(2, 2, 2);
                BlockPos b = a.add(7, 0, 7);
                GuiEditorPackets.selectPos(1, a);
                GuiEditorPackets.selectPos(2, b);
                GuiEditorPackets.op("set", "grass_block");
            },
            () -> {
                GuiEditorPackets.configureBrush("raise", "stone", 3, 2, "");
                GuiEditorPackets.applyBrush(regionMin(10).add(6, 3, 6), "");
            },
            () -> {
                int solid = solidCount(MC, 10);
                return (solid > 70) ? "PASS solid=" + solid + " (terrain raised)"
                                    : "FAIL solid=" + solid + " (expected >64 floor)";
            }, 2));

        // 9d) 지형 브러시 — flatten (클릭한 Y 위로 솟은 부분을 깎아낸다)
        // prep 은 반드시 op 하나로 끝낸다: edit 명령은 워크큐에서 비동기로 돌기 때문에
        // 한 prep 안에서 selectPos→op 를 두 번 하면 두 번째 선택이 첫 명령을 앞질러 버린다.
        CASES.add(new Case("brush.flatten", 13,
            () -> { selRegion(13, 1, 7); GuiEditorPackets.op("set", "stone"); }, // 8^3 = 512, y 1..8
            () -> {
                GuiEditorPackets.configureBrush("flatten", "stone", 6, 6, "");
                GuiEditorPackets.applyBrush(regionMin(13).add(4, 4, 4), "");   // 목표 Y = 큐브 중간
            },
            () -> {
                // 8x8 기둥 64개 × 위쪽 4칸 절삭 = 256 제거 → 512 에서 256 으로.
                // 512 면 아무것도 안 깎인 것.
                int solid = solidCount(MC, 13);
                return (solid >= 200 && solid <= 300)
                    ? "PASS solid=" + solid + " (top half levelled off)"
                    : "FAIL solid=" + solid + " (expected ~256; 512 = nothing cut)";
            }, 2));

        // 9e) 표면 페인트 브러시 — 노출된 겉면만 바뀌고 속은 그대로여야 한다
        CASES.add(new Case("brush.paint", 14,
            () -> { selRegion(14, 1, 5); GuiEditorPackets.op("set", "stone"); }, // 6^3 = 216 stone
            () -> {
                GuiEditorPackets.configureBrush("paint", "glass", 6, 1, "");
                GuiEditorPackets.applyBrush(regionMin(14).add(4, 4, 4), "");
            },
            () -> {
                int glass = countOf(MC, 14, "minecraft:glass");
                int stone = countOf(MC, 14, "minecraft:stone");
                // 6^3 정육면체: 겉면 152, 속 64. 겉만 유리로 바뀌고 속 돌은 남아야 한다.
                return (glass >= 100 && stone >= 30)
                    ? "PASS glass=" + glass + " stone(core kept)=" + stone
                    : "FAIL glass=" + glass + " stone=" + stone + " (expected shell painted, core intact)";
            }, 2));

        // 9f) 흩뿌리기 브러시 — core/logic 에 있던 기존 브러시를 인터랙티브 경로에 노출한 것의
        //     대표 검증. 밀도 100%% 로 두면 결정적이다. 표면 위에만 얹히고 원본은 그대로여야 한다.
        CASES.add(new Case("brush.scatter", 15,
            () -> { selRegion(15, 1, 7); GuiEditorPackets.op("set", "stone"); }, // 8^3 = 512, 윗면 y+8
            () -> {
                GuiEditorPackets.configureBrush("scatter", "ground:0:glass", 4, 100, "");
                GuiEditorPackets.applyBrush(regionMin(15).add(4, 10, 4), "");
            },
            () -> {
                int glass = countOf(MC, 15, "minecraft:glass");
                int stone = countOf(MC, 15, "minecraft:stone");
                return (glass >= 20 && stone == 512)
                    ? "PASS glass(scattered on top)=" + glass + " stone(intact)=" + stone
                    : "FAIL glass=" + glass + " stone=" + stone + " (expected glass>=20, stone==512)";
            }, 2));

        // 흩뿌리기를 모든 칸에(cells=all): 밀도 100% 면 공 안의 돌이 빠짐없이 바뀐다
        CASES.add(new Case("brush.scatter_every_cell", 15,
            () -> { selRegion(15, 1, 7); GuiEditorPackets.op("set", "stone"); },
            () -> {
                GuiEditorPackets.configureBrush("scatter", "all:0:glass", 2, 100, "");
                GuiEditorPackets.applyBrush(regionMin(15).add(4, 4, 4), "");
            },
            () -> {
                int glass = countOf(MC, 15, "minecraft:glass");
                int stone = countOf(MC, 15, "minecraft:stone");
                return (glass == 81 && stone == 512 - 81)
                    ? "PASS every one of the ball's 81 cells is glass, stone " + stone
                    : "FAIL glass=" + glass + " stone=" + stone + " (expected 81 and 431)";
            }, 2));

        // 스크립트 브러시 — Axiom 의 Script Brush. 식이 참인 곳에만 칠한다: "y == 0 && x**2+z**2 <= 4"
        //     를 반경 2 로 한 번 찍으면 클릭한 높이에 금 원판 13칸, 그 위·아래는 비어 있다.
        CASES.add(new Case("brush.script_disc", 98,
            () -> {},
            () -> {
                GuiEditorPackets.configureBrush("script", "gold_block|y == 0 && x**2 + z**2 <= 4", 2, 1, "");
                GuiEditorPackets.applyBrush(regionCenter(98), "");
            },
            () -> {
                BlockPos c = regionCenter(98);
                int disc = 0, above = 0, below = 0;
                for (int x = -3; x <= 3; x++) for (int z = -3; z <= 3; z++) {
                    if (serverHas(c.add(x, 0, z), "minecraft:gold_block")) disc++;
                    if (serverHas(c.add(x, 1, z), "minecraft:gold_block")) above++;
                    if (serverHas(c.add(x, -1, z), "minecraft:gold_block")) below++;
                }
                return (disc == 13 && above == 0 && below == 0)
                    ? "PASS the script brush painted exactly its expression: a 13-block disc at the clicked height"
                    : "FAIL disc=" + disc + " (want 13) above=" + above + " below=" + below;
            }, 1));

        // 섞기 브러시 — Axiom 의 Blend. 돌|흙 경계에 한 번 찍으면 경계가 뒤섞인다: 흙 쪽에 돌이,
        //     돌 쪽에 흙이 생기고, 공기는 그대로(모양은 안 바뀌고 재료만 섞인다).
        CASES.add(new Case("brush.blend_seam", 99,
            () -> {
                BlockPos r = regionMin(99);
                GuiEditorPackets.selectPos(1, r.add(1, 1, 1));
                GuiEditorPackets.selectPos(2, r.add(5, 5, 9));
                GuiEditorPackets.op("set", "stone");
                GuiEditorPackets.selectPos(1, r.add(6, 1, 1));
                GuiEditorPackets.selectPos(2, r.add(10, 5, 9));
                GuiEditorPackets.op("set", "dirt");
            },
            () -> {
                GuiEditorPackets.configureBrush("blend", "stone", 3, 1, "");
                GuiEditorPackets.applyBrush(regionMin(99).add(6, 3, 5), "");
            },
            // Each solid cell in the sphere becomes a random pick from its 3x3x3 neighbours, so only the two seam columns
            // (x 5 and 6) can change: 25 stone cells with a 1/3 chance each to turn dirt, 27 dirt cells with 1/3 to turn
            // stone (about 8 and 9). The old "more than 3 on each side" failed 2.28% of correct dabs (100,000 simulated;
            // it failed once with 2); at least 1 on each side fails 0.006%. What never varies is checked exactly: every
            // cell outside the seam columns keeps its block.
            () -> {
                BlockPos r = regionMin(99);
                int stoneOnDirtSide = 0, dirtOnStoneSide = 0, other = 0, air = 0, changedAway = 0;
                for (int x = 1; x <= 10; x++) for (int y = 1; y <= 5; y++) for (int z = 1; z <= 9; z++) {
                    BlockPos p = r.add(x, y, z);
                    boolean stone = serverHas(p, "minecraft:stone"), dirt = serverHas(p, "minecraft:dirt");
                    if (x >= 6 && stone) stoneOnDirtSide++;
                    if (x <= 5 && dirt) dirtOnStoneSide++;
                    if ((x <= 4 && !stone) || (x >= 7 && !dirt)) changedAway++;
                    if (!stone && !dirt) { if (serverHas(p, "minecraft:air")) air++; else other++; }
                }
                boolean aboveKept = serverHas(r.add(6, 6, 5), "minecraft:air");
                return (stoneOnDirtSide >= 1 && dirtOnStoneSide >= 1 && changedAway == 0 && air == 0 && other == 0 && aboveKept)
                    ? "PASS the blend frayed the seam (" + stoneOnDirtSide + " stone on the dirt side, " + dirtOnStoneSide
                        + " dirt on the stone side), only in the two seam columns; nothing became air, nothing new appeared"
                    : "FAIL stoneOnDirtSide=" + stoneOnDirtSide + " dirtOnStoneSide=" + dirtOnStoneSide + " changedAwayFromSeam="
                        + changedAway + " air=" + air + " other=" + other + " airAboveKept=" + aboveKept;
            }, 3));

        // 메우기 브러시 — Axiom 의 Weld. 두 겹 돌 바닥 윗겹에 난 구멍 두 개가 메워지고, 바닥 위
        //     공기는 그대로(위로 자라지 않는다).
        CASES.add(new Case("brush.weld_holes", 104,
            () -> {
                BlockPos r = regionMin(104);
                GuiEditorPackets.selectPos(1, r.add(2, 1, 2));
                GuiEditorPackets.selectPos(2, r.add(8, 2, 8));
                GuiEditorPackets.op("set", "stone");
                GuiEditorPackets.selectPos(1, r.add(4, 2, 5));
                GuiEditorPackets.selectPos(2, r.add(4, 2, 5));
                GuiEditorPackets.op("set", "air");
                GuiEditorPackets.selectPos(1, r.add(6, 2, 5));
                GuiEditorPackets.selectPos(2, r.add(6, 2, 5));
                GuiEditorPackets.op("set", "air");
            },
            () -> {
                GuiEditorPackets.configureBrush("weld", "stone", 3, 1, "");
                GuiEditorPackets.applyBrush(regionMin(104).add(5, 2, 5), "");
            },
            () -> {
                BlockPos r = regionMin(104);
                boolean filled = serverHas(r.add(4, 2, 5), "minecraft:stone") && serverHas(r.add(6, 2, 5), "minecraft:stone");
                int grown = 0;
                for (int x = 2; x <= 8; x++) for (int z = 2; z <= 8; z++) if (!serverHas(r.add(x, 3, z), "minecraft:air")) grown++;
                return (filled && grown == 0)
                    ? "PASS the weld filled both holes with stone and grew nothing above the floor"
                    : "FAIL holesFilled=" + filled + " blocksAboveFloor=" + grown;
            }, 4));

        // 녹이기 브러시 — Axiom 의 Melt (WorldEdit 의 melt 침식). 5×5×5 돌 정육면체 한가운데에 반경 4 로
        //     찍으면 공기 면이 2개 이상인 모서리 12줄·꼭짓점 8개가 사라지고 면은 남는다: 125 − 44 = 81.
        CASES.add(new Case("brush.melt_rounds_cube", 124,
            () -> {
                GuiEditorPackets.selectPos(1, regionMin(124).add(3, 1, 3));
                GuiEditorPackets.selectPos(2, regionMin(124).add(7, 5, 7));
                GuiEditorPackets.op("set", "stone");
            },
            () -> {
                GuiEditorPackets.configureBrush("melt", "stone", 4, 1, "");
                GuiEditorPackets.applyBrush(regionMin(124).add(5, 3, 5), "");
            },
            () -> {
                BlockPos r = regionMin(124);
                int stone = 0;
                for (int x = 3; x <= 7; x++) for (int y = 1; y <= 5; y++) for (int z = 3; z <= 7; z++) {
                    if (serverHas(r.add(x, y, z), "minecraft:stone")) stone++;
                }
                boolean corner = !serverHas(r.add(3, 1, 3), "minecraft:stone");
                boolean edge = !serverHas(r.add(5, 1, 3), "minecraft:stone");
                boolean face = serverHas(r.add(5, 1, 5), "minecraft:stone") && serverHas(r.add(5, 3, 3), "minecraft:stone");
                return (stone == 81 && corner && edge && face)
                    ? "PASS melt wore away the 12 edges and 8 corners of a 5x5x5 cube (81 left), faces kept"
                    : "FAIL stone=" + stone + "/81 cornerGone=" + corner + " edgeGone=" + edge + " facesKept=" + face;
            }, 2));

        // 거칠게 브러시 — Axiom 의 Roughen. 깎기(최소 면 1, 100%)는 정육면체의 겉을 전부 벗겨 3×3×3 만
        //     남기고, 붙이기(최소 면 4)는 바닥의 한 칸 구멍만 메운다(바닥 위 공기는 면이 1 개라 그대로).
        CASES.add(new Case("brush.roughen_remove_add", 125,
            () -> {
                BlockPos r = regionMin(125);
                GuiEditorPackets.selectPos(1, r.add(1, 1, 1));
                GuiEditorPackets.selectPos(2, r.add(5, 5, 5));
                GuiEditorPackets.op("set", "stone");
                GuiEditorPackets.selectPos(1, r.add(7, 1, 1));
                GuiEditorPackets.selectPos(2, r.add(11, 1, 5));
                GuiEditorPackets.op("set", "stone");
                GuiEditorPackets.selectPos(1, r.add(9, 1, 3));
                GuiEditorPackets.selectPos(2, r.add(9, 1, 3));
                GuiEditorPackets.op("set", "air");
            },
            () -> {
                GuiEditorPackets.configureBrush("roughen", "remove:1:100", 4, 1, "");
                GuiEditorPackets.applyBrush(regionMin(125).add(3, 3, 3), "");
            },
            () -> {   // a second dab in the same tick is dropped by the server's 40 ms brush throttle
                GuiEditorPackets.configureBrush("roughen", "add:4:100", 2, 1, "");
                GuiEditorPackets.applyBrush(regionMin(125).add(9, 1, 3), "");
            },
            () -> !serverHas(regionMin(125).add(1, 1, 1), "minecraft:stone"),
            () -> {
                BlockPos r = regionMin(125);
                int core = 0;
                for (int x = 1; x <= 5; x++) for (int y = 1; y <= 5; y++) for (int z = 1; z <= 5; z++) {
                    if (serverHas(r.add(x, y, z), "minecraft:stone")) core++;
                }
                boolean inner = serverHas(r.add(3, 3, 3), "minecraft:stone") && serverHas(r.add(2, 2, 2), "minecraft:stone");
                boolean holeFilled = serverHas(r.add(9, 1, 3), "minecraft:stone");
                boolean aboveAir = onServer(sv -> sv.getOverworld().getBlockState(r.add(9, 2, 3)).isAir(), false);
                return (core == 27 && inner && holeFilled && aboveAir)
                    ? "PASS roughen remove peeled the 5x5x5 cube to its 3x3x3 core; add filled the floor's one-block hole only"
                    : "FAIL cube left=" + core + "/27 innerKept=" + inner + " holeFilled=" + holeFilled + " airAboveKept=" + aboveAir;
            }, 5));

        // 액체 공 — Axiom 의 Fluid Ball. 물 공은 계단 둘레의 공기를 물로 채우고 계단을 물에 잠기게
        //     (waterlogged) 한다. 빼기는 물을 모두 없애고 계단도 말린다. 물리 끔이라 물은 흐르지 않는다.
        CASES.add(new Case("brush.fluid_ball", 126,
            () -> {
                // the case needs physics off (water that doesn't spread): set here, not taken from whatever ran before
                GuiEditorPackets.op("physics", "", 1, "off", "");
                GuiEditorPackets.selectPos(1, regionMin(126).add(5, 5, 5));
                GuiEditorPackets.selectPos(2, regionMin(126).add(5, 5, 5));
                GuiEditorPackets.op("set", "oak_stairs[facing=east,half=bottom,waterlogged=false]");
            },
            () -> {
                GuiEditorPackets.configureBrush("fluid", "water", 2, 1, "");
                GuiEditorPackets.applyBrush(regionMin(126).add(5, 5, 5), "");
            },
            () -> {
                BlockPos r = regionMin(126);
                fluidWaterMid = onServer(sv -> {
                    int n = 0;
                    for (BlockPos q : BlockPos.iterate(r.add(2, 2, 2), r.add(8, 8, 8))) {
                        if (sv.getOverworld().getBlockState(q).isOf(Blocks.WATER)) n++;
                    }
                    return n;
                }, -1);
                fluidLoggedMid = onServer(sv -> {
                    var st = sv.getOverworld().getBlockState(r.add(5, 5, 5));
                    return st.contains(Properties.WATERLOGGED)
                        && st.get(Properties.WATERLOGGED);
                }, false);
                GuiEditorPackets.configureBrush("fluid", "drain", 2, 1, "");
                GuiEditorPackets.applyBrush(r.add(5, 5, 5), "");
            },
            () -> onServer(sv -> sv.getOverworld().getBlockState(regionMin(126).add(5, 6, 5)).isOf(Blocks.WATER), false),
            () -> {
                BlockPos r = regionMin(126);
                int waterLeft = onServer(sv -> {
                    int n = 0;
                    for (BlockPos q : BlockPos.iterate(r.add(1, 1, 1), r.add(9, 9, 9))) {
                        if (sv.getOverworld().getBlockState(q).isOf(Blocks.WATER)) n++;
                    }
                    return n;
                }, -1);
                boolean dry = onServer(sv -> {
                    var st = sv.getOverworld().getBlockState(r.add(5, 5, 5));
                    return st.isOf(Blocks.OAK_STAIRS) && !st.get(Properties.WATERLOGGED);
                }, false);
                return (fluidWaterMid >= 20 && fluidLoggedMid && waterLeft == 0 && dry)
                    ? "PASS a water ball of " + fluidWaterMid + " sources waterlogged the stair; drain emptied it all and dried the stair"
                    : "FAIL water placed=" + fluidWaterMid + " stairWaterlogged=" + fluidLoggedMid + " waterAfterDrain=" + waterLeft
                        + " stairDry=" + dry + " physicsOn=" + EditCases.serverPhysicsEnabled();
            }, 3));

        // 자유 그리기 — Axiom 의 Freehand Draw. 드래그는 몇 칸씩 떨어진 점으로 오는데, 같은 획의 가까운
        //     앞 점과 선으로 이어야 한다: 6 칸 떨어진 두 번의 찍기가 끊김 없는 7 칸 금 줄이 된다.
        CASES.add(new Case("brush.freehand_draw_joins", 127,
            () -> {},
            () -> {
                BlockPos r = regionMin(127);
                GuiEditorPackets.configureBrush("draw", "gold_block", 1, 1, "");
                GuiEditorPackets.applyBrush(r.add(2, 3, 5), "");
                // the next drag dab comes ~150 ms later, as a real drag would (the server drops
                // dabs under 40 ms apart); still well inside the stroke's 700 ms join window
                new Thread(() -> {
                    try { Thread.sleep(150); } catch (InterruptedException ignored) { }
                    MC.execute(() -> GuiEditorPackets.applyBrush(r.add(8, 3, 5), ""));
                }, "editor-test-draw").start();
            },
            () -> {
                BlockPos r = regionMin(127);
                int line = 0;
                for (int x = 2; x <= 8; x++) if (serverHas(r.add(x, 3, 5), "minecraft:gold_block")) line++;
                boolean thin = !serverHas(r.add(5, 4, 5), "minecraft:gold_block") && !serverHas(r.add(5, 3, 6), "minecraft:gold_block");
                return (line == 7 && thin)
                    ? "PASS two dabs 6 blocks apart joined into an unbroken 7-block line, one block thick"
                    : "FAIL line " + line + "/7 (2 = the dabs weren't joined) oneThick=" + thin;
            }, 2));

        // WorldEdit 의 feature / forest 브러시 — 풀밭 위에 minecraft:oak 브러시(반경 3, 밀도 40%)를 한 번 찍으면
        //     나무 여러 그루가 서로 겹치지 않게 선다(한 오버레이에서 생성). 전부 한 번의 되돌리기로 사라진다.
        CASES.add(new Case("brush.feature_forest", 133,
            () -> {
                GuiEditorPackets.selectPos(1, regionMin(133).add(0, 0, 0));
                GuiEditorPackets.selectPos(2, regionMin(133).add(11, 0, 11));
                GuiEditorPackets.op("set", "grass_block");
            },
            () -> {
                GuiEditorPackets.configureBrush("feature", "minecraft:oak", 3, 40, "");
                GuiEditorPackets.applyBrush(regionMin(133).add(6, 0, 6), "");
            },
            () -> {
                BlockPos r = regionMin(133);
                int trunks = 0;
                for (int x = 0; x < REGION; x++)
                    for (int z = 0; z < REGION; z++)
                        if (serverHas(r.add(x, 1, z), "minecraft:oak_log")) trunks++;
                int leaves = countOf(MC, 133, "minecraft:oak_leaves");
                return (trunks >= 2 && leaves >= 30)
                    ? "PASS one dab grew " + trunks + " oak trees on the grass (" + leaves + " leaves)"
                    : "FAIL trunks " + trunks + " (want >= 2), leaves " + leaves;
            }, 2));

        // 중력·클립보드 브러시와 //fall — 중력 브러시는 "적용됨" 이라고만 하고 아무것도 안 했고, 클립보드 브러시도
        //     그랬다. 공중의 금이 돌 위로 떨어져야 하고, 클립보드(다이아 한 칸)는 클릭한 곳에 붙고, edit fall 은
        //     선택 안에 떠 있는 에메랄드를 바닥으로 내린다.
        CASES.add(new Case("brush.gravity_clipboard_fall", 153,
            () -> {
                gravityStep = -1;
                BlockPos r = regionMin(153);
                for (Object[] b : new Object[][]{{r.add(3, 1, 3), "stone"}, {r.add(3, 5, 3), "gold_block"}, {r.add(8, 1, 8), "diamond_block"},
                        {r.add(10, 1, 2), "stone"}, {r.add(10, 6, 2), "emerald_block"}}) {
                    GuiEditorPackets.selectPos(1, (BlockPos) b[0]);
                    GuiEditorPackets.selectPos(2, (BlockPos) b[0]);
                    GuiEditorPackets.op("set", (String) b[1]);
                }
            },
            () -> {},
            () -> {},
            () -> {
                BlockPos r = regionMin(153);
                if (gravityStep < 0) {
                    // the cold first sets can take over a second: copy only once the diamond is there
                    if (!(serverHas(r.add(8, 1, 8), "minecraft:diamond_block") && serverHas(r.add(10, 6, 2), "minecraft:emerald_block"))) return false;
                    GuiEditorPackets.configureBrush("gravity", "stone", 3, 1, "");
                    GuiEditorPackets.applyBrush(r.add(3, 4, 3), "");
                    runCommand("selection pos1 " + xyz(r.add(8, 1, 8)).replace(',', ' '));
                    runCommand("selection pos2 " + xyz(r.add(8, 1, 8)).replace(',', ' '));
                    runCommand("clipboard copy");
                    runCommand("selection pos1 " + xyz(r.add(10, 1, 2)).replace(',', ' '));
                    runCommand("selection pos2 " + xyz(r.add(10, 8, 2)).replace(',', ' '));
                    runCommand("edit fall");
                    runRaw("item replace entity @s weapon.mainhand with minecraft:stick");
                    runCommand("tool brush clipboard");
                    teleportLooking(r.add(4, 3, 5), 0f, 90f);
                    gravityStep = 0;
                    return false;
                }
                if (gravityStep == 0) {
                    if (!(playerNear(r.add(5, 1, 5), 4.5) && MC.player.getMainHandStack().isOf(Items.STICK))) return false;
                    rightClickBlock(r.add(4, 0, 5));   // the clipboard lands centred on the clicked cell
                }
                return ++gravityStep > 12;
            },
            () -> {
                BlockPos r = regionMin(153);
                boolean fell = serverHas(r.add(3, 2, 3), "minecraft:gold_block") && serverHas(r.add(3, 5, 3), "minecraft:air");
                boolean settled = serverHas(r.add(10, 2, 2), "minecraft:emerald_block") && serverHas(r.add(10, 6, 2), "minecraft:air");
                boolean pasted = serverHas(r.add(4, 0, 5), "minecraft:diamond_block");
                runCommand("tool unbind");
                runRaw("item replace entity @s weapon.mainhand with minecraft:air");
                return (fell && settled && pasted)
                    ? "PASS the gravity brush dropped the gold onto the stone; edit fall settled the emerald; the clipboard brush pasted the diamond on the clicked cell"
                    : "FAIL gravity " + fell + ", fall " + settled + ", clipboard " + pasted;
            }, 8));

        // FastAsyncWorldEdit 의 catenary 브러시 — 한쪽 끝, 다른 쪽 끝을 차례로 찍으면 그 사이에 줄이 늘어진다. 높이가
        //     같은 두 점(9칸 떨어짐)에 늘어짐 1.5 면 양 끝은 금이고, 가운데는 곧은 선보다 한참 아래로 처진다.
        CASES.add(new Case("brush.catenary_hangs", 157,
            () -> GuiEditorPackets.configureBrush("catenary", "gold_block", 1, 150, ""),
            () -> dabStep = 0,
            () -> { },
            // one dab every other tick: the server drops dabs closer than 40 ms (drag painting)
            () -> dabs(regionMin(157).add(1, 10, 5), regionMin(157).add(10, 10, 5)),
            () -> {
                BlockPos r = regionMin(157);
                boolean ends = serverHas(r.add(1, 10, 5), "minecraft:gold_block") && serverHas(r.add(10, 10, 5), "minecraft:gold_block");
                int gold = countIn(new BlockPos[]{r, r.add(REGION - 1, REGION - 1, REGION - 1)}, "minecraft:gold_block");
                int lowest = Integer.MAX_VALUE;
                for (int y = 0; y < REGION; y++) {
                    if (serverHas(r.add(5, y, 5), "minecraft:gold_block") || serverHas(r.add(6, y, 5), "minecraft:gold_block")) lowest = Math.min(lowest, y);
                }
                boolean straightEmpty = !serverHas(r.add(5, 10, 5), "minecraft:gold_block") && !serverHas(r.add(6, 10, 5), "minecraft:gold_block");
                return (ends && gold >= 12 && lowest <= 7 && straightEmpty)
                    ? "PASS the rope runs between the two clicks (" + gold + " gold) and sags to y+" + lowest + " in the middle"
                    : "FAIL ends " + ends + ", gold " + gold + ", lowest in the middle y+" + lowest + ", straight line empty " + straightEmpty;
            }, 1));

        // FastAsyncWorldEdit 의 surfacespline 브러시 — 땅 위의 점을 찍고 마지막 점을 한 번 더 찍으면 그 사이 길이
        //     지면을 따라 칠해진다. 돌 바닥(y+1)과 계단(x 6-10 은 y+3)에서, 길은 낮은 쪽에선 y+1, 높은 쪽에선 y+3
        //     표면에 놓이고 허공엔 없다.
        CASES.add(new Case("brush.surfacespline_on_ground", 158,
            () -> {
                BlockPos r = regionMin(158);
                GuiEditorPackets.selectPos(1, r.add(0, 1, 3));
                GuiEditorPackets.selectPos(2, r.add(10, 1, 7));
                GuiEditorPackets.op("set", "stone");
                GuiEditorPackets.selectPos(1, r.add(6, 2, 3));
                GuiEditorPackets.selectPos(2, r.add(10, 3, 7));
                GuiEditorPackets.op("set", "stone");
            },
            () -> {
                GuiEditorPackets.configureBrush("surfacespline", "gold_block", 1, 1, "");
                dabStep = 0;
            },
            () -> { },
            () -> serverHas(regionMin(158).add(10, 3, 7), "minecraft:stone")
                && dabs(regionMin(158).add(1, 1, 5), regionMin(158).add(9, 3, 5), regionMin(158).add(9, 3, 5)),
            () -> {
                BlockPos r = regionMin(158);
                boolean low = serverHas(r.add(3, 1, 5), "minecraft:gold_block");
                boolean high = serverHas(r.add(8, 3, 5), "minecraft:gold_block");
                int gold = countIn(new BlockPos[]{r, r.add(REGION - 1, REGION - 1, REGION - 1)}, "minecraft:gold_block");
                int floating = 0;
                for (int x = 0; x <= 10; x++) for (int y = 2; y < REGION; y++) {
                    int ground = x >= 6 ? 3 : 1;
                    if (y > ground && serverHas(r.add(x, y, 5), "minecraft:gold_block")) floating++;
                }
                return (low && high && gold >= 9 && floating == 0)
                    ? "PASS the path lies on the stone: y+1 on the low side, y+3 on the step (" + gold + " gold, none in the air)"
                    : "FAIL low " + low + ", high " + high + ", gold " + gold + ", above the ground " + floating;
            }, 3));

        // FastAsyncWorldEdit 의 sweep 브러시 — 점들을 찍고 마지막 점을 한 번 더 찍으면 클립보드가 그 곡선을 따라
        //     이어 놓인다. 두께 1·폭 3·높이 2 의 금 단면을 복사해 x 3→10 으로 쓸면, 가운데 x 6 에도 폭 3(z 5-7)·높이
        //     2(y 5-6) 단면이 서고 그 위(y 7)는 비어 있다.
        CASES.add(new Case("brush.sweep_clipboard", 160,
            () -> {
                BlockPos r = regionMin(160);
                GuiEditorPackets.selectPos(1, r.add(1, 1, 1));
                GuiEditorPackets.selectPos(2, r.add(1, 2, 3));
                GuiEditorPackets.op("set", "gold_block");
            },
            () -> {
                BlockPos r = regionMin(160);
                runCommand("selection pos1 " + xyz(r.add(1, 1, 1)).replace(',', ' '));
                runCommand("selection pos2 " + xyz(r.add(1, 2, 3)).replace(',', ' '));
                runCommand("clipboard copy");
                GuiEditorPackets.configureBrush("sweep", "stone", 1, 1, "");
                dabStep = 0;
                sweepStalled = false;
            },
            () -> { },
            () -> {
                // -PeditorTestFlag=sweepStall: the game stalls 1.5 s just before the dabs (the failing run had slept
                // 50 minutes here), so the ticks that follow run back to back to catch up
                if (Boolean.getBoolean("buildpali.editorTest.sweepStall") && !sweepStalled) {
                    sweepStalled = true;
                    try { Thread.sleep(1500); } catch (InterruptedException ignored) { }
                    return false;
                }
                return serverHas(regionMin(160).add(1, 2, 3), "minecraft:gold_block")
                    && dabs(regionMin(160).add(3, 5, 6), regionMin(160).add(10, 5, 6), regionMin(160).add(10, 5, 6));
            },
            () -> {
                BlockPos r = regionMin(160);
                boolean section = serverHas(r.add(6, 5, 5), "minecraft:gold_block") && serverHas(r.add(6, 5, 6), "minecraft:gold_block")
                    && serverHas(r.add(6, 5, 7), "minecraft:gold_block") && serverHas(r.add(6, 6, 6), "minecraft:gold_block");
                boolean nothingAbove = !serverHas(r.add(6, 7, 6), "minecraft:gold_block");
                int gold = countIn(new BlockPos[]{r, r.add(REGION - 1, REGION - 1, REGION - 1)}, "minecraft:gold_block");
                return (section && nothingAbove && gold >= 6 + 6 * 7)
                    ? "PASS the clipboard's 1x3x2 section runs along the curve (" + gold + " gold), two high, three wide"
                    : "FAIL section at x+6 " + section + ", nothing above " + nothingAbove + ", gold " + gold;
            }, 2));

        // FastAsyncWorldEdit 의 image 브러시 — 그림을 땅에 칠한다. 잔디 바닥 가운데 반경 2 로 찍으면 빨강·파랑·흰
        //     블록이 바닥 층(y+1)에 생기고, 바닥 위(y+2)엔 아무것도 없다.
        CASES.add(new Case("brush.image_paints_ground", 161,
            () -> {
                writeColourPng();
                BlockPos r = regionMin(161);
                GuiEditorPackets.selectPos(1, r.add(2, 1, 2));
                GuiEditorPackets.selectPos(2, r.add(9, 1, 9));
                GuiEditorPackets.op("set", "grass_block");
            },
            () -> GuiEditorPackets.configureBrush("image", "bp_test_colour|none|", 2, 1, ""),
            () -> GuiEditorPackets.applyBrush(regionMin(161).add(5, 1, 5), ""),
            () -> serverHas(regionMin(161).add(9, 1, 9), "minecraft:grass_block"),
            () -> {
                BlockPos r = regionMin(161);
                int red = 0, blue = 0, white = 0, above = 0;
                for (BlockPos p : BlockPos.iterate(r.add(0, 1, 0), r.add(REGION - 1, 1, REGION - 1))) {
                    String id = Registries.BLOCK.getId(MC.world.getBlockState(p).getBlock()).getPath();
                    if (id.startsWith("red_")) red++;
                    else if (id.startsWith("blue_") || id.startsWith("light_blue_")) blue++;
                    else if (id.startsWith("white_")) white++;
                }
                for (BlockPos p : BlockPos.iterate(r.add(0, 2, 0), r.add(REGION - 1, 2, REGION - 1))) {
                    if (!MC.world.getBlockState(p).isAir()) above++;
                }
                return (red > 0 && blue > 0 && white > 0 && above == 0)
                    ? "PASS the picture is on the ground: " + red + " red, " + blue + " blue, " + white + " white, nothing above"
                    : "FAIL red " + red + ", blue " + blue + ", white " + white + ", above the ground " + above;
            }, 2));

        // FastAsyncWorldEdit 의 shatter 브러시 — 브러시 안의 땅이 조각으로 갈라진다. 9×5×9 돌 덩어리 가운데를 반경 4,
        //     조각 6 으로 찍으면 돌이 틈으로 줄지만 절반 넘게 남는다.
        CASES.add(new Case("brush.shatter_cracks", 162,
            () -> {
                BlockPos r = regionMin(162);
                GuiEditorPackets.selectPos(1, r.add(1, 1, 1));
                GuiEditorPackets.selectPos(2, r.add(9, 5, 9));
                GuiEditorPackets.op("set", "stone");
            },
            () -> GuiEditorPackets.configureBrush("shatter", "air", 4, 6, ""),
            () -> GuiEditorPackets.applyBrush(regionMin(162).add(5, 3, 5), ""),
            () -> serverHas(regionMin(162).add(9, 5, 9), "minecraft:stone"),
            () -> {
                BlockPos r = regionMin(162);
                int stone = countIn(new BlockPos[]{r.add(1, 1, 1), r.add(9, 5, 9)}, "minecraft:stone");
                return (stone < 405 && stone > 405 / 2)
                    ? "PASS the stone cracked into pieces: " + (405 - stone) + " of 405 blocks opened along the cracks"
                    : "FAIL stone left " + stone + " of 405 (want fewer, but more than half)";
            }, 2));

        // FastAsyncWorldEdit 의 /secondary — 한 아이템에 왼쪽 클릭 브러시. 막대에 금 구(반경 1)를 왼쪽 클릭으로 걸고
        //     돌 바닥을 왼쪽 클릭하면, 블록이 부서지는 대신 금이 된다.
        CASES.add(new Case("brush.secondary_left_click", 166,
            () -> {
                BlockPos r = regionMin(166);
                GuiEditorPackets.selectPos(1, r.add(3, 1, 3));
                GuiEditorPackets.selectPos(2, r.add(7, 1, 7));
                GuiEditorPackets.op("set", "stone");
            },
            () -> {
                runRaw("item replace entity @s weapon.mainhand with minecraft:stick");
                runCommand("tool secondary sphere gold_block 1");
                teleportLooking(regionMin(166).add(5, 4, 5), 0f, 90f);
                leftStep = 0;
            },
            () -> { },
            () -> {
                BlockPos r = regionMin(166);
                if (leftStep == 0) {
                    if (!(playerNear(r.add(5, 4, 5), 1.5) && MC.player.getMainHandStack().isOf(Items.STICK)
                            && serverHas(r.add(7, 1, 7), "minecraft:stone"))) return false;
                    leftClickBlock(r.add(5, 1, 5));
                }
                return ++leftStep > 20;
            },
            () -> {
                BlockPos r = regionMin(166);
                boolean gold = serverHas(r.add(5, 1, 5), "minecraft:gold_block") && serverHas(r.add(5, 2, 5), "minecraft:gold_block");
                runCommand("tool unbind");
                runRaw("item replace entity @s weapon.mainhand with minecraft:air");
                leftStep = 0;
                return gold
                    ? "PASS a left click with the stick painted the gold sphere instead of breaking the stone"
                    : "FAIL no gold where the left click landed (" + (serverHas(r.add(5, 1, 5), "minecraft:air") ? "the stone was broken" : "nothing happened") + ")";
            }, 2));

        // WorldEdit 의 아이템 브러시(//brush apply ... item) — 브러시 안의 블록에 아이템을 쓴다. 다이아 괭이(반경 2)로 흙
        //     바닥을 오른쪽 클릭하면 원판 안 흙이 경작지가 되고, undo 가 되돌린다(아이템 사용은 월드를 바로 바꾸지만
        //     세션으로 다시 쓴다).
        CASES.add(new Case("brush.item_hoe_tills", 167,
            () -> {
                BlockPos r = regionMin(167);
                GuiEditorPackets.selectPos(1, r.add(3, 1, 3));
                GuiEditorPackets.selectPos(2, r.add(7, 1, 7));
                GuiEditorPackets.op("set", "dirt");
            },
            () -> {
                runRaw("item replace entity @s weapon.mainhand with minecraft:stick");
                runCommand("tool brush item minecraft:diamond_hoe 2");
                teleportLooking(regionMin(167).add(5, 4, 5), 0f, 90f);
                itemStep = 0;
            },
            () -> { },
            () -> {
                BlockPos r = regionMin(167);
                if (itemStep == 0) {
                    if (!(playerNear(r.add(5, 4, 5), 1.5) && MC.player.getMainHandStack().isOf(Items.STICK)
                            && serverHas(r.add(7, 1, 7), "minecraft:dirt"))) return false;
                    rightClickBlock(r.add(5, 1, 5));
                }
                return ++itemStep > 20;
            },
            () -> {
                BlockPos r = regionMin(167);
                int farmland = countIn(new BlockPos[]{r.add(3, 1, 3), r.add(7, 1, 7)}, "minecraft:farmland");
                boolean corner = serverHas(r.add(3, 1, 3), "minecraft:dirt");   // outside the disc
                runCommand("tool unbind");
                runRaw("item replace entity @s weapon.mainhand with minecraft:air");
                itemStep = 0;
                return (farmland >= 10 && corner)
                    ? "PASS the hoe brush tilled " + farmland + " dirt blocks in its disc into farmland; the corner stayed dirt"
                    : "FAIL farmland " + farmland + " (want the disc's 13), corner still dirt " + corner;
            }, 2));

        // FastAsyncWorldEdit 의 /scroll — 도구를 든 채 휠이 슬롯 대신 브러시를 바꾼다. 막대에 금 구(크기 1)와 scroll size
        //     를 걸고 휠을 두 번 올리면(슬롯 하나 앞으로 두 번) 크기 3 이 되고 슬롯은 제자리다. 찍으면 금이 80칸 넘게.
        CASES.add(new Case("brush.scroll_size", 169,
            () -> {
                BlockPos a = regionMin(169).add(5, 5, 5);
                GuiEditorPackets.selectPos(1, a);
                GuiEditorPackets.selectPos(2, a);
                GuiEditorPackets.op("set", "stone");
            },
            () -> {
                scrollStep = 0;
                MC.player.getInventory().selectedSlot = 0;
            },
            () -> { },
            () -> {
                BlockPos r = regionMin(169);
                int step = scrollStep++;
                if (step == 4) {
                    runRaw("item replace entity @s weapon.mainhand with minecraft:stick");
                    runCommand("tool brush sphere gold_block 1");
                    runCommand("tool scroll size");
                    teleportLooking(r.add(5, 9, 5), 0f, 90f);
                }
                if (step < 12) return false;
                if (step == 12) {
                    if (!(MC.player.getMainHandStack().isOf(Items.STICK) && playerNear(r.add(5, 9, 5), 1.5)
                            && serverHas(r.add(5, 5, 5), "minecraft:stone"))) {
                        scrollStep = 12;
                        return false;
                    }
                    MC.player.getInventory().selectedSlot = 8;   // the wheel up from slot 0
                }
                if (step == 18) MC.player.getInventory().selectedSlot = 8;
                if (step == 24) scrollSlotAfter = MC.player.getInventory().selectedSlot;
                if (step == 25) rightClickBlock(r.add(5, 5, 5));
                return step > 45;
            },
            () -> {
                BlockPos r = regionMin(169);
                int gold = countIn(new BlockPos[]{r, r.add(REGION - 1, REGION - 1, REGION - 1)}, "minecraft:gold_block");
                runCommand("tool scroll none");
                runCommand("tool unbind");
                runRaw("item replace entity @s weapon.mainhand with minecraft:air");
                scrollStep = 0;
                return (gold >= 80 && scrollSlotAfter == 0)
                    ? "PASS two wheel-ups grew the brush to 3 (" + gold + " gold) and the hotbar stayed on slot 0"
                    : "FAIL gold " + gold + " (a size-3 sphere is 80+), slot after the wheel " + scrollSlotAfter;
            }, 2));

        // FastAsyncWorldEdit 의 /transform 과 /smask — 브러시가 쓰는 자리와 보는 블록. 금 구(크기 1)에 offset 0 4 0 을
        //     걸면 찍은 돌 위 4칸에 금이 서고 돌은 그대로; 표면 브러시에 smask stone 을 걸면 흙 뚜껑 아래 돌(흙을 공기로
        //     보니 겉이 된다)까지 금이 된다.
        CASES.add(new Case("brush.transform_and_smask", 170,
            () -> {
                BlockPos r = regionMin(170);
                GuiEditorPackets.selectPos(1, r.add(2, 3, 2));
                GuiEditorPackets.selectPos(2, r.add(2, 3, 2));
                GuiEditorPackets.op("set", "stone");
                GuiEditorPackets.selectPos(1, r.add(7, 1, 7));
                GuiEditorPackets.selectPos(2, r.add(9, 2, 9));
                GuiEditorPackets.op("set", "stone");
                GuiEditorPackets.selectPos(1, r.add(7, 3, 7));
                GuiEditorPackets.selectPos(2, r.add(9, 3, 9));
                GuiEditorPackets.op("set", "dirt");
            },
            () -> extraStep = 0,
            () -> { },
            () -> {
                BlockPos r = regionMin(170);
                int step = extraStep++;
                if (step == 0) {
                    if (!(serverHas(r.add(2, 3, 2), "minecraft:stone") && serverHas(r.add(9, 3, 9), "minecraft:dirt"))) {
                        extraStep = 0;
                        return false;
                    }
                    runRaw("item replace entity @s weapon.mainhand with minecraft:stick");
                    runCommand("tool brush sphere gold_block 1");
                    runCommand("tool transform offset 0 4 0");
                    teleportLooking(r.add(5, 6, 5), 0f, 90f);
                }
                if (step == 10) rightClickBlock(r.add(2, 3, 2));
                if (step == 20) {
                    runCommand("tool transform none");
                    runCommand("tool brush surface gold_block 2");
                    runCommand("tool source stone");
                }
                if (step == 30) rightClickBlock(r.add(8, 3, 8));
                return step > 50;
            },
            () -> {
                BlockPos r = regionMin(170);
                boolean moved = serverHas(r.add(2, 7, 2), "minecraft:gold_block") && serverHas(r.add(2, 3, 2), "minecraft:stone");
                boolean under = serverHas(r.add(8, 2, 8), "minecraft:gold_block") && serverHas(r.add(8, 3, 8), "minecraft:dirt");
                runCommand("tool source none");
                runCommand("tool unbind");
                runRaw("item replace entity @s weapon.mainhand with minecraft:air");
                extraStep = 0;
                return (moved && under)
                    ? "PASS the offset transform painted 4 above the click (the stone stayed); smask stone painted the stone under the dirt cap"
                    : "FAIL offset transform " + moved + ", smask surface under the dirt " + under;
            }, 5));

        // FastAsyncWorldEdit 의 //savebrush·//loadbrush·/listbrush — 금 구 브러시(반경 1)에 마스크 air 를 걸어 저장하고,
        //     풀었다가 불러와 돌을 우클릭하면 돌은 그대로(마스크도 돌아왔다), 둘레 빈칸은 금(브러시가 돌아왔다).
        //     brush saved 목록에 이름이 나온다.
        CASES.add(new Case("brush.save_load", 177,
            () -> {
                BlockPos r = regionMin(177);
                GuiEditorPackets.selectPos(1, r.add(5, 1, 5));
                GuiEditorPackets.selectPos(2, r.add(5, 1, 5));
                GuiEditorPackets.op("set", "stone");
            },
            () -> extraStep = 0,
            () -> { },
            () -> {
                BlockPos r = regionMin(177);
                int step = extraStep++;
                if (step == 0) {
                    if (!serverHas(r.add(5, 1, 5), "minecraft:stone")) {
                        extraStep = 0;
                        return false;
                    }
                    runRaw("item replace entity @s weapon.mainhand with minecraft:stick");
                    runCommand("tool brush sphere gold_block 1");
                    runCommand("tool mask air");
                    runCommand("custom brush save bp_probe");
                    runCommand("tool unbind");
                    runCommand("custom brush load bp_probe");
                    chatMark = CHAT.size();
                    runCommand("custom brush list");
                    teleportLooking(r.add(5, 6, 5), 0f, 90f);
                }
                if (step == 10) rightClickBlock(r.add(5, 1, 5));
                return step > 30;
            },
            () -> {
                BlockPos r = regionMin(177);
                boolean painted = serverHas(r.add(5, 2, 5), "minecraft:gold_block") && serverHas(r.add(4, 1, 5), "minecraft:gold_block");
                boolean masked = serverHas(r.add(5, 1, 5), "minecraft:stone");
                boolean listed = chatSince(chatMark, "[bp_probe]");
                runCommand("tool unbind");
                runRaw("item replace entity @s weapon.mainhand with minecraft:air");
                try {
                    Files.deleteIfExists(net.fabricmc.loader.api.FabricLoader.getInstance().getGameDir()
                        .resolve("buildpali").resolve("brushes").resolve("bp_probe.bpbrush"));
                } catch (Exception ignored) {
                    // a probe left behind is harmless
                }
                extraStep = 0;
                return (painted && masked && listed)
                    ? "PASS the loaded brush painted gold around the click and its saved air mask kept the stone; brush saved listed it"
                    : "FAIL loaded brush painted " + painted + ", saved mask kept the stone " + masked + ", listed " + listed;
            }, 2));

        // /bp selection face and /bp tool apply work on the block looked at, not on the cell the player stands in
        CASES.add(new Case("brush.commands_use_looked_at", 382,
            () -> {
                BlockPos r = regionMin(382);
                GuiEditorPackets.selectPos(1, r.add(3, 1, 3));
                GuiEditorPackets.selectPos(2, r.add(7, 1, 7));
                GuiEditorPackets.op("set", "stone");
            },
            () -> extraStep = 0,
            () -> { },
            () -> {
                BlockPos r = regionMin(382);
                int step = extraStep++;
                if (step == 0) {
                    if (!serverHas(r.add(7, 1, 7), "minecraft:stone")) {
                        extraStep = 0;
                        return false;
                    }
                    runCommand("selection clear");
                    // a brush set up in the editor window must not stand in for the one in the hand
                    GuiEditorPackets.configureBrush("sphere", "glass", 3, 1, "");
                    teleportLooking(r.add(5, 8, 5), 0f, 90f);
                }
                if (step == 10) { runCommand("selection face"); runCommand("edit set gold_block"); }
                if (step == 25) {
                    runRaw("item replace entity @s weapon.mainhand with minecraft:stick");
                    runCommand("tool brush sphere diamond_block 1");
                    runCommand("tool apply");
                }
                return step > 45;
            },
            () -> {
                BlockPos r = regionMin(382);
                // the corners lie outside the brush, which paints over the middle afterwards
                boolean face = serverHas(r.add(3, 1, 3), "minecraft:gold_block") && serverHas(r.add(7, 1, 7), "minecraft:gold_block");
                boolean applied = serverHas(r.add(5, 1, 5), "minecraft:diamond_block") && serverHas(r.add(5, 2, 5), "minecraft:diamond_block");
                boolean feet = serverHas(r.add(5, 8, 5), "minecraft:diamond_block");
                runCommand("tool unbind");
                runRaw("item replace entity @s weapon.mainhand with minecraft:air");
                extraStep = 0;
                return face && applied && !feet
                    ? "PASS selection face took the 5x5 face looked at; tool apply painted there, not at the feet"
                    : "FAIL face " + face + ", brush at the block looked at " + applied + ", at the feet " + feet + "; on the server "
                        + onServer(sv -> sv.getOverworld().getBlockState(r.add(3, 1, 3)) + " " + sv.getOverworld().getBlockState(r.add(7, 1, 7))
                            + " " + sv.getOverworld().getBlockState(r.add(5, 1, 5)), "no answer");
            }, 3));

        // A macro given its own root command: /name plays it
        CASES.add(new Case("commands.macro_root_plays", 383,
            () -> {
                BlockPos r = regionMin(383);
                GuiEditorPackets.selectPos(1, r.add(2, 1, 2));
                GuiEditorPackets.selectPos(2, r.add(2, 1, 2));
                GuiEditorPackets.op("set", "stone");
            },
            () -> extraStep = 0,
            () -> { },
            () -> {
                BlockPos r = regionMin(383);
                int step = extraStep++;
                if (step == 0) {
                    if (!serverHas(r.add(2, 1, 2), "minecraft:stone")) {
                        extraStep = 0;
                        return false;
                    }
                    runCommand("custom macro record bpt_macro");
                    runCommand("edit set diamond_block");
                    runCommand("custom macro stop");
                    runCommand("custom macro root add bpt_macro");
                }
                if (step == 10) {
                    GuiEditorPackets.selectPos(1, r.add(5, 1, 5));
                    GuiEditorPackets.selectPos(2, r.add(6, 1, 5));
                }
                if (step == 15) runRaw("/bpt_macro");
                return step > 35;
            },
            () -> {
                BlockPos r = regionMin(383);
                boolean recorded = serverHas(r.add(2, 1, 2), "minecraft:diamond_block");
                boolean played = serverHas(r.add(5, 1, 5), "minecraft:diamond_block") && serverHas(r.add(6, 1, 5), "minecraft:diamond_block");
                runCommand("custom macro root delete bpt_macro");
                runCommand("custom macro delete bpt_macro");
                extraStep = 0;
                return recorded && played
                    ? "PASS /bpt_macro played the recorded edit on the new selection"
                    : "FAIL recorded " + recorded + ", played by its root command " + played;
            }, 3));

        // The command brush: $x $y $z $size and $calc in its commands are the clicked block and the radius; a place in
        //     braces is refused when the brush is bound (the brush bound before stays).
        CASES.add(new Case("brush.command_places", 380,
            () -> {
                BlockPos r = regionMin(380);
                GuiEditorPackets.selectPos(1, r.add(5, 1, 5));
                GuiEditorPackets.selectPos(2, r.add(5, 1, 5));
                GuiEditorPackets.op("set", "stone");
            },
            () -> extraStep = 0,
            () -> { },
            () -> {
                BlockPos r = regionMin(380);
                int step = extraStep++;
                if (step == 0) {
                    if (!serverHas(r.add(5, 1, 5), "minecraft:stone")) {
                        extraStep = 0;
                        return false;
                    }
                    runRaw("item replace entity @s weapon.mainhand with minecraft:stick");
                    runCommand("tool brush command 1 bp generate sphere gold_block $size at=$x,$calc($y+2),$z");
                    chatMark = CHAT.size();
                    runCommand("tool brush command 3 bp generate sphere dirt {size} at={x},{y},{z}");
                    teleportLooking(r.add(5, 6, 5), 0f, 90f);
                }
                if (step == 10) rightClickBlock(r.add(5, 1, 5));
                return step > 30;
            },
            () -> {
                BlockPos r = regionMin(380);
                boolean above = serverHas(r.add(5, 3, 5), "minecraft:gold_block") && serverHas(r.add(4, 3, 5), "minecraft:gold_block");
                boolean kept = serverHas(r.add(5, 1, 5), "minecraft:stone") && !serverHas(r.add(3, 3, 5), "minecraft:gold_block");
                boolean told = chatSince(chatMark, "$size");
                runCommand("tool unbind");
                runRaw("item replace entity @s weapon.mainhand with minecraft:air");
                extraStep = 0;
                return above && kept && told
                    ? "PASS a radius 1 gold sphere stands 2 above the click; {size} was refused with $size"
                    : "FAIL sphere 2 above " + above + ", the rest kept " + kept + ", refusal shows $size " + told;
            }, 2));

        // FastAsyncWorldEdit 의 spline 브러시 — 높이와 깊이가 다른 흰 양털 줄 둘을 클릭(각각 모양), 두 번째를 한 번 더
        //     클릭하면 두 줄 사이가 금 곡선들로 이어진다(가운데 높이를 지나고, 줄 너비 밖으로는 안 나간다).
        CASES.add(new Case("brush.spline_joins_shapes", 182,
            () -> { },
            () -> {
                BlockPos r = regionMin(182);
                runCommand("selection pos1 " + (r.getX() + 2) + " " + (r.getY() + 2) + " " + (r.getZ() + 2));
                runCommand("selection pos2 " + (r.getX() + 6) + " " + (r.getY() + 2) + " " + (r.getZ() + 2));
                runCommand("edit set white_wool");
                runCommand("selection pos1 " + (r.getX() + 2) + " " + (r.getY() + 6) + " " + (r.getZ() + 9));
                runCommand("selection pos2 " + (r.getX() + 6) + " " + (r.getY() + 6) + " " + (r.getZ() + 9));
                runCommand("edit set white_wool");
                extraStep = 0;
            },
            () -> { },
            () -> {
                BlockPos r = regionMin(182);
                int step = extraStep++;
                if (step == 0) {
                    if (!serverHas(r.add(6, 6, 9), "minecraft:white_wool")) {
                        extraStep = 0;
                        return false;
                    }
                    runRaw("item replace entity @s weapon.mainhand with minecraft:stick");
                    runCommand("tool brush spline gold_block 10");
                    teleportLooking(r.add(2, 6, 2), 0f, 90f);
                }
                if (step == 10) rightClickBlock(r.add(2, 2, 2));           // the first shape
                if (step == 20) teleportLooking(r.add(2, 10, 9), 0f, 90f);
                if (step == 30) rightClickBlock(r.add(2, 6, 9));           // the second
                if (step == 40) rightClickBlock(r.add(2, 6, 9));           // the same spot again: join
                return step > 70;
            },
            () -> {
                BlockPos r = regionMin(182);
                String skin = onServer(sv -> {
                    var w = sv.getOverworld();
                    int between = 0, outside = 0, middle = 0;
                    for (int x = 0; x <= 11; x++)
                        for (int y = 0; y <= 11; y++)
                            for (int z = 0; z <= 11; z++) {
                                if (!w.getBlockState(r.add(x, y, z)).isOf(Blocks.GOLD_BLOCK)) continue;
                                if (x < 2 || x > 6) outside++;
                                else if (z >= 3 && z <= 8) between++;
                                if (x == 4 && (z == 5 || z == 6) && y >= 3 && y <= 5) middle++;
                            }
                    return between + "/" + outside + "/" + middle;
                }, "?");
                String[] n = skin.split("/");
                runCommand("tool unbind");
                runRaw("item replace entity @s weapon.mainhand with minecraft:air");
                extraStep = 0;
                boolean ok = n.length == 3 && Integer.parseInt(n[0]) >= 15 && n[1].equals("0") && Integer.parseInt(n[2]) >= 1;
                return (ok ? "PASS " : "FAIL ") + "gold between the rows / outside their width / halfway along the middle curve: " + skin;
            }, 5));

        // 틈 메우기(fillgaps) 브러시, WorldEdit 의 dilate — 바닥과 그 위에 선 벽이 만나는 안쪽 모서리 공기 칸(면 두 개가 돌)이 채워지고,
        //     바닥 위의 평평한 곳과 벽의 옆면은 그대로다.
        CASES.add(new Case("brush.fillgaps_fills_inside_corner", 139,
            () -> {
                BlockPos r = regionMin(139);
                GuiEditorPackets.selectPos(1, r.add(2, 1, 2));
                GuiEditorPackets.selectPos(2, r.add(9, 1, 9));
                GuiEditorPackets.op("set", "stone");
                GuiEditorPackets.selectPos(1, r.add(5, 2, 2));
                GuiEditorPackets.selectPos(2, r.add(5, 5, 9));
                GuiEditorPackets.op("set", "stone");
            },
            () -> {
                GuiEditorPackets.configureBrush("fillgaps", "stone", 3, 1, "");
                GuiEditorPackets.applyBrush(regionMin(139).add(5, 2, 5), "");
            },
            () -> {
                BlockPos r = regionMin(139);
                boolean east = serverHas(r.add(6, 2, 5), "minecraft:stone"), west = serverHas(r.add(4, 2, 5), "minecraft:stone");
                boolean flat = !serverHas(r.add(7, 2, 5), "minecraft:stone") && !serverHas(r.add(6, 6, 5), "minecraft:stone");
                return (east && west && flat)
                    ? "PASS fillgaps filled both inside corners of the floor and wall; flat floor and the wall's side stayed"
                    : "FAIL east corner " + east + " west corner " + west + " flat kept " + flat;
            }, 3));

        // 브러시 스트로크가 땅을 따라간다 — 드래그하는 동안 다음 덥(dab)이 방금 놓인 블록에 맞아 플레이어 쪽으로
        //     타고 올라가던 것. 바닥 위로 반지름 1 금 구 브러시를 화면의 진짜 press/drag/release 로 9칸 끌고
        //     (시점은 스트로크 방향 뒤쪽 위: 앞 덥의 블록이 다음 광선을 가로막는 각도), 금이 바닥 높이를 넘지
        //     않았는지와 9칸 모두 칠해졌는지 본다. -PeditorTestFlag=strokeControl: 누른 직후 스트로크 기억을 꺼서
        //     예전처럼 타고 올라가야 한다(이 케이스가 실패할 수 있음을 보인다).
        CASES.add(new Case("brush.stroke_follows_ground", 205,
            () -> {
                GuiEditorPackets.selectPos(1, regionMin(205).add(0, 1, 4));
                GuiEditorPackets.selectPos(2, regionMin(205).add(11, 1, 8));
                GuiEditorPackets.op("set", "stone");
            },
            () -> {
                // no selection: its gizmo could take the press under the cursor
                SelectionCommandHelper.sendClearSelectionCommand();
                GuiEditorPackets.configureBrush("sphere", "gold_block", 1, 1, "");
                EditorState.get().activateBrushPaintTool("sphere", "gold_block", 1);
                strokeStep = 0;
                strokeLastNanos = 0;
                strokeSeen = "";
            },
            () -> {},
            () -> {
                BlockPos r = regionMin(205);
                if (!serverHas(r.add(9, 1, 6), "minecraft:stone") && strokeStep == 0) return false;   // the floor first
                long now = System.nanoTime();
                if (now - strokeLastNanos < 250_000_000L) return false;   // the last dab's blocks back on the client
                double cx = MC.currentScreen.width / 2.0, cy = MC.currentScreen.height / 2.0;
                if (strokeStep <= 8) {
                    // the cursor on the floor's top at column 1 + step, seen from behind and above along the stroke
                    Vec3d target = new Vec3d(r.getX() + 1.5 + strokeStep, r.getY() + 2.0, r.getZ() + 6.5);
                    ViewportRaycastManager.setTestRay(
                        target.add(-6, 6, 0), new Vec3d(1, -1, 0).normalize());
                    if (strokeStep == 0) {
                        boolean took = MC.currentScreen.mouseClicked(cx, cy, MouseCases.tool());
                        strokeSeen += "press " + took + ";";
                        if (Boolean.getBoolean("buildpali.editorTest.strokeControl")) {
                            StrokeSurface.end();   // the old aim
                        }
                    } else {
                        MC.currentScreen.mouseDragged(cx, cy, MouseCases.tool(), 1, 0);
                    }
                    strokeStep++;
                    strokeLastNanos = now;
                    return false;
                }
                if (strokeStep == 9) {
                    strokeSeen += "remembered " + StrokeSurface.remembered() + ";";
                    MC.currentScreen.mouseReleased(cx, cy, MouseCases.tool());
                    ViewportRaycastManager.setTestRay(null, null);
                    EditorState.get().deactivateActiveTool();
                    strokeStep++;
                    strokeLastNanos = now;
                    return false;
                }
                return true;
            },
            () -> {
                BlockPos r = regionMin(205);
                int climbed = 0, painted = 0;
                StringBuilder high = new StringBuilder();
                for (int x = 0; x < 12; x++) {
                    for (int y = 3; y < 12; y++) {
                        for (int z = 0; z < 12; z++) {
                            if (serverHas(r.add(x, y, z), "minecraft:gold_block")) {
                                climbed++;
                                if (high.length() < 80) high.append(" (").append(x).append(',').append(y).append(',').append(z).append(')');
                            }
                        }
                    }
                }
                for (int x = 1; x <= 9; x++) {
                    if (serverHas(r.add(x, 1, 6), "minecraft:gold_block") || serverHas(r.add(x, 2, 6), "minecraft:gold_block")) painted++;
                }
                return (climbed == 0 && painted == 9)
                    ? "PASS a 9-dab stroke along the floor stayed on it: gold in all 9 columns, none above the floor's height"
                    : "FAIL climbed " + climbed + high + " painted " + painted + "/9 " + strokeSeen;
            }, 2));

        // 고스트 = 실제로 놓이는 것 — 도형 도구와 구 브러시의 고스트가 보여 준 칸과 서버가 실제로 놓은 칸을
        //     칸 단위로 맞춘다. 원기둥은 높이, 돔은 반구, 원뿔, 속 빈 구, 구 브러시. 예전 고스트는 손으로 그려서
        //     원기둥 높이가 반지름이었고 돔은 온 구였다.
        CASES.add(new Case("ghost.matches_placed", 211,
            () -> {},
            () -> {
                var st = EditorState.get();
                String toolWas = st.activeTool, typeWas = st.shapePreviewType, brushTypeWas = st.brushType;
                int radiusWas = st.shapePreviewRadius, brushRadiusWas = st.brushRadius;
                double heightWas = st.shapePreviewHeight;
                ghostCells.clear();
                for (Object[] g : GHOST_SHAPES) {   // what each ghost shows, read the way the renderers read it
                    if ("brush".equals(g[0])) {
                        st.activeTool = "left_brush";
                        st.brushType = "sphere";
                        st.brushRadius = (int) g[1];
                    } else {
                        st.activeTool = "shape";
                        st.shapePreviewType = (String) g[0];
                        st.shapePreviewRadius = (int) g[1];
                        // -PeditorTestFlag=ghostControl: the old ghost's mistake (a cylinder or cone as tall as wide)
                        st.shapePreviewHeight = Boolean.getBoolean("buildpali.editorTest.ghostControl") ? (int) g[1] : (int) g[2];
                    }
                    GhostPreviewRenderer.invalidateCache();
                    ghostCells.add(new LongOpenHashSet(
                        GhostPreviewRenderer.cells()));
                }
                st.activeTool = toolWas;
                st.shapePreviewType = typeWas;
                st.brushType = brushTypeWas;
                st.shapePreviewRadius = radiusWas;
                st.brushRadius = brushRadiusWas;
                st.shapePreviewHeight = heightWas;
                GhostPreviewRenderer.invalidateCache();
                ghostStep = 0;
                ghostLastNanos = 0;
                ghostShot = Boolean.getBoolean("buildpali.editorTest.ghostShots") ? 0 : 99;
            },
            () -> {},
            () -> {
                // then the real thing, one at a time (the server drops applies under 40 ms apart)
                long now = System.nanoTime();
                if (ghostShot != 99 && !ghostShots(now)) return false;
                if (now - ghostLastNanos < 150_000_000L) return false;
                if (ghostStep < GHOST_SHAPES.length) {
                    Object[] g = GHOST_SHAPES[ghostStep];
                    int[] c = (int[]) g[4];
                    BlockPos at = regionMin(211).add(c[0], c[1], c[2]);
                    if ("brush".equals(g[0])) {
                        GuiEditorPackets.configureBrush("sphere", (String) g[3], (int) g[1], 1, "");
                        GuiEditorPackets.applyBrush(at, "");
                    } else {
                        GuiEditorPackets.applyShape((String) g[0], (String) g[3], (int) g[1], (int) g[2], at);
                    }
                    ghostStep++;
                    ghostLastNanos = now;
                    return false;
                }
                return now - ghostLastNanos > 600_000_000L;
            },
            () -> {
                BlockPos r = regionMin(211);
                StringBuilder wrong = new StringBuilder();
                int shapes = 0;
                for (int i = 0; i < GHOST_SHAPES.length; i++) {
                    Object[] g = GHOST_SHAPES[i];
                    int[] c = (int[]) g[4];
                    String id = "minecraft:" + g[3];
                    var placed = new LongOpenHashSet();
                    for (int x = 0; x < 12; x++) {
                        for (int y = 0; y < 12; y++) {
                            for (int z = 0; z < 12; z++) {
                                if (serverHas(r.add(x, y, z), id)) placed.add(BlockPos.asLong(x - c[0], y - c[1], z - c[2]));
                            }
                        }
                    }
                    var ghost = ghostCells.get(i);
                    int extra = 0, missing = 0;
                    for (long p : ghost) if (!placed.contains(p)) missing++;
                    for (long p : placed) if (!ghost.contains(p)) extra++;
                    if (extra == 0 && missing == 0 && !placed.isEmpty()) shapes++;
                    else wrong.append(' ').append(g[0]).append(": ghost ").append(ghost.size()).append(" placed ").append(placed.size())
                        .append(" (ghost-only ").append(missing).append(", placed-only ").append(extra).append(')');
                }
                return (wrong.isEmpty()
                    ? "PASS each ghost showed exactly the cells placed: sphere, cylinder (height 4), dome, cone, hollow sphere, sphere brush"
                    : "FAIL " + shapes + "/" + GHOST_SHAPES.length + " matched;" + wrong)
                    + (ghostBench.isEmpty() ? "" : " | bench:" + ghostBench);
            }, 6));

    }
}

