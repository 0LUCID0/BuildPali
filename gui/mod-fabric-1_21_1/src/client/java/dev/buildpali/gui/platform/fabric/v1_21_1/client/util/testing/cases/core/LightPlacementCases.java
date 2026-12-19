package dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.cases.core;

import dev.buildpali.core.logic.edit.light.LightGrid;
import dev.buildpali.core.logic.edit.light.SurfaceEvenness;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.HarnessChunks;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.LightType;

import java.util.BitSet;
import java.util.List;

import static dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.EditorInteractionTestHarness.*;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.HarnessLight.*;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.HarnessPlayer.*;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.HarnessWorld.*;

/**
 * Editor harness case for light placement against the game's real light: no dark floor cell left, light as vanilla's.
 *
 * <p>A hollow stone sphere crossing section borders (darkness enclosed: the light engine's worst case) is built with
 * BuildPali's fast path and lit on both sides with {@code edit light place}; its blocks are then copied by plain
 * vanilla writes into a second box. Both must end with the same sky and block light, no cell a monster could stand in
 * may keep block light 0 by the game's own values, and undo must bring the light back.</p>
 */
public final class LightPlacementCases {

    private LightPlacementCases() {}

    static final int R = 12;
    public static int placedTorches = -1, darkFloor = -1, diffFastVanilla = -1, undoneDiffA = -1, undoneDiffB = -1;
    public static String evenness = "";
    static int step, wait;
    static int[] beforeA = new int[0], beforeB = new int[0];

    /** Corner of box {@code which} (0: BuildPali, 1: vanilla copy): section-aligned, past the fill boxes. */
    static BlockPos box(int which) {
        return LightFillCases.fillBox(0).add(0, 0, 96 + which * 48);
    }

    static BlockPos center(BlockPos box) {
        return box.add(16, 16, 16);
    }

    public static void add(List<Case> CASES) {
        HarnessChunks.alsoHold("light.place_meets_target", () -> new BlockPos[]{box(0).add(-3, -3, -3),
            box(1).add(LightFillCases.FILL + 3, LightFillCases.FILL + 3, LightFillCases.FILL + 3)});
        // 곡면 광원 배치 = 게임 빛: 섹션 경계에 걸친 속 빈 돌 구(r=12)를 빠른 편집으로 A에 짓고 edit light place로
        //     안팎을 밝힌 뒤, 같은 블록을 바닐라 쓰기로 B에 옮긴다. 두 상자의 하늘빛·블록빛이 같아야 하고, 몹이 설 수 있는 칸에
        //     블록빛 0인 칸이 없어야 하며(게임 값), 되돌린 뒤 빛이 처음으로 돌아와야 한다.
        CASES.add(new Case("light.place_meets_target", 378,
            () -> { },
            () -> {
                step = 0;
                wait = 0;
                placedTorches = darkFloor = diffFastVanilla = undoneDiffA = undoneDiffB = -1;
                beforeA = LightFillCases.fillLight(box(0));
                beforeB = LightFillCases.fillLight(box(1));
                runCommand("system configuration fast on");
                runCommand("generate sphere stone " + R + " hollow=true at=" + xyz(center(box(0))));
            },
            () -> { },
            () -> {
                BlockPos a = box(0), b = box(1), c = center(a);
                if (step == 0) {   // the sphere stands: light its inside
                    if ((!LightFillCases.isServerBlock(c.add(0, -R, 0), "minecraft:stone") || bpJobs() > 0) && ++wait < 200) return false;
                    if (!lightSettled()) return false;
                    BlockPos hi = a.add(LightFillCases.FILL - 1, LightFillCases.FILL - 1, LightFillCases.FILL - 1);
                    runCommand("edit light place torch side=both box=" + xyz(a) + ".." + xyz(hi));
                    step = 1;
                    wait = 0;
                    return false;
                }
                if (step == 1) {   // torches placed and their light settled: copy the blocks the vanilla way
                    int torches = countTorches(a);
                    if ((torches == 0 || bpJobs() > 0) && ++wait < 400) return false;
                    if (!lightSettled()) return false;
                    placedTorches = torches;
                    copyVanilla(a, b);
                    step = 2;
                    wait = 0;
                    return false;
                }
                if (step == 2) {
                    if (!lightSettled()) return false;
                    int[] fa = LightFillCases.fillLight(a), fb = LightFillCases.fillLight(b);
                    if (!lightStable(LightFillCases.join(fa, fb)) && ++wait < 600) return false;
                    diffFastVanilla = LightFillCases.diffCount(fa, fb);
                    darkFloor = darkFloorCells(a);
                    evenness = measureEvenness(a);
                    LOGGER.info("[EditorTest]   light.place_meets_target evenness: {}", evenness);
                    runCommand("system configuration fast on");
                    runCommand("history undo block 2");
                    clearVanilla(b);
                    step = 3;
                    wait = 0;
                    return false;
                }
                if ((LightFillCases.isServerBlock(c.add(0, -R, 0), "minecraft:stone") || bpJobs() > 0) && ++wait < 200) return false;
                if (!lightSettled()) return false;
                int[] na = LightFillCases.fillLight(a), nb = LightFillCases.fillLight(b);
                if (!lightStable(LightFillCases.join(na, nb)) && ++wait < 600) return false;
                undoneDiffA = LightFillCases.diffCount(na, beforeA);
                undoneDiffB = LightFillCases.diffCount(nb, beforeB);
                return true;
            },
            () -> {
                if (step < 3) {   // stopped early: take the sphere and the copy away so later runs start clean
                    runCommand("history undo block " + (step >= 1 ? 2 : 1));
                    clearVanilla(box(1));
                }
                boolean ok = placedTorches > 0 && darkFloor == 0 && diffFastVanilla == 0 && undoneDiffA == 0 && undoneDiffB == 0;
                return (ok ? "PASS " : "FAIL ") + "torches placed " + placedTorches + ", floor cells inside at block light 0 "
                    + darkFloor + ", cells whose light differs from the vanilla copy " + diffFastVanilla
                    + "; after undo differing from before: BuildPali box " + undoneDiffA + ", vanilla box " + undoneDiffB
                    + "; evenness " + evenness;
            }, 0));
    }

    static int countTorches(BlockPos a) {
        return onServer(sv -> {
            var w = sv.getOverworld();
            int n = 0;
            BlockPos.Mutable p = new BlockPos.Mutable();
            for (int dx = 0; dx < LightFillCases.FILL; dx++)
                for (int dy = 0; dy < LightFillCases.FILL; dy++)
                    for (int dz = 0; dz < LightFillCases.FILL; dz++)
                        if (w.getBlockState(p.set(a.getX() + dx, a.getY() + dy, a.getZ() + dz)).isOf(Blocks.TORCH)) n++;
            return n;
        }, 0);
    }

    /** Writes every block of box {@code a} into box {@code b} with plain vanilla block writes. */
    static void copyVanilla(BlockPos a, BlockPos b) {
        onServer(sv -> {
            var w = sv.getOverworld();
            BlockPos.Mutable p = new BlockPos.Mutable(), q = new BlockPos.Mutable();
            for (int dx = 0; dx < LightFillCases.FILL; dx++)
                for (int dy = 0; dy < LightFillCases.FILL; dy++)
                    for (int dz = 0; dz < LightFillCases.FILL; dz++) {
                        BlockState s = w.getBlockState(p.set(a.getX() + dx, a.getY() + dy, a.getZ() + dz));
                        if (!s.isAir()) w.setBlockState(q.set(b.getX() + dx, b.getY() + dy, b.getZ() + dz), s, 3);
                    }
            return true;
        }, false);
    }

    static void clearVanilla(BlockPos b) {
        onServer(sv -> {
            var w = sv.getOverworld();
            BlockPos.Mutable q = new BlockPos.Mutable();
            for (int dx = 0; dx < LightFillCases.FILL; dx++)
                for (int dy = 0; dy < LightFillCases.FILL; dy++)
                    for (int dz = 0; dz < LightFillCases.FILL; dz++) {
                        q.set(b.getX() + dx, b.getY() + dy, b.getZ() + dz);
                        if (!w.getBlockState(q).isAir()) w.setBlockState(q, Blocks.AIR.getDefaultState(), 3);
                    }
            return true;
        }, false);
    }

    /** Cells of box {@code a} a monster could stand in (air here and above, stone below) with block light 0. */
    static int darkFloorCells(BlockPos a) {
        return onServer(sv -> {
            var w = sv.getOverworld();
            int n = 0;
            BlockPos.Mutable p = new BlockPos.Mutable(), q = new BlockPos.Mutable();
            for (int dx = 0; dx < LightFillCases.FILL; dx++)
                for (int dy = 1; dy < LightFillCases.FILL; dy++)
                    for (int dz = 0; dz < LightFillCases.FILL; dz++) {
                        p.set(a.getX() + dx, a.getY() + dy, a.getZ() + dz);
                        if (!w.getBlockState(p).isAir()) continue;
                        if (!w.getBlockState(q.set(p.getX(), p.getY() + 1, p.getZ())).isAir()) continue;
                        if (!w.getBlockState(q.set(p.getX(), p.getY() - 1, p.getZ())).isOf(Blocks.STONE)) continue;
                        if (w.getLightLevel(LightType.BLOCK, p) == 0) n++;
                    }
            return n;
        }, -1);
    }

    /** Convex/concave light evenness of the surface on both sides from the game's block light. */
    static String measureEvenness(BlockPos a) {
        return onServer(sv -> {
            var w = sv.getOverworld();
            int n = LightFillCases.FILL;
            LightGrid g = new LightGrid(a.getX(), a.getY(), a.getZ(), n, n, n,
                a.getX(), a.getY(), a.getZ(), a.getX() + n - 1, a.getY() + n - 1, a.getZ() + n - 1);
            BlockPos.Mutable p = new BlockPos.Mutable();
            for (int dx = 0; dx < n; dx++)
                for (int dy = 0; dy < n; dy++)
                    for (int dz = 0; dz < n; dz++) {
                        p.set(a.getX() + dx, a.getY() + dy, a.getZ() + dz);
                        BlockState s = w.getBlockState(p);
                        boolean open = s.getCollisionShape(w, p).isEmpty();
                        g.set(p.getX(), p.getY(), p.getZ(), s.getOpacity(w, p), open ? LightGrid.OPEN : 0,
                            w.getLightLevel(LightType.BLOCK, p));
                    }
            BitSet surface = g.targets(LightGrid.Side.BOTH, false, 16);
            byte[] levels = new byte[g.size()];
            for (int i = 0; i < levels.length; i++) levels[i] = (byte) g.light(i);
            SurfaceEvenness.Report r = SurfaceEvenness.measure(g, surface, levels);
            return r.toString();
        }, "?");
    }
}
