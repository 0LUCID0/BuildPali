package dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.cases.core;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.HarnessChunks;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.EditorInteractionTestHarness;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.HarnessFiles;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.HarnessLight;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.HarnessPlayer;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.HarnessUi;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.HarnessWorld;

import java.util.List;
import net.minecraft.block.Block;
import net.minecraft.block.Blocks;
import net.minecraft.registry.Registries;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.Heightmap;
import net.minecraft.world.LightType;

import static dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.EditorInteractionTestHarness.*;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.HarnessFiles.*;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.HarnessLight.*;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.HarnessPlayer.*;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.HarnessUi.*;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.HarnessWorld.*;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import net.minecraft.world.chunk.light.ChunkSkyLight;

/**
 * Editor harness cases: section-aligned fills, their undo, and the light they leave (fast build vs vanilla).
 * <p>Cases are defined here and run in {@link EditorInteractionTestHarness#RUN_ORDER}; edit.section_fill_undo must
 * run right after edit.section_fill, which leaves its edits standing for it.</p>
 *
 * <p>Parts:
 * <ul>
 *   <li>readings: sky and block light of a region or a fill box, where two readings differ, heightmap checks</li>
 *   <li>{@code light.fast_matches_vanilla}: small shapes, fast against the game's own placement</li>
 *   <li>{@code edit.section_fill}, {@code edit.section_fill_undo}: whole sections replaced and put back</li>
 *   <li>{@code light.sphere_matches_vanilla}: a sphere large enough for the one-pass shadow and the one-pass refill</li>
 * </ul>
 */
public final class LightFillCases {

    private LightFillCases() {}

    public static int lightBuiltDiff = -1, lightBuiltChanged = -1, lightUndoneDiffA = -1, lightUndoneDiffB = -1;
    public static int[] lightBeforeA = new int[0], lightBeforeB = new int[0];
    /** Edits light.fast_matches_vanilla has issued (3 per build), for its undo if it stops early. */
    public static int lightEdits = 0;
    /** The light field: the region and 3 blocks around it, 3 below and 2 above. */
    public static final int LIGHT_FIELD = (REGION + 6) * (REGION + 5) * (REGION + 6);

    /** A stone slab over the region, a stone cube in it and a glowstone: shade, and a light source. */
    public static void lightShapes(BlockPos r) {
        runCommand("selection pos1 " + xyz(r.add(0, 9, 0)).replace(',', ' '));
        runCommand("selection pos2 " + xyz(r.add(REGION - 1, 9, REGION - 1)).replace(',', ' '));
        runCommand("edit set stone");
        runCommand("selection pos1 " + xyz(r.add(2, 1, 2)).replace(',', ' '));
        runCommand("selection pos2 " + xyz(r.add(4, 3, 4)).replace(',', ' '));
        runCommand("edit set stone");
        runCommand("selection pos1 " + xyz(r.add(8, 2, 8)).replace(',', ' '));
        runCommand("selection pos2 " + xyz(r.add(8, 2, 8)).replace(',', ' '));
        runCommand("edit set glowstone");
    }

    /** Sky light × 16 + block light for every cell of the light field around region corner {@code r}. */
    public static int[] lightField(BlockPos r) {
        return onServer(sv -> {
            var w = sv.getOverworld();
            int[] out = new int[LIGHT_FIELD];
            int i = 0;
            BlockPos.Mutable p = new BlockPos.Mutable();
            for (int dx = -3; dx < REGION + 3; dx++)
                for (int dy = -3; dy < REGION + 2; dy++)
                    for (int dz = -3; dz < REGION + 3; dz++) {
                        p.set(r.getX() + dx, r.getY() + dy, r.getZ() + dz);
                        out[i++] = w.getLightLevel(LightType.SKY, p) * 16 + w.getLightLevel(LightType.BLOCK, p);
                    }
            return out;
        }, new int[0]);
    }

    /**
     * Up to {@code max} of the cells where two light readings of a fill box (see {@link #fillLight}) differ, each as
     * its offset from the box corner, the block there now, and its sky/block light before and after.
     */
    public static int[] join(int[] a, int[] b) {
        int[] out = Arrays.copyOf(a, a.length + b.length);
        System.arraycopy(b, 0, out, a.length, b.length);
        return out;
    }

    /** edit.section_fill: where the fast fill's light differs from the vanilla one (the first cells). */
    public static String fillDiffWhere = "";

    public static String lightDiffWhere(int[] now, int[] before, BlockPos c, int max) {
        if (now.length != before.length) return " (readings of different sizes)";
        StringBuilder sb = new StringBuilder();
        int i = 0, shown = 0;
        for (int dx = -3; dx < FILL + 3; dx++)
            for (int dy = -3; dy < FILL + 3; dy++)
                for (int dz = -3; dz < FILL + 3; dz++, i++) {
                    if (now[i] == before[i] || shown >= max) continue;
                    shown++;
                    BlockPos p = c.add(dx, dy, dz);
                    sb.append(' ').append(dx).append(',').append(dy).append(',').append(dz).append('=')
                        .append(onServer(sv -> Registries.BLOCK.getId(sv.getOverworld().getBlockState(p).getBlock()).getPath(), "?"))
                        .append(" sky ").append(before[i] / 16).append("->").append(now[i] / 16)
                        .append(" block ").append(before[i] % 16).append("->").append(now[i] % 16);
                }
        return sb.toString();
    }

    /** Where two light fields differ: sky/block counts, the y range, and the first cells (offset, block, before -> now). */
    public static String lightFieldDiff(int[] now, int[] before, BlockPos r) {
        if (now.length != before.length) return " (readings of different sizes)";
        int sky = 0, block = 0, minY = Integer.MAX_VALUE, maxY = Integer.MIN_VALUE, i = 0;
        StringBuilder cells = new StringBuilder();
        int shown = 0;
        for (int dx = -3; dx < REGION + 3; dx++)
            for (int dy = -3; dy < REGION + 2; dy++)
                for (int dz = -3; dz < REGION + 3; dz++, i++) {
                    if (now[i] == before[i]) continue;
                    if (now[i] / 16 != before[i] / 16) sky++;
                    if (now[i] % 16 != before[i] % 16) block++;
                    minY = Math.min(minY, dy); maxY = Math.max(maxY, dy);
                    if (shown++ < 8) {
                        BlockPos p = r.add(dx, dy, dz);
                        String id = onServer(sv -> Registries.BLOCK.getId(sv.getOverworld().getBlockState(p).getBlock()).getPath(), "?");
                        cells.append(String.format(Locale.ROOT, " (%d,%d,%d %s sky %d->%d blk %d->%d)", dx, dy, dz, id,
                            before[i] / 16, now[i] / 16, before[i] % 16, now[i] % 16));
                    }
                }
        return " sky " + sky + ", block " + block + ", dy " + minY + ".." + maxY + ";" + cells;
    }

    /** Light-emitting blocks within 16 of a region (offset from its corner, block, luminance, block light there). */
    public static String lightSourcesNear(BlockPos r) {
        return onServer(sv -> {
            var w = sv.getOverworld();
            StringBuilder sb = new StringBuilder();
            int n = 0;
            BlockPos.Mutable p = new BlockPos.Mutable();
            for (int dx = -16; dx < REGION + 16; dx++)
                for (int dy = -16; dy < REGION + 16; dy++)
                    for (int dz = -16; dz < REGION + 16; dz++) {
                        p.set(r.getX() + dx, r.getY() + dy, r.getZ() + dz);
                        var st = w.getBlockState(p);
                        if (st.getLuminance() <= 0) continue;
                        if (n++ < 12) sb.append(String.format(Locale.ROOT, " (%d,%d,%d %s lum %d light %d)", dx, dy, dz,
                            Registries.BLOCK.getId(st.getBlock()).getPath(), st.getLuminance(),
                            w.getLightLevel(LightType.BLOCK, p)));
                    }
            return " " + n + sb;
        }, " ?");
    }

    /** The non-air blocks in the 16x16x16 section holding {@code at} (count, then the first few with their positions). */
    public static String sectionContents(BlockPos at) {
        return onServer(sv -> {
            var w = sv.getOverworld();
            int bx = at.getX() & ~15, by = at.getY() & ~15, bz = at.getZ() & ~15, n = 0;
            StringBuilder sb = new StringBuilder();
            BlockPos.Mutable p = new BlockPos.Mutable();
            for (int x = 0; x < 16; x++) for (int y = 0; y < 16; y++) for (int z = 0; z < 16; z++) {
                var st = w.getBlockState(p.set(bx + x, by + y, bz + z));
                if (st.isAir()) continue;
                if (n++ < 6) sb.append(" (").append(bx + x).append(',').append(by + y).append(',').append(bz + z).append(' ')
                    .append(Registries.BLOCK.getId(st.getBlock()).getPath()).append(')');
            }
            return " section " + (bx >> 4) + "," + (by >> 4) + "," + (bz >> 4) + " non-air " + n + sb;
        }, " ?");
    }

    public static int diffCount(int[] a, int[] b) {
        if (a.length != b.length) return Math.max(a.length, b.length);
        int n = 0;
        for (int i = 0; i < a.length; i++) if (a[i] != b[i]) n++;
        return n;
    }

    /** edit.section_fill / edit.section_fill_undo: their step, and what each step saw. */
    public static int fillStep = 0, fillWait = 0;
    public static int fillBeforeDiff = -1, fillLightDiff = -1, fillLightChanged = -1, fillWholeA = -1, fillWholeB = -1;
    public static int fillClientDiff = -1, fillUndoDiffA = -1, fillUndoDiffB = -1, fillUndoWholeA = -1, fillUndoClientDiff = -1;
    /** Where the undone sites' light differs from before, when it does (a few cells of it). */
    public static String fillUndoWhere = "";
    /** Where in each box edit.section_fill puts its cave air (x; y and z one less), beside the setup's stone. */
    public static final int FILL_CAVE = 21;
    /** The fast box's cave air was cave air again after edit.section_fill_undo's undo. */
    public static boolean fillCaveKept = false;
    /** Both fills were still standing when edit.section_fill_undo began. */
    public static boolean fillUndoStood = false;
    public static int[] fillMapsBefore = {-1, -1}, fillMapsBeforeB = {-1, -1}, fillMapsA = {-1, -1}, fillMapsB = {-1, -1}, fillMapsUndone = {-1, -1};
    public static int[] fillBeforeA = new int[0], fillBeforeB = new int[0];
    /** light.sphere_matches_vanilla: its step, its wait, and the cells whose light differed. */
    public static int ballStep = 0, ballWait = 0, ballDiff = -1, ballChanged = -1, ballUndoDiffA = -1, ballUndoDiffB = -1;
    public static String ballWhere = "";
    /** Fills the top layer of the east half of fill box {@code lo}: a roof over half of the sphere below it. */
    private static void ballRoof(BlockPos lo, String block) {
        BlockPos from = lo.add(FILL / 2, FILL - 1, 0), to = lo.add(FILL - 1, FILL - 1, FILL - 1);
        runRaw("fill " + from.getX() + " " + from.getY() + " " + from.getZ() + " "
            + to.getX() + " " + to.getY() + " " + to.getZ() + " " + block);
    }

    /** A side of the section-aligned fill box: 2 sections. */
    public static final int FILL = 32;

    /**
     * Corner of fill box {@code which} (0: fast, 1: vanilla): section-aligned, east of the case grid and above it (open
     * air around both alike), 48 blocks apart.
     */
    public static BlockPos fillBox(int which) {
        int x = (anchor.getX() + PER_ROW * SPACING + 32 + 15) & ~15;
        int y = (anchor.getY() + 20 + 15) & ~15;
        int z = (regionMin(190).getZ() + 15) & ~15;
        return new BlockPos(x, y, z + which * 48);
    }

    public static void selectFillBox(BlockPos c) {
        runCommand("selection pos1 " + xyz(c).replace(',', ' '));
        runCommand("selection pos2 " + xyz(c.add(FILL - 1, FILL - 1, FILL - 1)).replace(',', ' '));
    }

    public static void setOneBlock(BlockPos p, String id) {
        runCommand("selection pos1 " + xyz(p).replace(',', ' '));
        runCommand("selection pos2 " + xyz(p).replace(',', ' '));
        runCommand("edit set " + id);
    }

    /** Sky light × 16 + block light for the fill box and 3 blocks around it. */
    public static int[] fillLight(BlockPos c) {
        return onServer(sv -> {
            var w = sv.getOverworld();
            int n = FILL + 6;
            int[] out = new int[n * n * n];
            int i = 0;
            BlockPos.Mutable p = new BlockPos.Mutable();
            for (int dx = -3; dx < FILL + 3; dx++)
                for (int dy = -3; dy < FILL + 3; dy++)
                    for (int dz = -3; dz < FILL + 3; dz++) {
                        p.set(c.getX() + dx, c.getY() + dy, c.getZ() + dz);
                        out[i++] = w.getLightLevel(LightType.SKY, p) * 16 + w.getLightLevel(LightType.BLOCK, p);
                    }
            return out;
        }, new int[0]);
    }

    /**
     * The chunks' own bookkeeping against the blocks, for the columns of the fill box and 3 around it: {heightmap
     * entries (the four a chunk keeps) that are not the column's top block of that kind, sky-light surfaces that are not
     * what a fresh look at the chunk finds}.
     */
    public static int[] fillMaps(BlockPos c) {
        return onServer(sv -> {
            var w = sv.getOverworld();
            Heightmap.Type[] types = {Heightmap.Type.WORLD_SURFACE,
                Heightmap.Type.MOTION_BLOCKING, Heightmap.Type.MOTION_BLOCKING_NO_LEAVES,
                Heightmap.Type.OCEAN_FLOOR};
            Map<Long, ChunkSkyLight> fresh = new HashMap<>();
            BlockPos.Mutable p = new BlockPos.Mutable();
            int maps = 0, sky = 0;
            for (int x = c.getX() - 3; x < c.getX() + FILL + 3; x++) {
                for (int z = c.getZ() - 3; z < c.getZ() + FILL + 3; z++) {
                    var chunk = w.getChunk(x >> 4, z >> 4);
                    for (var t : types) {
                        int top = w.getBottomY();
                        for (int y = w.getTopY() - 1; y >= w.getBottomY(); y--) {
                            if (t.getBlockPredicate().test(chunk.getBlockState(p.set(x, y, z)))) {
                                top = y + 1;
                                break;
                            }
                        }
                        if (chunk.getHeightmap(t).get(x & 15, z & 15) != top) maps++;
                    }
                    if (chunk.getChunkSkyLight() == null) continue;   // the light engine keeps its own sky surface (ScalableLux)
                    var truth = fresh.computeIfAbsent(chunk.getPos().toLong(), k -> {
                        var l = new ChunkSkyLight(chunk);
                        l.refreshSurfaceY(chunk);
                        return l;
                    });
                    if (truth.get(x & 15, z & 15) != chunk.getChunkSkyLight().get(x & 15, z & 15)) sky++;
                }
            }
            return new int[]{maps, sky};
        }, new int[]{-1, -1});
    }

    /** Neither count of {@link #fillMaps} went up from {@code before} (and both were measured). */
    public static boolean noneNewOff(int[] now, int[] before) {
        return now[0] >= 0 && before[0] >= 0 && now[0] <= before[0] && now[1] <= before[1];
    }

    /** The fill box's sections holding nothing but {@code only} (a section replaced whole keeps no other block). */
    public static int fillWholeSections(BlockPos c, Block only) {
        return onServer(sv -> {
            var w = sv.getOverworld();
            int n = 0;
            for (int dx = 0; dx < FILL; dx += 16)
                for (int dy = 0; dy < FILL; dy += 16)
                    for (int dz = 0; dz < FILL; dz += 16) {
                        var chunk = w.getChunk((c.getX() + dx) >> 4, (c.getZ() + dz) >> 4);
                        var section = chunk.getSection(chunk.getSectionIndex(c.getY() + dy));
                        if (!section.hasAny(st -> !st.isOf(only))) n++;
                    }
            return n;
        }, -1);
    }

    /** Places of the fill box where the client's world has another block than the server's. */
    public static int fillClientDiff(BlockPos c) {
        int[] server = onServer(sv -> {
            var w = sv.getOverworld();
            int[] out = new int[FILL * FILL * FILL];
            int i = 0;
            BlockPos.Mutable p = new BlockPos.Mutable();
            for (int dx = 0; dx < FILL; dx++)
                for (int dy = 0; dy < FILL; dy++)
                    for (int dz = 0; dz < FILL; dz++) out[i++] = Block.getRawIdFromState(w.getBlockState(p.set(c.getX() + dx, c.getY() + dy, c.getZ() + dz)));
            return out;
        }, new int[0]);
        if (server.length == 0 || MC.world == null) return -1;
        int i = 0, n = 0;
        BlockPos.Mutable p = new BlockPos.Mutable();
        for (int dx = 0; dx < FILL; dx++)
            for (int dy = 0; dy < FILL; dy++)
                for (int dz = 0; dz < FILL; dz++) {
                    if (Block.getRawIdFromState(MC.world.getBlockState(p.set(c.getX() + dx, c.getY() + dy, c.getZ() + dz))) != server[i]) n++;
                    i++;
                }
        return n;
    }

    /** isBlock on the integrated server's world (the client's lags behind it). */
    public static boolean isServerBlock(BlockPos p, String id) {
        return onServer(sv -> Registries.BLOCK.getId(sv.getOverworld().getBlockState(p).getBlock()).toString(), "")
            .equals(id);
    }

    public static void add(List<Case> CASES) {
        // 빠른 편집의 조명 = 바닐라 조명: 같은 모양(석판·돌 큐브·발광석)을 빠른 편집으로 영역 189에, 바닐라 배치로 멀리
        //     떨어진 영역 201에 짓고 조명이 가라앉은 뒤 모든 칸의 하늘빛·블록빛을 비교한다(빠른 편집은 조명 검사를 청크마다
        //     한 작업으로 묶어 조명 스레드에 넘긴다). 되돌린 뒤엔 두 영역 모두 짓기 전 조명으로 돌아와야 한다.
        CASES.add(new Case("light.fast_matches_vanilla", 189,
            () -> { },
            () -> {
                BlockPos a = regionMin(189), b = regionMin(201);
                lightBeforeA = lightField(a);
                lightBeforeB = lightField(b);
                LOGGER.info("[EditorTest]   light sources near A:{}", lightSourcesNear(a));
                LOGGER.info("[EditorTest]   light sources near B:{}", lightSourcesNear(b));
                LOGGER.info("[EditorTest]   section of B's glowstone:{}", sectionContents(b.add(8, 2, 8)));
                lightStep = 0;
                lightWait = 0;
                runCommand("system configuration fast on");
                lightShapes(a);
                lightEdits = 3;
            },
            () -> { },
            () -> {
                BlockPos a = regionMin(189), b = regionMin(201);
                if (lightStep == 0) {   // A built fast; the setting is read when a job runs, so B waits for A
                    if ((!isServerBlock(a.add(8, 2, 8), "minecraft:glowstone") || bpJobs() > 0) && ++lightWait < 200) return false;
                    runCommand("system configuration fast off");
                    lightShapes(b);
                    lightEdits = 6;
                    lightStep = 1;
                    lightWait = 0;
                    return false;
                }
                if (lightStep == 1) {   // B built the vanilla way; light settled
                    if ((!isServerBlock(b.add(8, 2, 8), "minecraft:glowstone") || bpJobs() > 0) && ++lightWait < 200) return false;
                    if (!lightSettled()) return false;
                    int[] fa = lightField(a), fb = lightField(b);
                    if (!lightStable(join(fa, fb)) && ++lightWait < 600) return false;
                    lightBuiltDiff = diffCount(fa, fb);
                    lightBuiltChanged = diffCount(fa, lightBeforeA);
                    // -PeditorTestFlag=lightUndoVanilla: the undo with fast edits off (is a leftover glow the fast undo's?)
                    runCommand(Boolean.getBoolean("buildpali.editorTest.lightUndoVanilla") ? "system configuration fast off" : "system configuration fast on");
                    runCommand("history undo block 6");
                    lightStep = 2;
                    lightWait = 0;
                    return false;
                }
                if ((isServerBlock(a.add(8, 2, 8), "minecraft:glowstone") || isServerBlock(b.add(8, 2, 8), "minecraft:glowstone") || bpJobs() > 0)
                        && ++lightWait < 200) return false;
                if (!lightSettled()) return false;
                int[] na = lightField(a), nb = lightField(b);
                if (!lightStable(join(na, nb)) && ++lightWait < 600) return false;
                lightUndoneDiffA = diffCount(na, lightBeforeA);
                lightUndoneDiffB = diffCount(nb, lightBeforeB);
                if (lightUndoneDiffA > 0) LOGGER.info("[EditorTest]   light A after undo vs before:{}", lightFieldDiff(na, lightBeforeA, a));
                if (lightUndoneDiffB > 0) LOGGER.info("[EditorTest]   light B after undo vs before:{}", lightFieldDiff(nb, lightBeforeB, b));
                return true;
            },
            () -> {
                // The case undoes its own builds (undoTimes 0: the harness doesn't). If its gate timed out before that
                // step, the 172 blocks stayed and every later run on this lane started with them (baseline 172, "0
                // changed by the build"): undo what it built now.
                if (lightStep < 2 && lightEdits > 0) {
                    runCommand("system configuration fast on");
                    runCommand("history undo block " + lightEdits);
                }
                boolean ok = lightBuiltChanged > 100 && lightBuiltDiff == 0 && lightUndoneDiffA == 0 && lightUndoneDiffB == 0;
                return (ok ? "PASS " : "FAIL ") + "cells whose sky/block light differs between the fast build and the vanilla one: "
                    + lightBuiltDiff + " (of " + LIGHT_FIELD + ", " + lightBuiltChanged + " changed by the build); after undo, "
                    + "differing from before: fast region " + lightUndoneDiffA + ", vanilla region " + lightUndoneDiffB;
            }, 0));

        // 섹션 통째 교체: 빠른 편집이 16³ 섹션의 4096칸을 모두 한 블록으로 채우면 새 섹션으로 갈아 끼운다(4096번 쓰는 대신).
        //     섹션에 맞춘 32³ 상자(섹션 8개)를 빠른 편집으로 A에, 바닐라 배치로 B에 채워 조명(하늘빛·블록빛)을 칸마다
        //     비교하고, 하이트맵 4종과 하늘빛 표면이 블록과 맞는지, A의 섹션이 통째 교체됐는지(팔레트에 돌뿐), 클라이언트가
        //     서버와 같은 블록을 받았는지 본다. 상자 안엔 미리 발광석·돌을 하나씩(바닐라로) 둬 빛이 사라지는 쪽도 본다.
        // both fill boxes are east of the case grid: held with the regions so they are generated before the case
        for (String name : new String[]{"edit.section_fill", "edit.section_fill_undo", "light.sphere_matches_vanilla"}) {
            HarnessChunks.alsoHold(name, () -> new BlockPos[]{fillBox(0), fillBox(1).add(FILL - 1, FILL - 1, FILL - 1)});
        }
        CASES.add(new Case("edit.section_fill", 190,
            () -> { },
            () -> {
                fillStep = -1;
                fillWait = 0;
                runCommand("system configuration fast off");
                for (int k = 0; k < 2; k++) {
                    // a run that stopped halfway leaves its stone in the world: nothing would be left to fill
                    BlockPos lo = fillBox(k), hi = lo.add(FILL - 1, FILL - 1, FILL - 1);
                    runRaw("fill " + lo.getX() + " " + lo.getY() + " " + lo.getZ() + " "
                        + hi.getX() + " " + hi.getY() + " " + hi.getZ() + " minecraft:air");
                    setOneBlock(fillBox(k).add(8, 8, 8), "glowstone");
                    setOneBlock(fillBox(k).add(20, 20, 20), "stone");
                }
            },
            () -> { },
            () -> {
                BlockPos a = fillBox(0), b = fillBox(1);
                if (fillStep == -1) {
                    // cave air beside the stone (outside history): the fast undo rebuilds this mixed section and must bring
                    // the cave air back as cave air. Only once the stone stands: the game ignores cave air set into a
                    // section that holds nothing but air
                    for (BlockPos box : new BlockPos[]{a, b}) {
                        if (!isServerBlock(box.add(20, 20, 20), "minecraft:stone") && ++fillWait < 100) return false;
                    }
                    for (BlockPos box : new BlockPos[]{a, b}) {
                        BlockPos cave = box.add(FILL_CAVE, FILL_CAVE - 1, FILL_CAVE - 1);
                        runRaw("setblock " + cave.getX() + " " + cave.getY() + " " + cave.getZ() + " minecraft:cave_air");
                    }
                    fillStep = 0;
                    fillWait = 0;
                    return false;
                }
                if (fillStep == 0) {   // the glowstone and stone in both: light settled, then A filled fast
                    if ((!isServerBlock(b.add(20, 20, 20), "minecraft:stone") || bpJobs() > 0) && ++fillWait < 100) return false;
                    if (!lightSettled()) return false;
                    fillBeforeA = fillLight(a);
                    fillBeforeB = fillLight(b);
                    fillBeforeDiff = diffCount(fillBeforeA, fillBeforeB);
                    fillMapsBefore = fillMaps(a);
                    fillMapsBeforeB = fillMaps(b);
                    runCommand("system configuration fast on");
                    selectFillBox(a);
                    runCommand("edit set stone");
                    fillStep = 1;
                    fillWait = 0;
                    return false;
                }
                if (fillStep == 1) {   // A done: B the vanilla way
                    if ((!isServerBlock(a, "minecraft:stone") || bpJobs() > 0) && ++fillWait < 100) return false;
                    runCommand("system configuration fast off");
                    selectFillBox(b);
                    runCommand("edit set stone");
                    fillStep = 2;
                    fillWait = 0;
                    return false;
                }
                if (fillStep == 2) {
                    if ((!isServerBlock(b, "minecraft:stone") || bpJobs() > 0) && ++fillWait < 100) return false;
                    if (!lightSettled()) return false;
                    int[] la = fillLight(a), lb = fillLight(b);
                    if (!lightStable(join(la, lb)) && ++fillWait < 400) return false;
                    fillLightDiff = diffCount(la, lb);
                    fillDiffWhere = fillLightDiff > 0 ? " fast vs vanilla:" + lightDiffWhere(la, lb, a, 6) : "";
                    fillLightChanged = diffCount(la, fillBeforeA);
                    fillMapsA = fillMaps(a);
                    fillMapsB = fillMaps(b);
                    fillWholeA = fillWholeSections(a, Blocks.STONE);
                    fillWholeB = fillWholeSections(b, Blocks.STONE);
                    runCommand("system configuration fast on");
                    fillStep = 3;
                    fillWait = 0;
                    return false;
                }
                fillClientDiff = fillClientDiff(a);   // the clients' copy: every block, sent as vanilla sends changes
                return fillClientDiff == 0 || ++fillWait >= 40;
            },
            () -> {
                // no entry off that was right before: a freshly generated CI world once had 18 sky surfaces off round
                // the box before anything was filled (3 of them in the ring outside the box, which no fill touches)
                boolean ok = fillBeforeDiff == 0 && fillLightChanged > 1000 && fillLightDiff == 0 && fillWholeA == 8 && fillWholeB == 0
                    && noneNewOff(fillMapsA, fillMapsBefore) && noneNewOff(fillMapsB, fillMapsBeforeB) && fillClientDiff == 0;
                return (ok ? "PASS " : "FAIL ") + "32x32x32 of stone (8 sections): replaced whole " + fillWholeA + " of 8 fast, "
                    + fillWholeB + " the vanilla way; cells whose light differs from the vanilla fill " + fillLightDiff
                    + " (" + fillLightChanged + " changed; the two sites differed by " + fillBeforeDiff + " before); heightmap/sky-surface"
                    + " entries off: before " + fillMapsBefore[0] + "/" + fillMapsBefore[1] + ", fast " + fillMapsA[0] + "/" + fillMapsA[1]
                    + ", vanilla site before " + fillMapsBeforeB[0] + "/" + fillMapsBeforeB[1] + ", after " + fillMapsB[0] + "/" + fillMapsB[1] + "; client blocks differing " + fillClientDiff + fillDiffWhere;
            }, 0));

        // 이 케이스는 edit.section_fill 바로 뒤에 와야 한다: 케이스마다 되돌리기를 요청보다 2회 더 돌리므로
        //     (runUndo), 사이에 다른 케이스가 끼면 그 여유분이 여기서 되돌릴 채우기를 먼저 되돌린다.
        // 섹션 통째 교체의 되돌리기: 두 상자를 빠른 편집으로 되돌리면 빈 섹션 6개는 공기로 통째 교체(발광석·돌이 있던
        //     2개는 블록 단위). 조명은 채우기 전과 같고, 하이트맵·하늘빛 표면이 맞고, 클라이언트도 같아야 한다.
        CASES.add(new Case("edit.section_fill_undo", 191,
            () -> { },
            () -> {
                fillStep = 10;
                fillWait = 0;
                fillUndoWhere = "";
                fillCaveKept = false;
                // both fills must still be standing: a case run in between would have undone them (see the note above)
                fillUndoStood = isServerBlock(fillBox(0), "minecraft:stone") && isServerBlock(fillBox(1), "minecraft:stone");
                runCommand("system configuration fast on");
                runCommand("history undo block 2");
            },
            () -> { },
            () -> {
                BlockPos a = fillBox(0), b = fillBox(1);
                if (fillStep == 10) {   // both undone, light settled
                    if ((isServerBlock(a, "minecraft:stone") || isServerBlock(b, "minecraft:stone") || bpJobs() > 0) && ++fillWait < 100) return false;
                    if (!lightSettled()) return false;
                    int[] lightA = fillLight(a), lightB = fillLight(b);
                    if (!lightStable(join(lightA, lightB)) && ++fillWait < 400) return false;
                    fillUndoDiffA = diffCount(lightA, fillBeforeA);
                    fillUndoDiffB = diffCount(lightB, fillBeforeB);
                    fillUndoWhere += (fillUndoDiffA > 0 ? " fast:" + lightDiffWhere(lightA, fillBeforeA, a, 6) : "")
                        + (fillUndoDiffB > 0 ? " vanilla:" + lightDiffWhere(lightB, fillBeforeB, b, 6) : "");
                    fillMapsUndone = fillMaps(a);
                    fillUndoWholeA = fillWholeSections(a, Blocks.AIR);
                    fillCaveKept = isServerBlock(a.add(FILL_CAVE, FILL_CAVE - 1, FILL_CAVE - 1), "minecraft:cave_air");
                    for (BlockPos box : new BlockPos[]{a, b}) {
                        BlockPos cave = box.add(FILL_CAVE, FILL_CAVE - 1, FILL_CAVE - 1);
                        runRaw("setblock " + cave.getX() + " " + cave.getY() + " " + cave.getZ() + " minecraft:air");
                    }
                    fillStep = 11;
                    fillWait = 0;
                    return false;
                }
                fillUndoClientDiff = fillClientDiff(a);
                return fillUndoClientDiff == 0 || ++fillWait >= 40;
            },
            () -> {
                boolean ok = fillUndoStood && fillUndoDiffA == 0 && fillUndoDiffB == 0 && fillUndoWholeA == 6
                    && noneNewOff(fillMapsUndone, fillMapsBefore) && fillUndoClientDiff == 0 && fillCaveKept;
                if (!fillUndoStood) {
                    return "FAIL the fills were already undone before this case ran — a case between it and"
                        + " edit.section_fill undid them (every case undoes 2 more than it asks for, see runUndo)";
                }
                return (ok ? "PASS " : "FAIL ") + "undo of both fills: air sections replaced whole " + fillUndoWholeA
                    + " of 6; cells whose light differs from before: fast site " + fillUndoDiffA + ", vanilla site " + fillUndoDiffB
                    + "; heightmap/sky-surface entries off " + fillMapsUndone[0] + "/" + fillMapsUndone[1] + " (before the fill "
                    + fillMapsBefore[0] + "/" + fillMapsBefore[1] + ")"
                    + "; client blocks differing " + fillUndoClientDiff
                    + (fillCaveKept ? "" : "; the fast site's cave air came back as another block") + fillUndoWhere;
            }, 0));

        // 큰 구의 조명 = 바닐라 조명: 청크마다 1024칸 넘게 불투명 블록이 놓이면 그늘을 한 번에 지우고 칸별 검사를 생략한다
        //     (바닐라 조명 엔진에서만: -PnoScalableLux). 햇빛 아래 발광석 옆에 반지름 13 구를 A는 빠른 편집, B는 바닐라
        //     배치로 짓고 모든 칸의 하늘빛·블록빛을 비교한다. 되돌린 뒤에는 짓기 전 조명으로 돌아와야 한다: 다시 열린
        //     기둥은 한 번에 채우고, 절반을 덮은 돌 지붕 아래의 칸은 하나씩 검사한다.
        CASES.add(new Case("light.sphere_matches_vanilla", 191,
            () -> { },
            () -> {
                ballStep = 0;
                ballWait = 0;
                ballWhere = "";
                runCommand("system configuration fast off");
                for (int k = 0; k < 2; k++) {
                    BlockPos lo = fillBox(k), hi = lo.add(FILL - 1, FILL - 1, FILL - 1), lamp = lo.add(8, 8, 8);
                    runRaw("fill " + lo.getX() + " " + lo.getY() + " " + lo.getZ() + " "
                        + hi.getX() + " " + hi.getY() + " " + hi.getZ() + " minecraft:air");
                    runRaw("setblock " + lamp.getX() + " " + lamp.getY() + " " + lamp.getZ() + " minecraft:glowstone");
                    ballRoof(lo, "minecraft:stone");
                }
            },
            () -> { },
            () -> {
                BlockPos a = fillBox(0), b = fillBox(1), mid = new BlockPos(16, 16, 16);
                if (bpJobs() > 0 && ++ballWait < 200) return false;
                if (ballStep == 0) {
                    if (!isServerBlock(b.add(8, 8, 8), "minecraft:glowstone") && ++ballWait < 200) return false;
                    if (!lightSettled()) return false;
                    int[] la = fillLight(a), lb = fillLight(b);
                    if (!lightStable(join(la, lb)) && ++ballWait < 400) return false;
                    fillBeforeA = la;
                    fillBeforeB = lb;
                    runCommand("system configuration fast on");
                    runCommand("generate sphere stone 13 at=" + xyz(a.add(mid)));
                    ballStep = 1;
                    ballWait = 0;
                    return false;
                }
                if (ballStep == 1) {
                    if (!isServerBlock(a.add(mid), "minecraft:stone") && ++ballWait < 200) return false;
                    runCommand("system configuration fast off");
                    runCommand("generate sphere stone 13 at=" + xyz(b.add(mid)));
                    ballStep = 2;
                    ballWait = 0;
                    return false;
                }
                if (ballStep == 2) {
                    if (!isServerBlock(b.add(mid), "minecraft:stone") && ++ballWait < 200) return false;
                    if (!lightSettled()) return false;
                    int[] la = fillLight(a), lb = fillLight(b);
                    if (!lightStable(join(la, lb)) && ++ballWait < 400) return false;
                    ballDiff = diffCount(la, lb);
                    ballChanged = diffCount(la, fillBeforeA);
                    if (ballDiff > 0) ballWhere = " fast vs vanilla:" + lightDiffWhere(la, lb, a, 6);
                    runCommand("system configuration fast on");
                    runCommand("history undo block 2");
                    ballStep = 3;
                    ballWait = 0;
                    return false;
                }
                if ((isServerBlock(a.add(mid), "minecraft:stone") || isServerBlock(b.add(mid), "minecraft:stone")) && ++ballWait < 200) return false;
                if (!lightSettled()) return false;
                int[] la = fillLight(a), lb = fillLight(b);
                if (!lightStable(join(la, lb)) && ++ballWait < 400) return false;
                ballUndoDiffA = diffCount(la, fillBeforeA);
                ballUndoDiffB = diffCount(lb, fillBeforeB);
                return true;
            },
            () -> {
                for (int k = 0; k < 2; k++) {
                    BlockPos lamp = fillBox(k).add(8, 8, 8);
                    runRaw("setblock " + lamp.getX() + " " + lamp.getY() + " " + lamp.getZ() + " minecraft:air");
                    ballRoof(fillBox(k), "minecraft:air");
                }
                boolean ok = ballChanged > 5000 && ballDiff == 0 && ballUndoDiffA == 0 && ballUndoDiffB == 0;
                return (ok ? "PASS " : "FAIL ") + "stone sphere r13 beside a lamp: cells whose light differs from the vanilla build "
                    + ballDiff + " (" + ballChanged + " changed); after undo, differing from before: fast site " + ballUndoDiffA
                    + ", vanilla site " + ballUndoDiffB + ballWhere;
            }, 0));
    }
}

