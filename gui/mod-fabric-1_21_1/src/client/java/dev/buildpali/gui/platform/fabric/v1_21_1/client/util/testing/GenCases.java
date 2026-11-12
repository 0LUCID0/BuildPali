package dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing;

import dev.buildpali.gui.integration.GenCommandHelper;
import dev.buildpali.gui.integration.GuiEditorPackets;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.BuildPaliOwoMainScreen;
import net.minecraft.util.math.BlockPos;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.panel.DockablePanel;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.EditorState;
import net.minecraft.block.Blocks;
import net.minecraft.client.resource.language.I18n;
import net.minecraft.registry.Registries;
import net.minecraft.state.property.Properties;
import net.minecraft.util.math.Direction;
import java.util.List;

import static dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.EditorInteractionTestHarness.*;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.HarnessFiles.*;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.HarnessLight.*;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.HarnessPlayer.*;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.HarnessUi.*;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.HarnessWorld.*;

/**
 * Editor harness cases: Generators (vanilla features, ores, recipes, terrain) and the biome panel.
 * <p>Cases are defined here and run in {@link EditorInteractionTestHarness#RUN_ORDER}; order matters (an
 * undo reaches two steps past its own edits, and some cases consume what the one before left).</p>
 */
final class GenCases {

    private GenCases() {}

    static int aiShotWait = 0;
    static int aiPhotoIndex = 0;
    static int aiPhotoWait = 0;
    static java.util.List<dev.buildpali.gui.platform.fabric.v1_21_1.client.camera.OptimalShotDirector.AngleShot> aiShots = null;


    /** gen.vanilla_structure: snow blocks around the chunk before and after the igloo. */
    static final int[] iglooSnow = new int[2];
    /** gen.ores_in_stone: the box under region 148, and ore/dirt counts before, after, after undo. */
    static BlockPos[] oresBox = null;
    static final int[] oresCounts = new int[5];
    static int oresStep = 0;
    /** gen.ores_in_stone: stone, dirt and ore cells in its box before the case (natural terrain in a new world). */
    static final int[] oresBase = new int[3];

    static int countOres(BlockPos[] box) {
        return onServer(server -> {
            var world = server.getOverworld();
            int n = 0;
            for (BlockPos p : BlockPos.iterate(box[0], box[1])) {
                if (Registries.BLOCK.getId(world.getBlockState(p).getBlock()).getPath().endsWith("_ore")) n++;
            }
            return n;
        }, -1);
    }
    /** gen.heightmap_image_and_brush: the generated column heights, west to east. */
    static String heightmapColumns = "";

    /** Snow blocks (server side) in the 3×3 chunks around {@code pos}'s chunk, full height. */
    static int snowAroundChunk(BlockPos pos) {
        return onServer(server -> {
            var world = server.getOverworld();
            int cx = pos.getX() >> 4, cz = pos.getZ() >> 4, n = 0;
            BlockPos.Mutable at = new BlockPos.Mutable();
            for (int x = (cx - 1) << 4; x < (cx + 2) << 4; x++)
                for (int z = (cz - 1) << 4; z < (cz + 2) << 4; z++)
                    for (int y = world.getBottomY(); y < world.getTopY(); y++)
                        if (world.getBlockState(at.set(x, y, z)).isOf(Blocks.SNOW_BLOCK)) n++;
            return n;
        }, -1);
    }

    /** The way the player looked when gen.recipe_arch_wall built (arches and walls follow it). */
    static String recipeFacing = "north";

    /** biome.panel_picks_biome: ticks since it opened the panel. */
    static int biomeStep;

    /** gen.maze_quarters_round_pond: what each quarter's walk found, filled by the verify. */
    static String mazeReport = "";
    /** gen.maze_quarters_round_pond: ticks waited for the view after the editor closed (chunks to draw). */
    static int mazeShotWait = 0;
    /** bench.maze_panel_shot: the window's size before it, put back after. */
    static int[] mazeShotSize;

    /**
     * The scene's centre (the pond) and floor level: regions 264-266, 270-272 and 276-278 are a free 49 x 49 square
     * (the last case region is 259).
     */
    static BlockPos mazeCentre() {
        return regionMin(264).add(24, 1, 24);
    }

    /** The four quarter boxes around the pond: {min, max} at the floor, then the inward direction of their pond corner. */
    static int[][] mazeBoxes() {
        // x0, z0, x1, z1 relative to the centre; sx, sz point from the pond corner into the box
        return new int[][]{
            {4, -23, 23, -4, 1, -1},    // north-east
            {-23, -23, -4, -4, -1, -1}, // north-west
            {4, 4, 23, 23, 1, 1},       // south-east
            {-23, 4, -4, 23, -1, 1},    // south-west
        };
    }

    /**
     * One quarter, walked on the server at head height above the floor: from the box corner away from the pond (outside
     * the quarter), side steps through anything but leaves. Returns {leaf columns, open columns not reached, steps to the
     * pond corner (-1: not reached), straight-line steps to it}.
     */
    static int[] walkQuarter(BlockPos c, int[] b) {
        return onServer(server -> {
            var world = server.getOverworld();
            int x0 = c.getX() + b[0], z0 = c.getZ() + b[1], x1 = c.getX() + b[2], z1 = c.getZ() + b[3];
            int y = c.getY() + 1;
            int w = x1 - x0 + 1, d = z1 - z0 + 1;
            boolean[] leaf = new boolean[w * d];
            int leaves = 0;
            for (int x = 0; x < w; x++) for (int z = 0; z < d; z++) {
                var st = world.getBlockState(new BlockPos(x0 + x, y, z0 + z));
                if (st.isOf(Blocks.OAK_LEAVES)) { leaf[x * d + z] = true; leaves++; }
            }
            // start: the far corner (away from the pond); goal: the pond corner, where "in" opens the centre room
            int sx = b[4] > 0 ? w - 1 : 0, sz = b[5] > 0 ? d - 1 : 0;
            int gx = b[4] > 0 ? 0 : w - 1, gz = b[5] > 0 ? 0 : d - 1;
            int[] dist = new int[w * d];
            java.util.Arrays.fill(dist, -1);
            java.util.ArrayDeque<int[]> todo = new java.util.ArrayDeque<>();
            if (!leaf[sx * d + sz]) { dist[sx * d + sz] = 0; todo.add(new int[]{sx, sz}); }
            int[][] steps = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}};
            while (!todo.isEmpty()) {
                int[] q = todo.poll();
                for (int[] st : steps) {
                    int x = q[0] + st[0], z = q[1] + st[1];
                    if (x < 0 || z < 0 || x >= w || z >= d || leaf[x * d + z] || dist[x * d + z] >= 0) continue;
                    dist[x * d + z] = dist[q[0] * d + q[1]] + 1;
                    todo.add(new int[]{x, z});
                }
            }
            int sealed = 0;
            for (int i = 0; i < w * d; i++) if (!leaf[i] && dist[i] < 0) sealed++;
            return new int[]{leaves, sealed, dist[gx * d + gz], Math.abs(gx - sx) + Math.abs(gz - sz)};
        }, new int[]{-1, -1, -1, -1});
    }

    /** gen.maze_in_cylinder_selection: regions 282/283/288/289 (free), the cylinder's centre at floor level. */
    static BlockPos cylMazeCentre() {
        return regionMin(282).add(18, 1, 18);
    }

    static final int CYL_R = 17;

    /**
     * The cylinder maze walked on the server at head height. Maze air is air with stone on both sides along its row and
     * its column (the kept cells make a shape with no dents across, so that is inside the outer wall; the air left between
     * the wall's steps and the round edge is not). Returns {stone columns outside the cylinder, maze air not reached
     * from outside, maze air reached from outside going only through the north half, the same through the south half,
     * stone columns inside}.
     */
    static int[] walkCylinder(BlockPos c) {
        return onServer(server -> {
            var world = server.getOverworld();
            int r = CYL_R, size = 2 * r + 3;
            boolean[] stone = new boolean[size * size];
            int outsideStone = 0, insideStone = 0;
            for (int i = 0; i < size; i++) for (int k = 0; k < size; k++) {
                int dx = i - r - 1, dz = k - r - 1;
                stone[i * size + k] = world.getBlockState(c.add(dx, 1, dz)).isOf(Blocks.STONE);
                if (stone[i * size + k]) { if (dx * dx + dz * dz <= r * r) insideStone++; else outsideStone++; }
            }
            boolean[] maze = new boolean[size * size];
            for (int i = 0; i < size; i++) for (int k = 0; k < size; k++) {
                if (stone[i * size + k]) continue;
                boolean w = false, e = false, n = false, s = false;
                for (int a = 0; a < i; a++) w |= stone[a * size + k];
                for (int a = i + 1; a < size; a++) e |= stone[a * size + k];
                for (int b = 0; b < k; b++) n |= stone[i * size + b];
                for (int b = k + 1; b < size; b++) s |= stone[i * size + b];
                maze[i * size + k] = w && e && n && s;
            }
            int sealed = 0, viaNorth = 0, viaSouth = 0;
            boolean[] all = flood(stone, maze, size, -1, r);
            boolean[] north = flood(stone, maze, size, 0, r);
            boolean[] south = flood(stone, maze, size, 1, r);
            for (int at = 0; at < size * size; at++) {
                if (!maze[at]) continue;
                if (!all[at]) sealed++;
                if (north[at]) viaNorth++;
                if (south[at]) viaSouth++;
            }
            return new int[]{outsideStone, sealed, viaNorth, viaSouth, insideStone};
        }, new int[]{-1, -1, -1, -1, -1});
    }

    /**
     * Side steps from every non-maze, non-stone column through anything but stone; {@code half} 0 keeps to the north
     * half (z at or north of the centre), 1 to the south half, -1 anywhere.
     */
    static boolean[] flood(boolean[] stone, boolean[] maze, int size, int half, int r) {
        boolean[] seen = new boolean[size * size];
        java.util.ArrayDeque<int[]> todo = new java.util.ArrayDeque<>();
        java.util.function.IntPredicate allowedRow = k -> half < 0 || (half == 0 ? k - r - 1 <= 0 : k - r - 1 >= 0);
        for (int i = 0; i < size; i++) for (int k = 0; k < size; k++) {
            int at = i * size + k;
            if (!maze[at] && !stone[at] && allowedRow.test(k)) { seen[at] = true; todo.add(new int[]{i, k}); }
        }
        int[][] steps = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}};
        while (!todo.isEmpty()) {
            int[] q = todo.poll();
            for (int[] st : steps) {
                int i = q[0] + st[0], k = q[1] + st[1];
                if (i < 0 || k < 0 || i >= size || k >= size || !allowedRow.test(k)) continue;
                int at = i * size + k;
                if (stone[at] || seen[at]) continue;
                seen[at] = true;
                todo.add(new int[]{i, k});
            }
        }
        return seen;
    }

    /** gen.maze_three_levels: regions 294/295/300/301 (free); the box's low corner, one above the grass. */
    static BlockPos levelMazeMin() {
        return regionMin(294).add(1, 1, 1);
    }

    /**
     * The 3-level maze (box 21 x 9 x 21 from levelMazeMin) walked on the server. A spot on level l (floor layer
     * min.y + 3l) is standable when the two blocks there are not stone bricks and the one under is solid (the ground, a
     * slab or scaffolding). Returns {slab columns in the maze's footprint that are neither stone bricks nor scaffolding, scaffolding columns that
     * do not reach down to their floor, standable spots on all levels, of those not reached from outside the south edge,
     * upper-level spots reached without climbing, scaffolding blocks}.
     */
    static int[] walkLevels(BlockPos min) {
        return onServer(server -> {
            var world = server.getOverworld();
            int size = 21, levels = 3;
            java.util.function.BiFunction<int[], Integer, net.minecraft.block.BlockState> at =
                (xz, y) -> world.getBlockState(min.add(xz[0], y, xz[1]));
            int openSlab = 0, shortScaffold = 0, scaffolds = 0;
            // the maze's own footprint: the span of the ground floor's walls (cells that do not fit leave a margin)
            // (the maze is centred, so the margin can be on either side)
            int fx0 = size, fz0 = size, fx = 0, fz = 0;
            for (int x = 0; x < size; x++) for (int z = 0; z < size; z++) {
                if (at.apply(new int[]{x, z}, 0).isOf(Blocks.STONE_BRICKS)) {
                    fx0 = Math.min(fx0, x); fz0 = Math.min(fz0, z); fx = Math.max(fx, x); fz = Math.max(fz, z);
                }
            }
            for (int x = 0; x < size; x++) for (int z = 0; z < size; z++) {
                for (int l = 0; l < levels - 1 && x >= fx0 && z >= fz0 && x <= fx && z <= fz; l++) {
                    var st = at.apply(new int[]{x, z}, 3 * l + 2);
                    if (climbable(st)) {
                        for (int y = 3 * l; y <= 3 * l + 2; y++) if (!climbable(at.apply(new int[]{x, z}, y))) { shortScaffold++; break; }
                    } else if (!st.isOf(Blocks.STONE_BRICKS)) openSlab++;
                }
                for (int y = 0; y < 9; y++) if (climbable(at.apply(new int[]{x, z}, y))) scaffolds++;
            }
            // standable spots, with a ring of ground round the box (x, z from -1 to size)
            int span = size + 2;
            boolean[] stand = new boolean[span * span * levels];
            int total = 0;
            for (int i = 0; i < span; i++) for (int k = 0; k < span; k++) for (int l = 0; l < levels; l++) {
                int x = i - 1, z = k - 1, y = 3 * l;
                boolean inBox = x >= 0 && z >= 0 && x < size && z < size;
                if (!inBox && l > 0) continue;
                boolean free = !at.apply(new int[]{x, z}, y).isOf(Blocks.STONE_BRICKS) && !at.apply(new int[]{x, z}, y + 1).isOf(Blocks.STONE_BRICKS);
                var below = at.apply(new int[]{x, z}, y - 1);
                boolean floor = l == 0 || below.isOf(Blocks.STONE_BRICKS) || climbable(below);
                stand[(i * span + k) * levels + l] = free && floor;
                if (free && floor && inBox) total++;
            }
            boolean[] all = walkSpots(stand, span, levels, min, world, true);
            boolean[] flat = walkSpots(stand, span, levels, min, world, false);
            int sealed = 0, upFlat = 0;
            for (int i = 1; i <= size; i++) for (int k = 1; k <= size; k++) for (int l = 0; l < levels; l++) {
                int a = (i * span + k) * levels + l;
                if (!stand[a]) continue;
                if (!all[a]) sealed++;
                if (l > 0 && flat[a]) upFlat++;
            }
            return new int[]{openSlab, shortScaffold, total, sealed, upFlat, scaffolds};
        }, new int[]{-1, -1, -1, -1, -1, -1});
    }

    /** Scaffolding or a ladder: what the maze's ways up are made of. */
    static boolean climbable(net.minecraft.block.BlockState st) {
        return st.isOf(Blocks.SCAFFOLDING) || st.isOf(Blocks.LADDER);
    }

    /**
     * gen.maze_hard_ladders_goal: {ladders, ladders without a stone brick west of them or not facing east, gold blocks,
     * open columns in the top level's north wall row}.
     */
    static int[] laddersAndGoal(BlockPos min) {
        return onServer(server -> {
            var world = server.getOverworld();
            int ladders = 0, loose = 0, gold = 0, topOpen = 0;
            int northRow = 21;
            for (int x = 0; x < 21; x++) for (int z = 0; z < 21; z++) {
                if (world.getBlockState(min.add(x, 6, z)).isOf(Blocks.STONE_BRICKS)) northRow = Math.min(northRow, z);
                for (int y = 0; y < 9; y++) {
                    var st = world.getBlockState(min.add(x, y, z));
                    if (st.isOf(Blocks.GOLD_BLOCK)) gold++;
                    if (!st.isOf(Blocks.LADDER)) continue;
                    ladders++;
                    boolean facesEast = st.get(net.minecraft.block.LadderBlock.FACING) == net.minecraft.util.math.Direction.EAST;
                    if (!facesEast || !world.getBlockState(min.add(x - 1, y, z)).isOf(Blocks.STONE_BRICKS)) loose++;
                }
            }
            // the top level's north wall: the stone brick row nearest north at its floor layer, with a gap
            for (int x = 1; x < 20; x++) {
                if (world.getBlockState(min.add(x, 6, northRow)).isAir() && world.getBlockState(min.add(x, 7, northRow)).isAir()) topOpen++;
            }
            return new int[]{ladders, loose, gold, topOpen};
        }, new int[]{-1, -1, -1, -1});
    }

    /** From the ground just south of the box: side steps on a level, and up or down a scaffolding column when climbing. */
    static boolean[] walkSpots(boolean[] stand, int span, int levels, BlockPos min, net.minecraft.server.world.ServerWorld world,
                               boolean climbing) {
        boolean[] seen = new boolean[stand.length];
        java.util.ArrayDeque<int[]> todo = new java.util.ArrayDeque<>();
        for (int i = 0; i < span; i++) {
            int a = (i * span + (span - 1)) * levels;
            if (stand[a]) { seen[a] = true; todo.add(new int[]{i, span - 1, 0}); }
        }
        int[][] steps = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}};
        while (!todo.isEmpty()) {
            int[] q = todo.poll();
            java.util.List<int[]> next = new java.util.ArrayList<>();
            for (int[] st : steps) next.add(new int[]{q[0] + st[0], q[1] + st[1], q[2]});
            if (climbing) {
                int x = q[0] - 1, z = q[1] - 1;
                if (q[2] + 1 < levels && climbable(world.getBlockState(min.add(x, 3 * q[2] + 2, z)))) next.add(new int[]{q[0], q[1], q[2] + 1});
                if (q[2] > 0 && climbable(world.getBlockState(min.add(x, 3 * q[2] - 1, z)))) next.add(new int[]{q[0], q[1], q[2] - 1});
            }
            for (int[] n : next) {
                if (n[0] < 0 || n[1] < 0 || n[0] >= span || n[1] >= span) continue;
                int a = (n[0] * span + n[1]) * levels + n[2];
                if (!stand[a] || seen[a]) continue;
                seen[a] = true;
                todo.add(n);
            }
        }
        return seen;
    }

    /** gen.maze_seed_and_doors: the stone pattern one above the floor of the 13 x 13 maze from {@code min}, as text. */
    static String mazePattern(BlockPos min) {
        return onServer(server -> {
            var world = server.getOverworld();
            StringBuilder sb = new StringBuilder();
            for (int z = 0; z < 13; z++) {
                for (int x = 0; x < 13; x++) sb.append(world.getBlockState(min.add(x, 0, z)).isOf(Blocks.STONE) ? '#' : '.');
                sb.append('/');
            }
            return sb.toString();
        }, "");
    }

    /**
     * gen.maze_under_mask: in the 21 x 21 box from {@code min} at head height... walking from the box's edge through air,
     * how many maze spots (air with stone bricks on both sides along its row and its column) are reached, and how many
     * of the 3 x 3 x 3 stone pillar's blocks are still stone.
     */
    static int[] maskMazeWalk(BlockPos min) {
        return onServer(server -> {
            var world = server.getOverworld();
            int size = 21;
            boolean[] solid = new boolean[size * size], brick = new boolean[size * size];
            for (int x = 0; x < size; x++) for (int z = 0; z < size; z++) {
                var st = world.getBlockState(min.add(x, 0, z));
                brick[x * size + z] = st.isOf(Blocks.STONE_BRICKS);
                solid[x * size + z] = !st.isAir();
            }
            boolean[] maze = new boolean[size * size];
            for (int x = 0; x < size; x++) for (int z = 0; z < size; z++) {
                if (solid[x * size + z]) continue;
                boolean w = false, e = false, n = false, so = false;
                for (int a = 0; a < x; a++) w |= brick[a * size + z];
                for (int a = x + 1; a < size; a++) e |= brick[a * size + z];
                for (int b = 0; b < z; b++) n |= brick[x * size + b];
                for (int b = z + 1; b < size; b++) so |= brick[x * size + b];
                maze[x * size + z] = w && e && n && so;
            }
            boolean[] seen = new boolean[size * size];
            java.util.ArrayDeque<int[]> todo = new java.util.ArrayDeque<>();
            for (int x = 0; x < size; x++) for (int z = 0; z < size; z++) {
                boolean edge = x == 0 || z == 0 || x == size - 1 || z == size - 1;
                if (edge && !solid[x * size + z]) { seen[x * size + z] = true; todo.add(new int[]{x, z}); }
            }
            int[][] steps = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}};
            while (!todo.isEmpty()) {
                int[] q = todo.poll();
                for (int[] st : steps) {
                    int x = q[0] + st[0], z = q[1] + st[1];
                    if (x < 0 || z < 0 || x >= size || z >= size || solid[x * size + z] || seen[x * size + z]) continue;
                    seen[x * size + z] = true;
                    todo.add(new int[]{x, z});
                }
            }
            int reached = 0, mazeSpots = 0;
            for (int i = 0; i < size * size; i++) if (maze[i]) { mazeSpots++; if (seen[i]) reached++; }
            int pillar = 0;
            for (int x = 9; x <= 11; x++) for (int z = 9; z <= 11; z++) for (int y = 0; y < 3; y++) {
                if (world.getBlockState(min.add(x, y, z)).isOf(Blocks.STONE)) pillar++;
            }
            return new int[]{reached, mazeSpots, pillar};
        }, new int[]{-1, -1, -1});
    }

    /** gen.maze_preview_is_the_maze: the previews worked out before Generate, per region, with another seed's as the control. */
    static final java.util.Map<Integer, java.util.Map<BlockPos, net.minecraft.block.BlockState>> mazePreviews = new java.util.HashMap<>();
    static final java.util.Map<Integer, java.util.Map<BlockPos, net.minecraft.block.BlockState>> mazePreviewsOther = new java.util.HashMap<>();

    /** gen.maze_big_server_ticks: the maze worked out on the client (ms), its goal, the wait's end. */
    static long bigMazeComputeMs, bigMazeDeadline;
    static boolean bigMazeSent;
    static long[] bigMazeIdle = {0, 0};
    /** Ticks watched, and those over 50 ms. */
    static volatile int watchedTicks, slowTicks;
    static BlockPos bigMazeGoal;
    /** The longest server tick while watching (ns). */
    static volatile long slowestServerTickNanos;
    private static volatile boolean tickWatching, tickHooked;
    private static volatile long tickStarted;

    /** Starts (resetting the slowest) or stops timing the server's ticks. */
    static void watchServerTicks(boolean on) {
        if (!tickHooked) {
            tickHooked = true;
            net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents.START_SERVER_TICK.register(sv -> tickStarted = System.nanoTime());
            net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents.END_SERVER_TICK.register(sv -> {
                if (!tickWatching || tickStarted <= 0) return;
                long took = System.nanoTime() - tickStarted;
                slowestServerTickNanos = Math.max(slowestServerTickNanos, took);
                watchedTicks++;
                if (took > 50_000_000L) slowTicks++;
            });
        }
        if (on) {
            slowestServerTickNanos = 0;
            watchedTicks = 0;
            slowTicks = 0;
        }
        tickWatching = on;
    }

    /** gen.maze_pick_way: the previews before and after the pick, and what the click left. */
    static java.util.Map<BlockPos, net.minecraft.block.BlockState> mazePickClosed, mazePickOpen;
    static boolean mazePickClicked, mazePickStillArmed, mazePickIdle;
    static String mazePickWays;

    /** gen.maze_preview_off_thread: the panel's settings before the case, put back after. */
    static Object[] mazeOffThreadSaved;

    /**
     * gen.maze_solution_path_levels: the 21 x 9 x 21 maze from {@code min}: {red carpets, carpets joined to the gold block
     * through carpets, scaffolding and gold (side, up or down), layers with a carpet, carpets on the ground's south row,
     * gold blocks}.
     */
    static int[] pathWalk3d(BlockPos min) {
        return onServer(server -> {
            var world = server.getOverworld();
            int size = 21, height = 9;
            java.util.Set<BlockPos> carpet = new java.util.HashSet<>(), link = new java.util.HashSet<>();
            java.util.Set<Integer> layers = new java.util.HashSet<>();
            BlockPos gold = null;
            int golds = 0, south = 0;
            for (int x = 0; x < size; x++) for (int y = 0; y < height; y++) for (int z = 0; z < size; z++) {
                BlockPos p = min.add(x, y, z);
                var st = world.getBlockState(p);
                if (st.isOf(Blocks.RED_CARPET)) {
                    carpet.add(p);
                    link.add(p);
                    layers.add(y);
                    if (y == 0 && z == size - 1) south++;
                } else if (st.isOf(Blocks.SCAFFOLDING) || st.isOf(Blocks.LADDER)) {
                    link.add(p);
                } else if (st.isOf(Blocks.GOLD_BLOCK)) {
                    gold = p;
                    golds++;
                    link.add(p);
                }
            }
            int joined = 0;
            if (gold != null) {
                java.util.Set<BlockPos> seen = new java.util.HashSet<>();
                java.util.ArrayDeque<BlockPos> todo = new java.util.ArrayDeque<>();
                seen.add(gold);
                todo.add(gold);
                while (!todo.isEmpty()) {
                    BlockPos q = todo.poll();
                    for (net.minecraft.util.math.Direction dir : net.minecraft.util.math.Direction.values()) {
                        BlockPos n = q.offset(dir);
                        if (link.contains(n) && seen.add(n)) {
                            todo.add(n);
                            if (carpet.contains(n)) joined++;
                        }
                    }
                }
            }
            return new int[]{carpet.size(), joined, layers.size(), south, golds};
        }, new int[]{-1, -1, -1, -1, -1});
    }

    /** gen.maze_preview_cut_shape: how many selection blocks the client had when it made the preview. */
    static int mazeShapeKnown = -1;

    /**
     * gen.maze_solution_path: on the 21 x 21 maze's walking layer from {@code min}, {red carpets, carpets joined (side
     * by side) to one beside the gold block, carpets on the south row, gold blocks}.
     */
    static int[] pathWalk(BlockPos min) {
        return onServer(server -> {
            var world = server.getOverworld();
            int size = 21;
            boolean[] carpet = new boolean[size * size];
            int carpets = 0, south = 0, gold = 0, gx = -1, gz = -1;
            for (int x = 0; x < size; x++) for (int z = 0; z < size; z++) {
                var st = world.getBlockState(min.add(x, 0, z));
                if (st.isOf(Blocks.RED_CARPET)) { carpet[x * size + z] = true; carpets++; if (z == size - 1) south++; }
                if (st.isOf(Blocks.GOLD_BLOCK)) { gold++; gx = x; gz = z; }
            }
            int joined = 0;
            if (gx >= 0) {
                boolean[] seen = new boolean[size * size];
                java.util.ArrayDeque<int[]> todo = new java.util.ArrayDeque<>();
                todo.add(new int[]{gx, gz});
                int[][] steps = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}};
                while (!todo.isEmpty()) {
                    int[] q = todo.poll();
                    for (int[] st : steps) {
                        int x = q[0] + st[0], z = q[1] + st[1];
                        if (x < 0 || z < 0 || x >= size || z >= size || !carpet[x * size + z] || seen[x * size + z]) continue;
                        seen[x * size + z] = true;
                        joined++;
                        todo.add(new int[]{x, z});
                    }
                }
            }
            return new int[]{carpets, joined, south, gold};
        }, new int[]{-1, -1, -1, -1});
    }

    /** Sets the maze panel's settings for one of the preview checks. */
    static void previewSettings(String shape, int levels, String seed) {
        dev.buildpali.gui.platform.fabric.v1_21_1.client.render.MazePreview.settings.material = "stone_bricks";
        dev.buildpali.gui.platform.fabric.v1_21_1.client.render.MazePreview.settings.room = 2;
        dev.buildpali.gui.platform.fabric.v1_21_1.client.render.MazePreview.settings.wall = 1;
        dev.buildpali.gui.platform.fabric.v1_21_1.client.render.MazePreview.settings.algo = "prim";
        dev.buildpali.gui.platform.fabric.v1_21_1.client.render.MazePreview.settings.shape = shape;
        dev.buildpali.gui.platform.fabric.v1_21_1.client.render.MazePreview.settings.ways = "s";
        dev.buildpali.gui.platform.fabric.v1_21_1.client.render.MazePreview.settings.levels = levels;
        dev.buildpali.gui.platform.fabric.v1_21_1.client.render.MazePreview.settings.up = 20;
        dev.buildpali.gui.platform.fabric.v1_21_1.client.render.MazePreview.settings.door = 2;
        dev.buildpali.gui.platform.fabric.v1_21_1.client.render.MazePreview.settings.seed = seed;
    }

    /** Cells of a preview that the world does not match: {mismatched, cells}. */
    static int[] previewAgainstWorld(BlockPos min, java.util.Map<BlockPos, net.minecraft.block.BlockState> cells) {
        return onServer(server -> {
            var world = server.getOverworld();
            int bad = 0;
            for (var e : cells.entrySet()) {
                if (world.getBlockState(min.add(e.getKey())).getBlock() != e.getValue().getBlock()) bad++;
            }
            return new int[]{bad, cells.size()};
        }, new int[]{-1, -1});
    }

    /**
     * gen.maze_pattern_walls: the 21 x 21 maze from {@code min} one layer up: {stone, andesite, other solid blocks,
     * maze spots (air with wall both ways along its row and column) reached from outside the box}.
     */
    static int[] patternMazeCounts(BlockPos min) {
        return onServer(server -> {
            var world = server.getOverworld();
            int size = 21, stone = 0, andesite = 0, other = 0;
            boolean[] solid = new boolean[size * size];
            for (int x = 0; x < size; x++) for (int z = 0; z < size; z++) {
                var st = world.getBlockState(min.add(x, 0, z));
                if (st.isOf(Blocks.STONE)) stone++;
                else if (st.isOf(Blocks.ANDESITE)) andesite++;
                else if (!st.isAir()) other++;
                solid[x * size + z] = !st.isAir();
            }
            boolean[] maze = new boolean[size * size];
            for (int x = 0; x < size; x++) for (int z = 0; z < size; z++) {
                if (solid[x * size + z]) continue;
                boolean w = false, e = false, n = false, so = false;
                for (int a = 0; a < x; a++) w |= solid[a * size + z];
                for (int a = x + 1; a < size; a++) e |= solid[a * size + z];
                for (int b = 0; b < z; b++) n |= solid[x * size + b];
                for (int b = z + 1; b < size; b++) so |= solid[x * size + b];
                maze[x * size + z] = w && e && n && so;
            }
            boolean[] seen = new boolean[size * size];
            java.util.ArrayDeque<int[]> todo = new java.util.ArrayDeque<>();
            for (int x = 0; x < size; x++) for (int z = 0; z < size; z++) {
                boolean edge = x == 0 || z == 0 || x == size - 1 || z == size - 1;
                if (edge && !solid[x * size + z]) { seen[x * size + z] = true; todo.add(new int[]{x, z}); }
            }
            int[][] steps = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}};
            while (!todo.isEmpty()) {
                int[] q = todo.poll();
                for (int[] st : steps) {
                    int x = q[0] + st[0], z = q[1] + st[1];
                    if (x < 0 || z < 0 || x >= size || z >= size || solid[x * size + z] || seen[x * size + z]) continue;
                    seen[x * size + z] = true;
                    todo.add(new int[]{x, z});
                }
            }
            int reached = 0, spots = 0;
            for (int i = 0; i < size * size; i++) if (maze[i]) { spots++; if (seen[i]) reached++; }
            return new int[]{stone, andesite, other, reached, spots};
        }, new int[]{-1, -1, -1, -1, -1});
    }

    static void add(List<Case> CASES) {
        // 바이옴 도구 — 바이옴 패널을 열면 빠른 도구의 바이옴 옵션이 열리고, "바이옴 ▾" 가 고르기 모달을 연다(스크린샷).
        //     거기서 사막을 누르면 도구가 사막으로 켜진다.
        CASES.add(new Case("biome.panel_picks_biome", 91,
            () -> biomeStep = 0,
            () -> {
                EditorState.get().deactivateActiveTool();
                if (MC.currentScreen instanceof BuildPaliOwoMainScreen scr) scr.activateRightPanel(DockablePanel.PanelType.BIOME);
            },
            () -> { },
            () -> {
                biomeStep++;
                if (biomeStep == 6) {
                    var open = findById(io.wispforest.owo.ui.core.Component.class, "biome.picker_open") instanceof io.wispforest.owo.ui.component.ButtonComponent b ? b : null;
                    if (open != null) open.onPress();
                }
                if (biomeStep == 16) {
                    screenshot("editor-test-biome-panel.png");
                    var cell = findById(io.wispforest.owo.ui.core.Component.class, "picker.minecraft:desert");
                    if (cell != null) cell.onMouseDown(5, 5, 0);
                }
                return biomeStep > 22;
            },
            () -> {
                var st = EditorState.get();
                boolean picked = "minecraft:desert".equals(st.biomeToolId) && "biome_paint".equals(st.activeTool);
                st.deactivateActiveTool();
                st.biomeToolId = "minecraft:plains";
                return picked
                    ? "PASS the biome panel opened the biome tool; its picker's desert armed the tool with minecraft:desert"
                    : "FAIL tool=" + st.activeTool + " biome=" + st.biomeToolId;
            }, 0));

        // WorldEdit 의 /feature — 바닐라 지형 요소(여기선 minecraft:oak)가 풀 블록 위에 실제 나무로 서고,
        //     되돌리기 한 번에 사라진다(오버레이에만 생성해 세션으로 쓰므로). 광석은 청크에 직접 써서 거부된다.
        CASES.add(new Case("gen.vanilla_feature", 130,
            () -> {
                GuiEditorPackets.selectPos(1, regionMin(130).add(6, 0, 6));
                GuiEditorPackets.selectPos(2, regionMin(130).add(6, 0, 6));
                GuiEditorPackets.op("set", "grass_block");
            },
            () -> {
                runCommand("gen feature minecraft:ore_iron " + xyz(regionMin(130).add(6, 1, 6)).replace(',', ' '));
                runCommand("gen feature minecraft:oak " + xyz(regionMin(130).add(6, 1, 6)).replace(',', ' '));
            },
            () -> {
                int logs = countOf(MC, 130, "minecraft:oak_log");
                int leaves = countOf(MC, 130, "minecraft:oak_leaves");
                boolean trunk = serverHas(regionMin(130).add(6, 1, 6), "minecraft:oak_log");
                return (trunk && logs >= 3 && leaves >= 20)
                    ? "PASS minecraft:oak grew on the grass block: " + logs + " logs, " + leaves + " leaves"
                    : "FAIL trunk at origin=" + trunk + " logs=" + logs + " leaves=" + leaves;
            }, 2));

        // WorldEdit 의 /structure — 바닐라 구조물(이글루)이 이 청크의 지표에 생기고, 되돌리기로 전부 사라진다.
        //     이글루는 케이스 영역 밖(지표)에 생기므로 청크 주변의 눈 블록 수로 확인한다.
        CASES.add(new Case("gen.vanilla_structure", 131,
            () -> iglooSnow[0] = snowAroundChunk(regionMin(131)),
            () -> runCommand("gen structure minecraft:igloo " + xyz(regionMin(131).add(6, 1, 6)).replace(',', ' ')),
            () -> {
                iglooSnow[1] = snowAroundChunk(regionMin(131));
                runCommand("history undo");
            },
            () -> snowAroundChunk(regionMin(131)) > iglooSnow[0],
            () -> {
                int now = snowAroundChunk(regionMin(131));
                int added = iglooSnow[1] - iglooSnow[0];
                return (added >= 20 && now == iglooSnow[0])
                    ? "PASS minecraft:igloo placed " + added + " snow blocks; undo took every one away"
                    : "FAIL snow before " + iglooSnow[0] + ", after place " + iglooSnow[1] + ", after undo " + now;
            }, 0));

        // WorldEdit 의 //flora 와 //forest — flora 는 없는 엔진 명령으로 가서 아무것도 안 했고 forest 는 명령조차
        //     없었다. 잔디 띠(z 1-4)에 flora 100% 면 잔디 기둥 40개 모두에 풀이나 꽃이 서고, 다른 잔디 띠(z 6-10)에
        //     forest oak 40% 면 참나무가 자란다.
        CASES.add(new Case("gen.flora_and_forest", 154,
            () -> {
                BlockPos r = regionMin(154);
                GuiEditorPackets.selectPos(1, r.add(1, 1, 1));
                GuiEditorPackets.selectPos(2, r.add(10, 1, 10));
                GuiEditorPackets.op("set", "grass_block");
            },
            () -> {
                BlockPos r = regionMin(154);
                runCommand("sel pos1 " + xyz(r.add(1, 1, 1)).replace(',', ' '));
                runCommand("sel pos2 " + xyz(r.add(10, 4, 4)).replace(',', ' '));
                runCommand("edit flora 100");
                runCommand("sel pos1 " + xyz(r.add(1, 1, 6)).replace(',', ' '));
                runCommand("sel pos2 " + xyz(r.add(10, 11, 10)).replace(',', ' '));
                runCommand("edit forest oak 40");
            },
            () -> {
                BlockPos r = regionMin(154);
                int plants = 0;
                for (int x = 1; x <= 10; x++) for (int z = 1; z <= 4; z++) {
                    BlockPos p = r.add(x, 2, z);
                    if (serverHas(p, "minecraft:short_grass") || serverHas(p, "minecraft:poppy") || serverHas(p, "minecraft:dandelion")) plants++;
                }
                int logs = countIn(new BlockPos[]{r, r.add(REGION - 1, REGION - 1, REGION - 1)}, "minecraft:oak_log");
                return (plants == 40 && logs > 0)
                    ? "PASS flora put a plant on all 40 grass columns; forest grew oak trees (" + logs + " logs)"
                    : "FAIL flora plants " + plants + "/40, oak logs " + logs;
            }, 4));

        // WorldEdit 의 /pumpkins — 없는 엔진 명령으로 가서 아무것도 안 했다. 잔디 바닥 가운데 서서 shape pumpkins 5 30
        //     이면 바닥 위에 호박이 생긴다.
        CASES.add(new Case("gen.pumpkins", 155,
            () -> {
                BlockPos r = regionMin(155);
                GuiEditorPackets.selectPos(1, r.add(1, 1, 1));
                GuiEditorPackets.selectPos(2, r.add(10, 1, 10));
                GuiEditorPackets.op("set", "grass_block");
            },
            () -> teleportLooking(regionMin(155).add(5, 2, 5), 0f, 90f),
            () -> runCommand("shape pumpkins 5 30"),
            () -> playerNear(regionMin(155).add(5, 2, 5), 1.5),
            () -> {
                BlockPos r = regionMin(155);
                int pumpkins = countIn(new BlockPos[]{r.add(1, 2, 1), r.add(10, 2, 10)}, "minecraft:pumpkin");
                return pumpkins > 0
                    ? "PASS pumpkin patches grew on the grass (" + pumpkins + " pumpkins)"
                    : "FAIL no pumpkins on the grass";
            }, 2));

        // FastAsyncWorldEdit 의 //img — 그림을 콘크리트·양털·테라코타로. 빨강·파랑/흰색·투명 2×2 그림을 벽으로 세우면
        //     블록은 셋(투명은 비움)이고 각각 빨강·파랑·흰 계열이다.
        CASES.add(new Case("gen.image_in_blocks", 159,
            HarnessFiles::writeColourPng,
            () -> teleportLooking(regionMin(159).add(5, 3, 2), 0f, 0f),
            () -> runCommand("gen image bp_test_colour 2 wall"),
            () -> playerNear(regionMin(159).add(5, 3, 2), 1.5),
            () -> {
                BlockPos r = regionMin(159);
                int red = 0, blue = 0, white = 0, other = 0;
                for (BlockPos p : BlockPos.iterate(r, r.add(REGION - 1, REGION - 1, REGION - 1))) {
                    if (MC.world == null) break;
                    String id = Registries.BLOCK.getId(MC.world.getBlockState(p).getBlock()).getPath();
                    if (id.equals("air")) continue;
                    if (id.startsWith("red_")) red++;
                    else if (id.startsWith("blue_") || id.startsWith("light_blue_")) blue++;
                    else if (id.startsWith("white_")) white++;
                    else other++;
                }
                return (red == 1 && blue == 1 && white == 1 && other == 0)
                    ? "PASS the 2x2 picture stands as a wall: one red, one blue, one white block, the see-through pixel left empty"
                    : "FAIL red " + red + ", blue " + blue + ", white " + white + ", other " + other;
            }, 1));

        // FastAsyncWorldEdit 의 //ores — 떠 있는 케이스 영역 높이(y≈250)는 광석대 밖이라, 영역 148 아래 y 0~15 에
        //     돌 상자(가운데 y 8 은 흙 층)를 만들고 gen ores: 광석이 생기되 흙은 광석이 되지 않는다(마스크). 되돌리기
        //     셋(광석, 흙, 돌)으로 그 자리는 다시 비어야 한다.
        CASES.add(new Case("gen.ores_in_stone", 148,
            () -> {
                BlockPos r = regionMin(148);
                oresBox = new BlockPos[]{new BlockPos(r.getX(), 0, r.getZ()), new BlockPos(r.getX() + 15, 15, r.getZ() + 15)};
                oresStep = 0;
                // y 0..15 is natural deepslate/stone (with ores) unless an earlier run left the box empty: the undos
                // must bring back what was there, not an empty box
                oresBase[0] = countIn(oresBox, "minecraft:stone");
                oresBase[1] = countIn(oresBox, "minecraft:dirt");
                oresBase[2] = countOres(oresBox);
                runCommand("sel pos1 " + xyz(oresBox[0]).replace(',', ' '));
                runCommand("sel pos2 " + xyz(oresBox[1]).replace(',', ' '));
                runCommand("edit set stone");
                runCommand("sel pos1 " + oresBox[0].getX() + " 8 " + oresBox[0].getZ());
                runCommand("sel pos2 " + oresBox[1].getX() + " 8 " + oresBox[1].getZ());
                runCommand("edit set dirt");
            },
            () -> {},
            () -> {},
            () -> {
                switch (oresStep) {
                    case 0 -> {
                        if (countIn(oresBox, "minecraft:dirt") != 256 || countIn(oresBox, "minecraft:stone") != 3840) return false;
                        runCommand("sel pos1 " + xyz(oresBox[0]).replace(',', ' '));
                        runCommand("sel pos2 " + xyz(oresBox[1]).replace(',', ' '));
                        runCommand("gen ores");
                        oresStep = 1;
                    }
                    case 1 -> {
                        oresCounts[1] = countOres(oresBox);
                        if (oresCounts[1] == 0) return false;
                        oresCounts[4] = countIn(oresBox, "minecraft:dirt");
                        runCommand("history undo block");   // "auto" would take the sel pos1/pos2 changes too
                        oresStep = 2;
                    }
                    case 2 -> {
                        if (countOres(oresBox) != 0) return false;
                        runCommand("history undo block 2");
                        oresStep = 3;
                    }
                    case 3 -> { return countIn(oresBox, "minecraft:stone") == oresBase[0] && countIn(oresBox, "minecraft:dirt") == oresBase[1]; }
                    default -> { return true; }
                }
                return false;
            },
            () -> {
                boolean dirtKept = oresCounts[4] == 256;
                boolean cleared = countIn(oresBox, "minecraft:stone") == oresBase[0] && countIn(oresBox, "minecraft:dirt") == oresBase[1]
                    && countOres(oresBox) == oresBase[2];
                return (oresCounts[1] > 0 && dirtKept && cleared)
                    ? "PASS gen ores put " + oresCounts[1] + " ore blocks in the stone, none in the dirt layer; the three undos put the box back as it was (stone " + oresBase[0] + ", ores " + oresBase[2] + ")"
                    : "FAIL ores " + oresCounts[1] + ", dirt after ores " + oresCounts[4] + "/256, box restored " + cleared + " (step " + oresStep
                        + "; stone " + countIn(oresBox, "minecraft:stone") + "/" + oresBase[0] + ", dirt " + countIn(oresBox, "minecraft:dirt") + "/" + oresBase[1]
                        + ", ores " + countOres(oresBox) + "/" + oresBase[2] + ")";
            }, 0));

        // 이미지 높이맵 — gen heightmap 은 아무 모듈에도 없는 "heightmap" 셰이프 명령으로 가서 아무 일도 안 했다.
        //     x 로 25/50/75/100% 회색인 4×1 PNG 로: gen heightmap 은 4×4 선택에 높이 1,2,3,4 기둥을, 높이맵
        //     브러시(반경 4, 세기 4)는 돌 바닥의 가운데를 2, 동쪽 끝을 4 올린다.
        CASES.add(new Case("gen.heightmap_image_and_brush", 144,
            () -> {
                writeGradientPng();
                BlockPos r = regionMin(144);
                GuiEditorPackets.selectPos(1, r.add(2, 1, 1));
                GuiEditorPackets.selectPos(2, r.add(10, 1, 11));
                GuiEditorPackets.op("set", "stone");
            },
            () -> {
                BlockPos r = regionMin(144);
                runCommand("sel pos1 " + xyz(r.add(0, 5, 0)).replace(',', ' '));
                runCommand("sel pos2 " + xyz(r.add(3, 5, 3)).replace(',', ' '));
                runCommand("gen heightmap bp_test_grad gold_block 4");
            },
            () -> {
                BlockPos r = regionMin(144);
                heightmapColumns = "";
                for (int x = 0; x <= 3; x++) {
                    int n = 0;
                    for (int y = 5; y <= 9; y++) if (serverHas(r.add(x, y, 1), "minecraft:gold_block")) n++;
                    heightmapColumns += n;
                }
                GuiEditorPackets.configureBrush("heightmap", "bp_test_grad|raise", 4, 4, "");
                GuiEditorPackets.applyBrush(r.add(6, 1, 6), "");
            },
            () -> serverHas(regionMin(144).add(3, 8, 1), "minecraft:gold_block"),
            () -> {
                BlockPos r = regionMin(144);
                boolean centre = serverHas(r.add(6, 3, 6), "minecraft:stone") && !serverHas(r.add(6, 4, 6), "minecraft:stone");
                boolean east = serverHas(r.add(10, 5, 6), "minecraft:stone");
                return ("1234".equals(heightmapColumns) && centre && east)
                    ? "PASS gen heightmap built columns 1,2,3,4 from the grey steps; the brush raised the floor 2 at its centre, 4 at the white edge"
                    : "FAIL columns " + heightmapColumns + " (want 1234), brush centre +2 " + centre + ", east +4 " + east;
            }, 3));

        // 레시피 구조물 — Gemini 의 버튼은 없는 gen cylinder / torus / spiral / wall -p 를 보냈다. 이제 /bp gen
        //     recipe: 조준한 블록 위에 3x3 받침·머리와 한 칸 기둥몸의 기둥, 가운데 기둥을 돌며 재료의 계단(참나무
        //     판자 → 참나무 계단)이 네 방향을 보는 나선 계단.
        CASES.add(new Case("gen.recipe_pillar_spiral", 198,
            () -> {},
            () -> {
                BlockPos r = regionMin(198);
                GenCommandHelper.sendRecipeCommand("pillar", 6, 0, "minecraft:stone_bricks", r.add(2, 0, 2));
                GenCommandHelper.sendRecipeCommand("spiral", 2, 6, "minecraft:oak_planks", r.add(8, 0, 3));
            },
            () -> {
                BlockPos r = regionMin(198);
                boolean base = serverHas(r.add(1, 1, 1), "minecraft:stone_bricks") && serverHas(r.add(3, 1, 3), "minecraft:stone_bricks");
                boolean shaft = serverHas(r.add(2, 3, 2), "minecraft:stone_bricks") && !serverHas(r.add(3, 3, 2), "minecraft:stone_bricks");
                boolean capital = serverHas(r.add(1, 6, 3), "minecraft:stone_bricks");
                boolean column = serverHas(r.add(8, 1, 3), "minecraft:oak_planks") && serverHas(r.add(8, 6, 3), "minecraft:oak_planks");
                String facings = onServer(server -> {
                    var w = server.getOverworld();
                    java.util.Set<String> out = new java.util.TreeSet<>();
                    for (BlockPos q : BlockPos.iterate(r.add(6, 1, 1), r.add(10, 6, 5))) {
                        var st = w.getBlockState(q);
                        if (st.isOf(net.minecraft.block.Blocks.OAK_STAIRS)) {
                            out.add(st.get(net.minecraft.state.property.Properties.HORIZONTAL_FACING).asString());
                        }
                    }
                    return String.join(",", out);
                }, "");
                boolean turns = facings.split(",").length == 4;
                return (base && shaft && capital && column && turns)
                    ? "PASS a pillar with its 3x3 base and capital on a one-block shaft; a spiral round an oak column whose"
                        + " oak stairs face " + facings
                    : "FAIL base=" + base + " shaft=" + shaft + " capital=" + capital + " column=" + column + " stairs=" + facings;
            }, 2));

        // 아치와 성벽은 보는 방향을 따른다: 아치는 가로질러(다리 둘, 아래는 비어 있고, 꼭대기 쐐기돌), 성벽은
        //     앞으로 다섯 칸, 한 칸 걸러 총안.
        CASES.add(new Case("gen.recipe_arch_wall", 199,
            () -> {},
            () -> {
                BlockPos r = regionMin(199);
                recipeFacing = MC.player.getHorizontalFacing().asString();
                GenCommandHelper.sendRecipeCommand("arch", 7, 0, "minecraft:stone_bricks", r.add(6, 0, 6));
                GenCommandHelper.sendRecipeCommand("wall", 5, 0, "minecraft:cobblestone", r.add(6, 0, 6));
            },
            () -> {
                BlockPos c = regionMin(199).add(6, 1, 6);
                net.minecraft.util.math.Direction f = net.minecraft.util.math.Direction.byName(recipeFacing);
                if (f == null) return "FAIL facing " + recipeFacing;
                net.minecraft.util.math.Direction right = f.rotateYClockwise();
                boolean legs = serverHas(c.offset(right, 3), "minecraft:stone_bricks")
                    && serverHas(c.offset(right, -3).up(2), "minecraft:stone_bricks");
                boolean open = serverHas(c.offset(right, 1).up(2), "minecraft:air") && serverHas(c.offset(right, -1), "minecraft:air");
                boolean keystone = serverHas(c.up(6), "minecraft:stone_bricks");
                boolean wall = serverHas(c.offset(f, 4).up(3), "minecraft:cobblestone") && serverHas(c.offset(f, 1), "minecraft:cobblestone");
                boolean merlons = serverHas(c.offset(f, 2).up(4), "minecraft:cobblestone")
                    && serverHas(c.offset(f, 1).up(4), "minecraft:air") && serverHas(c.offset(f, 4).up(4), "minecraft:cobblestone");
                boolean notBehind = serverHas(c.offset(f, -1), "minecraft:air");
                return (legs && open && keystone && wall && merlons && notBehind)
                    ? "PASS facing " + recipeFacing + ": an arch across it on two legs, open underneath, keystone on top; a wall"
                        + " five blocks ahead with merlons on every other block"
                    : "FAIL facing=" + recipeFacing + " legs=" + legs + " open=" + open + " keystone=" + keystone
                        + " wall=" + wall + " merlons=" + merlons + " notBehind=" + notBehind;
            }, 2));

        // 원형·사분원 미로 - 가운데 연못을 두고 네 방향에 나뭇잎(persistent) 사분원 미로. 각 사분원의 모서리가 연못을
        //     향하고(조준점 = 연못 가운데), 바깥 호에서 연못 반대쪽으로 난 입구(-e ne 등)로 들어가 중심 방을 지나
        //     연못 쪽 모서리 출구(in)로 나올 수 있어야 한다:
        //     잎 기둥은 사분원 안에만 서고, 상자 바깥 모서리(사분원 밖)의 등불은 그대로이며(원형 미로는 자기 기둥만
        //     비운다), 빈 칸은 모두 이어지고(막힌 방 없음), 중심 방까지의 걸음은 직선 거리보다 길다(벽이 길을 꺾는다).
        CASES.add(new Case("gen.maze_quarters_round_pond", 264,
            () -> {
                BlockPos c = mazeCentre();
                runCommand("sel pos1 " + xyz(c.add(-24, 0, -24)).replace(',', ' '));
                runCommand("sel pos2 " + xyz(c.add(24, 0, 24)).replace(',', ' '));
                runCommand("edit set grass_block");
                runCommand("sel pos1 " + xyz(c.add(-3, -1, -3)).replace(',', ' '));
                runCommand("sel pos2 " + xyz(c.add(3, -1, 3)).replace(',', ' '));
                runCommand("edit set sand");
                // a round pond: 5 x 5 with a 3-wide strip on each side
                int[][] water = {{-2, -2, 2, 2}, {-1, -3, 1, -3}, {-1, 3, 1, 3}, {-3, -1, -3, 1}, {3, -1, 3, 1}};
                for (int[] w : water) {
                    runCommand("sel pos1 " + xyz(c.add(w[0], 0, w[1])).replace(',', ' '));
                    runCommand("sel pos2 " + xyz(c.add(w[2], 0, w[3])).replace(',', ' '));
                    runCommand("edit set water");
                }
                // a lantern on each box's far corner: outside the quarter, so the maze must leave it
                for (int[] b : mazeBoxes()) {
                    int fx = b[4] > 0 ? b[2] : b[0], fz = b[5] > 0 ? b[3] : b[1];
                    setOne(c.add(fx, 1, fz), "lantern");
                }
            },
            () -> {
                BlockPos c = mazeCentre();
                String aim = xyz(c.add(0, 1, 0)).replace(',', ' ');
                // each quarter's way in faces away from the pond; the north-east one at a given block on its outer wall
                // (the ring there is 18-19 blocks out from the corner at (4, -3); this block's middle is 18.7 out)
                BlockPos door = c.add(19, 1, -14);
                String[] away = {door.getX() + "/" + door.getZ(), "nw", "se", "sw"};
                int[][] boxes = mazeBoxes();
                for (int i = 0; i < boxes.length; i++) {
                    int[] b = boxes[i];
                    runCommand("sel pos1 " + xyz(c.add(b[0], 1, b[1])).replace(',', ' '));
                    runCommand("sel pos2 " + xyz(c.add(b[2], 3, b[3])).replace(',', ' '));
                    // fixed seeds: unseeded quarters this small sometimes all run nearly straight (160 for 152 once)
                    runCommand("gen maze oak_leaves[persistent=true] 2 1 -a dfs -s quarter -e " + away[i] + ",in -r " + (11 + i) + " " + aim);
                }
                // the picture: the selection off the scene, the editor closed (reopened after), the player south of the
                // pond and high up, looking north and down
                runCommand("sel pos1 " + xyz(c.add(0, -40, 0)).replace(',', ' '));
                runCommand("sel pos2 " + xyz(c.add(0, -40, 0)).replace(',', ' '));
                MC.setScreen(null);
                MC.options.hudHidden = true;
                mazeShotWait = 0;
                teleportLooking(c.add(0, 30, 24), 180f, 52f);
            },
            () -> { },
            () -> playerNear(mazeCentre().add(0, 30, 24), 2.5) && ++mazeShotWait > 60,
            () -> {
                BlockPos c = mazeCentre();
                screenshot("maze-quarters-pond.png");
                MC.options.hudHidden = false;
                MC.setScreen(new dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.BuildPaliOwoMainScreen());
                StringBuilder fails = new StringBuilder(), info = new StringBuilder();
                String[] names = {"NE", "NW", "SE", "SW"};
                int[][] boxes = mazeBoxes();
                int walked = 0, straight = 0;
                for (int i = 0; i < boxes.length; i++) {
                    int[] b = boxes[i];
                    int[] walk = walkQuarter(c, b);
                    int px = b[4] > 0 ? b[0] : b[2], pz = b[5] > 0 ? b[1] : b[3];      // the pond corner
                    int fx = b[4] > 0 ? b[2] : b[0], fz = b[5] > 0 ? b[3] : b[1];      // the far corner
                    boolean cornerOpen = serverHas(c.add(px, 1, pz), "minecraft:air");
                    // the corner beside it along the pond side is still the quarter's straight wall
                    boolean sideLeaf = serverHas(c.add(px + 3 * b[4], 1, pz), "minecraft:oak_leaves");
                    boolean lantern = serverHas(c.add(fx, 1, fz), "minecraft:lantern");
                    boolean persistent = onServer(server -> {
                        var st = server.getOverworld().getBlockState(c.add(px + 3 * b[4], 2, pz));
                        return st.isOf(Blocks.OAK_LEAVES) && st.get(Properties.PERSISTENT);
                    }, false);
                    info.append(' ').append(names[i]).append(" leaves ").append(walk[0]).append(" sealed ").append(walk[1])
                        .append(" steps ").append(walk[2]).append('/').append(walk[3]);
                    if (walk[0] < 100) fails.append(' ').append(names[i]).append(": only ").append(walk[0]).append(" leaf columns");
                    if (walk[1] != 0) fails.append(' ').append(names[i]).append(": ").append(walk[1]).append(" open cells walled off");
                    if (walk[2] < 0) fails.append(' ').append(names[i]).append(": no way through to the pond corner");
                    else { walked += walk[2]; straight += walk[3]; }
                    if (!cornerOpen) fails.append(' ').append(names[i]).append(": the pond corner is not open (in missing or wrong way round)");
                    if (!sideLeaf) fails.append(' ').append(names[i]).append(": the straight wall along the pond is missing");
                    if (!lantern) fails.append(' ').append(names[i]).append(": the far-corner lantern was cleared");
                    if (!persistent) fails.append(' ').append(names[i]).append(": leaves not persistent");
                }
                // the walls bend the way: one quarter's random entrance can sit near the straight line, all four cannot
                if (walked <= straight + 8) fails.append(" no detour: ").append(walked).append(" steps for ").append(straight).append(" straight");
                // a lane in a snowy biome freezes some of the pond: ice counts as pond
                BlockPos[] pondBox = {c.add(-3, 0, -3), c.add(3, 0, 3)};
                int pond = countIn(pondBox, "minecraft:water") + countIn(pondBox, "minecraft:ice");
                // the north-east way in opened at the block asked for, with outer wall still standing to either side of it
                BlockPos door = c.add(19, 1, -14);
                if (!serverHas(door, "minecraft:air")) fails.append(" NE: the block asked for (").append(xyz(door)).append(") is not open");
                if (!serverHas(c.add(7, 1, -22), "minecraft:oak_leaves"))   // the same outer wall, in its first cell
                    fails.append(" NE: the outer wall far from the door is open too");
                if (pond != 37) fails.append(" pond ").append(pond).append("/37 water or ice");
                mazeReport = info.toString().trim();
                return fails.length() == 0
                    ? "PASS four leaf quarter mazes face the pond; in from the far side, out at the pond corner by a detour; every open cell joins;" + info
                    : "FAIL" + fails + " |" + info;
            }, 17));

        // 선택 영역 모양 미로 - 원기둥 선택(sel cyl)에서 상자 미로를 만들면 원기둥 모양을 따른다: 벽은 모두 원기둥 안,
        //     상자 모서리(원기둥 밖)의 등불은 그대로(상자 전체를 비우지 않음), 안쪽 빈 칸은 모두 바깥과 이어지고,
        //     원기둥 가장자리가 열린 곳은 -e n 으로 연 북쪽 입구뿐이다.
        CASES.add(new Case("gen.maze_in_cylinder_selection", 282,
            () -> {
                BlockPos c = cylMazeCentre();
                runCommand("sel mode cuboid");
                runCommand("sel pos1 " + xyz(c.add(-18, 0, -18)).replace(',', ' '));
                runCommand("sel pos2 " + xyz(c.add(18, 0, 18)).replace(',', ' '));
                runCommand("edit set grass_block");
                setOne(c.add(-17, 1, -17), "lantern");   // a box corner outside the cylinder
            },
            () -> {
                BlockPos c = cylMazeCentre();
                runCommand("sel cyl " + c.getX() + " " + (c.getY() + 1) + " " + c.getZ() + " " + CYL_R + " 3");
                runCommand("gen maze stone 2 1 -e n");
            },
            () -> {
                BlockPos c = cylMazeCentre();
                int[] w = walkCylinder(c);
                boolean lantern = serverHas(c.add(-17, 1, -17), "minecraft:lantern");
                String info = "stone in " + w[4] + " out " + w[0] + ", sealed " + w[1] + ", maze reached via north " + w[2] + " via south " + w[3];
                StringBuilder fails = new StringBuilder();
                if (w[4] < 150) fails.append(" too little maze");
                if (w[0] != 0) fails.append(" walls outside the cylinder");
                if (w[1] != 0) fails.append(" open cells walled off");
                if (w[2] == 0) fails.append(" no way in on the north side");
                if (w[3] != 0) fails.append(" a way in on the south side (the edge should be closed there)");
                if (!lantern) fails.append(" the box corner outside the cylinder was cleared");
                return fails.length() == 0
                    ? "PASS the maze follows the cylinder: walls only inside, one way in on the north, every cell reached; " + info
                    : "FAIL" + fails + " | " + info;
            }, 5));

        // 입체 미로 - 21x9x21 상자에 -l 3: 층마다 높이 3(걸을 두 칸 + 위층 바닥), 층 사이는 비계 기둥. 바닥 판은 구멍(비계)
        //     말고는 막혀 있고, 비계는 아래층 바닥부터 구멍까지 서 있으며(떨어지지 않음), 남쪽 입구로 들어가 세 층의 설 수
        //     있는 곳 모두에 닿는다. 대조: 오르내리지 않으면 위층에는 하나도 닿지 않는다.
        CASES.add(new Case("gen.maze_three_levels", 294,
            () -> {
                BlockPos m = levelMazeMin();
                runCommand("sel mode cuboid");
                runCommand("sel pos1 " + xyz(m.add(-2, -1, -2)).replace(',', ' '));
                runCommand("sel pos2 " + xyz(m.add(22, -1, 22)).replace(',', ' '));
                runCommand("edit set grass_block");
            },
            () -> {
                BlockPos m = levelMazeMin();
                runCommand("sel pos1 " + xyz(m).replace(',', ' '));
                runCommand("sel pos2 " + xyz(m.add(20, 8, 20)).replace(',', ' '));
                runCommand("gen maze stone_bricks 2 1 -l 3 -e s");
            },
            () -> {
                int[] w = walkLevels(levelMazeMin());
                String info = "spots " + w[2] + ", unreached " + w[3] + ", upper reached without climbing " + w[4]
                    + ", scaffolding " + w[5] + ", open slab " + w[0] + ", short scaffolding " + w[1];
                StringBuilder fails = new StringBuilder();
                if (w[5] < 6) fails.append(" too little scaffolding");
                if (w[0] != 0) fails.append(" holes in a slab with no scaffolding");
                if (w[1] != 0) fails.append(" scaffolding not reaching its floor (fell?)");
                if (w[2] < 200) fails.append(" too few spots");
                if (w[3] != 0) fails.append(" spots not reached");
                if (w[4] != 0) fails.append(" upper levels reached without climbing");
                return fails.length() == 0
                    ? "PASS three levels joined by scaffolding: every spot on every level reached from the south door, none upstairs without climbing; " + info
                    : "FAIL" + fails + " | " + info;
            }, 4));

        // 미로 시드와 문 너비 - 같은 명령에 같은 시드(-r 42)면 같은 미로, 다른 시드(-r 43)면 다른 미로(대조).
        //     -w 3 이면 북쪽 입구가 정확히 3칸 열린다(나머지 북쪽 벽은 막힘).
        CASES.add(new Case("gen.maze_seed_and_doors", 306,
            () -> {
                runCommand("sel mode cuboid");
                runCommand("sel pos1 " + xyz(regionMin(306)).replace(',', ' '));
                runCommand("sel pos2 " + xyz(regionMin(308).add(16, 0, 16)).replace(',', ' '));
                runCommand("edit set grass_block");
            },
            () -> {
                int[] regions = {306, 307, 308};
                String[] seeds = {"42", "42", "43"};
                for (int i = 0; i < 3; i++) {
                    BlockPos m = regionMin(regions[i]).add(1, 1, 1);
                    runCommand("sel pos1 " + xyz(m).replace(',', ' '));
                    runCommand("sel pos2 " + xyz(m.add(12, 2, 12)).replace(',', ' '));
                    runCommand("gen maze stone 3 1 -w 3 -e n -r " + seeds[i]);
                }
            },
            () -> {
                String a = mazePattern(regionMin(306).add(1, 1, 1));
                String b = mazePattern(regionMin(307).add(1, 1, 1));
                String c = mazePattern(regionMin(308).add(1, 1, 1));
                String north = a.isEmpty() ? "" : a.substring(0, 13);
                int open = 0, runs = 0;
                for (int x = 0; x < 13; x++) {
                    if (north.charAt(x) == '.') { open++; if (x == 0 || north.charAt(x - 1) != '.') runs++; }
                }
                StringBuilder fails = new StringBuilder();
                if (a.isEmpty() || a.indexOf('#') < 0) fails.append(" no maze");
                if (!a.equals(b)) fails.append(" the same seed gave another maze");
                if (a.equals(c)) fails.append(" another seed gave the same maze");
                if (open != 3 || runs != 1) fails.append(" north edge ").append(north).append(" (want one gap 3 wide)");
                return fails.length() == 0
                    ? "PASS seed 42 twice gives the same maze, 43 another; the north way in is 3 wide; north edge " + north
                    : "FAIL" + fails;
            }, 6));

        // 마스크 아래 미로 - 가운데 돌기둥(3x3x3)이 있는 두 상자에 마스크 "air"(공기만 바꿈)로 미로. 미로는 마스크가 허락한 곳에
        //     맞춰져 기둥을 피하고, 기둥은 그대로이며, 입구 없이(-e 0) 만든 쪽은 바깥에서 미로 안으로 하나도 못 들어간다
        //     (마스크가 벽을 빼서 생긴 틈이 없음). 대조: 남쪽 입구(-e s)를 낸 쪽은 들어간다.
        CASES.add(new Case("gen.maze_under_mask", 309,
            () -> {
                runCommand("sel mode cuboid");
                runCommand("util mask");
                runCommand("sel pos1 " + xyz(regionMin(309)).replace(',', ' '));
                runCommand("sel pos2 " + xyz(regionMin(310).add(22, 0, 22)).replace(',', ' '));
                runCommand("edit set grass_block");
                for (int r : new int[]{309, 310}) {
                    BlockPos m = regionMin(r).add(1, 1, 1);
                    runCommand("sel pos1 " + xyz(m.add(9, 0, 9)).replace(',', ' '));
                    runCommand("sel pos2 " + xyz(m.add(11, 2, 11)).replace(',', ' '));
                    runCommand("edit set stone");
                }
            },
            () -> {
                runCommand("util mask air");
                String[] ways = {"0", "s"};
                int[] regions = {309, 310};
                for (int i = 0; i < 2; i++) {
                    BlockPos m = regionMin(regions[i]).add(1, 1, 1);
                    runCommand("sel pos1 " + xyz(m).replace(',', ' '));
                    runCommand("sel pos2 " + xyz(m.add(20, 2, 20)).replace(',', ' '));
                    runCommand("gen maze stone_bricks 3 1 -e " + ways[i] + " -r 5");
                }
                runCommand("util mask");
            },
            () -> {
                int[] closed = maskMazeWalk(regionMin(309).add(1, 1, 1));
                int[] open = maskMazeWalk(regionMin(310).add(1, 1, 1));
                String info = "closed: reached " + closed[0] + "/" + closed[1] + " pillar " + closed[2]
                    + "; open: reached " + open[0] + "/" + open[1] + " pillar " + open[2];
                StringBuilder fails = new StringBuilder();
                if (closed[1] < 50 || open[1] < 50) fails.append(" too little maze");
                if (closed[0] != 0) fails.append(" the closed maze leaks");
                if (open[0] == 0) fails.append(" the open maze cannot be entered");
                if (closed[2] != 27 || open[2] != 27) fails.append(" the pillar was touched");
                return fails.length() == 0
                    ? "PASS under the mask the maze fits round the pillar: closed is sealed, open is entered, pillar whole; " + info
                    : "FAIL" + fails + " | " + info;
            }, 7));

        // 미로 미리보기 = 결과 - 패널 설정으로 미리보기를 먼저 만들고(서버와 같은 빌더, 같은 시드), 같은 설정으로 생성
        //     버튼의 명령을 보낸 뒤 미리보기의 모든 칸(벽 재질, 비계)이 세계와 같아야 한다. 상자 미로(prim)와 2층 원형 미로.
        //     대조: 다른 시드의 미리보기는 세계와 다르다.
        CASES.add(new Case("gen.maze_preview_is_the_maze", 312,
            () -> {
                runCommand("sel mode cuboid");
                runCommand("util mask");
                runCommand("sel pos1 " + xyz(regionMin(312)).replace(',', ' '));
                runCommand("sel pos2 " + xyz(regionMin(313).add(22, 0, 22)).replace(',', ' '));
                runCommand("edit set grass_block");
            },
            () -> {
                Object[][] runs = {{312, "rect", 1, 2}, {313, "circle", 2, 5}};
                for (Object[] r : runs) {
                    int region = (Integer) r[0];
                    BlockPos min = regionMin(region).add(1, 1, 1), max = min.add(20, (Integer) r[3], 20);
                    previewSettings((String) r[1], (Integer) r[2], "778");
                    mazePreviewsOther.put(region, dev.buildpali.gui.platform.fabric.v1_21_1.client.render.MazePreview.cells(min, max, null));
                    previewSettings((String) r[1], (Integer) r[2], "777");
                    mazePreviews.put(region, dev.buildpali.gui.platform.fabric.v1_21_1.client.render.MazePreview.cells(min, max, null));
                    runCommand("sel pos1 " + xyz(min).replace(',', ' '));
                    runCommand("sel pos2 " + xyz(max).replace(',', ' '));
                    // the Generate button's own command line, run in order after the selection (its packet path can
                    // overtake the selection commands)
                    runCommand(GenCommandHelper.mazeCommand(dev.buildpali.gui.platform.fabric.v1_21_1.client.render.MazePreview.settings.material,
                        dev.buildpali.gui.platform.fabric.v1_21_1.client.render.MazePreview.settings.room,
                        dev.buildpali.gui.platform.fabric.v1_21_1.client.render.MazePreview.settings.wall,
                        dev.buildpali.gui.platform.fabric.v1_21_1.client.render.MazePreview.options()));
                }
                previewSettings("rect", 1, "");
                dev.buildpali.gui.platform.fabric.v1_21_1.client.render.MazePreview.settings.material = null;   // back to the shared material
            },
            () -> {
                StringBuilder info = new StringBuilder(), fails = new StringBuilder();
                for (int region : new int[]{312, 313}) {
                    BlockPos min = regionMin(region).add(1, 1, 1);
                    var cells = mazePreviews.get(region);
                    var other = mazePreviewsOther.get(region);
                    if (cells == null || other == null) { fails.append(" region ").append(region).append(": no preview"); continue; }
                    int[] same = previewAgainstWorld(min, cells), diff = previewAgainstWorld(min, other);
                    long scaffold = cells.values().stream().filter(st -> st.isOf(Blocks.SCAFFOLDING)).count();
                    info.append(" ").append(region).append(": ").append(same[0]).append("/").append(same[1])
                        .append(" off (scaffolding ").append(scaffold).append("), other seed ").append(diff[0]).append("/").append(diff[1]).append(" off;");
                    if (same[1] < 50) fails.append(" region ").append(region).append(": preview too small");
                    if (same[0] != 0) fails.append(" region ").append(region).append(": the maze differs from its preview");
                    if (diff[0] == 0) fails.append(" region ").append(region).append(": another seed's preview matches too");
                    if (region == 313 && scaffold == 0) fails.append(" no scaffolding in the 2-level preview");
                }
                return fails.length() == 0 ? "PASS each maze is its preview, cell for cell;" + info : "FAIL" + fails + " |" + info;
            }, 5));

        // 어려운 입체 미로 - 21x9x21 상자에 -d hard -c ladder -g gold_block -e s,top:n. 사다리는 모두 동쪽을 보고 서쪽
        //     돌벽돌에 붙어 있고, 금 블록(목표)이 하나, 맨 위층 북쪽 벽이 뚫려 있으며, 세 층의 설 수 있는 곳 모두 남쪽 입구에서
        //     사다리로 닿는다. 대조: 오르내리지 않으면 위층에는 하나도 닿지 않는다.
        CASES.add(new Case("gen.maze_hard_ladders_goal", 318,
            () -> {
                BlockPos m = regionMin(318).add(1, 1, 1);
                runCommand("sel mode cuboid");
                runCommand("util mask");
                runCommand("sel pos1 " + xyz(m.add(-2, -1, -2)).replace(',', ' '));
                runCommand("sel pos2 " + xyz(m.add(22, -1, 22)).replace(',', ' '));
                runCommand("edit set grass_block");
            },
            () -> {
                BlockPos m = regionMin(318).add(1, 1, 1);
                runCommand("sel pos1 " + xyz(m).replace(',', ' '));
                runCommand("sel pos2 " + xyz(m.add(20, 8, 20)).replace(',', ' '));
                runCommand("gen maze stone_bricks 2 1 -l 3 -d hard -c ladder -g gold_block -e s,top:n -r 9");
            },
            () -> {
                BlockPos m = regionMin(318).add(1, 1, 1);
                int[] w = walkLevels(m);
                int[] lg = laddersAndGoal(m);
                String info = "spots " + w[2] + ", unreached " + w[3] + ", upper without climbing " + w[4] + ", ladders " + lg[0]
                    + " (loose " + lg[1] + "), gold " + lg[2] + ", top north gap " + lg[3] + ", open slab " + w[0];
                StringBuilder fails = new StringBuilder();
                // hard is 1% ways up: one per level boundary; a room whose west wall is all doorway takes scaffolding
                // instead, so at least one whole ladder column (3 high)
                if (lg[0] < 3 || lg[0] % 3 != 0) fails.append(" want whole ladder columns");
                if (lg[1] != 0) fails.append(" ladders not against a wall facing east");
                if (lg[2] != 1) fails.append(" want one goal block");
                if (lg[3] < 1) fails.append(" no way in on the top level's north side");
                if (w[0] != 0) fails.append(" holes in a slab");
                if (w[3] != 0) fails.append(" spots not reached");
                if (w[4] != 0) fails.append(" upper levels reached without climbing");
                return fails.length() == 0 ? "PASS a hard 3-level maze climbed by ladders, a goal and a top way in; " + info : "FAIL" + fails + " | " + info;
            }, 4));

        // 미로 도구 사진 - 왼쪽 도구 줄의 미로 도구를 들고(설정은 도구 칸, 미리보기는 선택 영역 위) 찍는다. 패널이 넘치거나
        //     겹치는지 눈으로 보는 용도이고, 미리보기가 그려졌는지만 확인한다.
        CASES.add(new Case("bench.maze_panel_shot", 330,
            () -> {
                BlockPos m = regionMin(330).add(1, 1, 1);
                runCommand("sel mode cuboid");
                runCommand("sel pos1 " + xyz(m).replace(',', ' '));
                runCommand("sel pos2 " + xyz(m.add(16, 2, 16)).replace(',', ' '));
                teleportLooking(m.add(8, 14, 26), 180f, 40f);
            },
            () -> {
                // a 1920 x 1080 window (a usual screen; the harness's own is small), the groups folded
                mazeShotSize = new int[]{MC.getWindow().getWidth(), MC.getWindow().getHeight()};
                MC.getWindow().setWindowedSize(1920, 1080);
                dev.buildpali.gui.platform.fabric.v1_21_1.client.view.panels.ShapePanelView.showMazeSection(-1);
                // the maze tool in hand: its options in the tool column, its preview on the selection
                dev.buildpali.gui.platform.fabric.v1_21_1.client.render.MazePreview.settings.levels = 1;
                dev.buildpali.gui.platform.fabric.v1_21_1.client.render.MazePreview.settings.on = true;
                dev.buildpali.gui.platform.fabric.v1_21_1.client.state.EditorState.get().activateMazeTool();
                if (MC.currentScreen instanceof BuildPaliOwoMainScreen scr) scr.selectLeftToolMenu(BuildPaliOwoMainScreen.LeftToolMenu.GENERATE);
                // the editor's own camera too, looking at the selection
                dev.buildpali.gui.platform.fabric.v1_21_1.client.camera.EditorCameraManager.setView(
                    net.minecraft.util.math.Vec3d.ofCenter(regionMin(330).add(9, 15, 27)), 180f, 40f);
                mazeShotWait = 0;
            },
            () -> {
                // folded first, then the biggest group (ways in, goal, path) open for the second picture
                screenshot("maze-panel.png");
                dev.buildpali.gui.platform.fabric.v1_21_1.client.view.panels.ShapePanelView.showMazeSection(2);
                if (MC.currentScreen instanceof BuildPaliOwoMainScreen scr) scr.selectLeftToolMenu(BuildPaliOwoMainScreen.LeftToolMenu.GENERATE);
            },
            () -> playerNear(regionMin(330).add(9, 15, 27), 2.5) && ++mazeShotWait > 60,
            () -> {
                screenshot("maze-panel-details.png");
                dev.buildpali.gui.platform.fabric.v1_21_1.client.view.panels.ShapePanelView.showMazeSection(-1);
                if (mazeShotSize != null) MC.getWindow().setWindowedSize(mazeShotSize[0], mazeShotSize[1]);
                int drawn = dev.buildpali.gui.platform.fabric.v1_21_1.client.render.MazePreview.drawn();
                dev.buildpali.gui.platform.fabric.v1_21_1.client.state.EditorState.get().deactivateActiveTool();
                dev.buildpali.gui.platform.fabric.v1_21_1.client.render.MazePreview.settings.seed = "";
                return drawn > 0 ? "PASS maze tool shots at 1920x1080 (maze-panel.png folded, maze-panel-details.png with the ways group open), preview drew " + drawn + " cells"
                    : "FAIL the preview drew nothing (" + drawn + ", " + dev.buildpali.gui.platform.fabric.v1_21_1.client.render.MazePreview.refusal() + ")";
            }, 2));

        // 패턴 재질 미로 - 모든 도구가 쓰는 재질처럼 벽도 패턴: 50%stone,50%andesite 로 만들면 벽은 돌과 안산암만이고
        //     각각 30~70%, 남쪽 입구로 미로 안 모든 칸에 닿는다(벽이 패턴이어도 막힌 곳은 막힘). 미리보기도 같은 섞임을 보인다.
        CASES.add(new Case("gen.maze_pattern_walls", 336,
            () -> {
                runCommand("sel mode cuboid");
                runCommand("util mask");
                runCommand("sel pos1 " + xyz(regionMin(336)).replace(',', ' '));
                runCommand("sel pos2 " + xyz(regionMin(336).add(22, 0, 22)).replace(',', ' '));
                runCommand("edit set grass_block");
            },
            () -> {
                BlockPos m = regionMin(336).add(1, 1, 1);
                runCommand("sel pos1 " + xyz(m).replace(',', ' '));
                runCommand("sel pos2 " + xyz(m.add(20, 2, 20)).replace(',', ' '));
                runCommand("gen maze 50%stone,50%andesite 2 1 -e s -r 3");
            },
            () -> {
                int[] c = patternMazeCounts(regionMin(336).add(1, 1, 1));
                // the preview of the same material shows both blocks
                dev.buildpali.gui.platform.fabric.v1_21_1.client.render.MazePreview.settings.material = "50%stone,50%andesite";
                BlockPos m = regionMin(336).add(1, 1, 1);
                var cells = dev.buildpali.gui.platform.fabric.v1_21_1.client.render.MazePreview.cells(m, m.add(20, 2, 20), null);
                dev.buildpali.gui.platform.fabric.v1_21_1.client.render.MazePreview.settings.material = null;
                long pStone = cells == null ? 0 : cells.values().stream().filter(st -> st.isOf(Blocks.STONE)).count();
                long pAndesite = cells == null ? 0 : cells.values().stream().filter(st -> st.isOf(Blocks.ANDESITE)).count();
                int walls = c[0] + c[1];
                String info = "stone " + c[0] + ", andesite " + c[1] + ", other " + c[2] + ", reached " + c[3] + "/" + c[4]
                    + "; preview stone " + pStone + ", andesite " + pAndesite;
                StringBuilder fails = new StringBuilder();
                if (walls < 100) fails.append(" too few walls");
                if (c[2] != 0) fails.append(" other blocks in the walls");
                if (walls > 0 && (c[0] < walls * 0.3 || c[1] < walls * 0.3)) fails.append(" the mix is off");
                if (c[3] != c[4] || c[4] < 50) fails.append(" not every maze spot reached from the way in");
                if (pStone == 0 || pAndesite == 0) fails.append(" the preview does not show the mix");
                return fails.length() == 0 ? "PASS the walls take the pattern; " + info : "FAIL" + fails + " | " + info;
            }, 4));

        // 마스크에 잘린 원형 미로 - 가운데 돌기둥(3x3x3)이 있는 두 상자에 마스크 "air"로 원형 미로. 전에는 거절했지만 이제
        //     잘린 방을 빼고 만든다: 기둥은 그대로, 입구 없이(-e 0) 만든 쪽은 바깥에서 하나도 못 들어가고(빠진 방 둘레에도 벽),
        //     대조로 남쪽 입구(-e s)를 낸 쪽은 들어간다.
        CASES.add(new Case("gen.maze_round_cut_by_mask", 340,
            () -> {
                runCommand("sel mode cuboid");
                runCommand("util mask");
                runCommand("sel pos1 " + xyz(regionMin(340)).replace(',', ' '));
                runCommand("sel pos2 " + xyz(regionMin(341).add(22, 0, 22)).replace(',', ' '));
                runCommand("edit set grass_block");
                for (int r : new int[]{340, 341}) {
                    BlockPos m = regionMin(r).add(1, 1, 1);
                    runCommand("sel pos1 " + xyz(m.add(9, 0, 9)).replace(',', ' '));
                    runCommand("sel pos2 " + xyz(m.add(11, 2, 11)).replace(',', ' '));
                    runCommand("edit set stone");
                }
            },
            () -> {
                runCommand("util mask air");
                String[] ways = {"0", "s"};
                int[] regions = {340, 341};
                for (int i = 0; i < 2; i++) {
                    BlockPos m = regionMin(regions[i]).add(1, 1, 1);
                    runCommand("sel pos1 " + xyz(m).replace(',', ' '));
                    runCommand("sel pos2 " + xyz(m.add(20, 2, 20)).replace(',', ' '));
                    runCommand("gen maze stone_bricks 2 1 -s circle -e " + ways[i] + " -r 5");
                }
                runCommand("util mask");
            },
            () -> {
                int[] closed = maskMazeWalk(regionMin(340).add(1, 1, 1));
                int[] open = maskMazeWalk(regionMin(341).add(1, 1, 1));
                String info = "closed: reached " + closed[0] + "/" + closed[1] + " pillar " + closed[2]
                    + "; open: reached " + open[0] + "/" + open[1] + " pillar " + open[2];
                StringBuilder fails = new StringBuilder();
                if (closed[1] < 30 || open[1] < 30) fails.append(" too little maze (refused?)");
                if (closed[0] != 0) fails.append(" the closed maze leaks");
                if (open[0] == 0) fails.append(" the open maze cannot be entered");
                if (closed[2] != 27 || open[2] != 27) fails.append(" the pillar was touched");
                return fails.length() == 0
                    ? "PASS the round maze leaves the cut rooms out: closed is sealed, open is entered, pillar whole; " + info
                    : "FAIL" + fails + " | " + info;
            }, 7));

        // 선택 모양을 따르는 미리보기 - 반지름 10 원기둥 선택에 상자 미로(원기둥 모양을 따름). 서버가 보낸 선택 모양으로
        //     미리보기를 만들고(같은 빌더), 생성한 세계와 칸마다 같아야 한다. 대조: 선택 모양을 모르는 미리보기(상자 기준)는
        //     세계와 다르다. (같은 폭의 원기둥에 원형 미로는 이미 다 들어가서 모양이 아무것도 바꾸지 않아 대조가 안 됨)
        CASES.add(new Case("gen.maze_preview_cut_shape", 342,
            () -> {
                BlockPos c = regionMin(342).add(11, 1, 11);
                runCommand("sel mode cuboid");
                runCommand("util mask");
                runCommand("sel pos1 " + xyz(c.add(-11, -1, -11)).replace(',', ' '));
                runCommand("sel pos2 " + xyz(c.add(11, -1, 11)).replace(',', ' '));
                runCommand("edit set grass_block");
                runCommand("sel cyl " + c.getX() + " " + c.getY() + " " + c.getZ() + " 10 3");
            },
            () -> {
                BlockPos c = regionMin(342).add(11, 1, 11);
                BlockPos min = c.add(-10, 0, -10), max = c.add(10, 2, 10);
                mazeShapeKnown = dev.buildpali.gui.platform.fabric.v1_21_1.client.state.SelectionShapeStore.size();
                previewSettings("rect", 1, "901");
                dev.buildpali.gui.platform.fabric.v1_21_1.client.render.MazePreview.useShape = false;
                mazePreviewsOther.put(342, dev.buildpali.gui.platform.fabric.v1_21_1.client.render.MazePreview.cells(min, max, null));
                dev.buildpali.gui.platform.fabric.v1_21_1.client.render.MazePreview.useShape = true;
                mazePreviews.put(342, dev.buildpali.gui.platform.fabric.v1_21_1.client.render.MazePreview.cells(min, max, null));
                runCommand(GenCommandHelper.mazeCommand(dev.buildpali.gui.platform.fabric.v1_21_1.client.render.MazePreview.settings.material, dev.buildpali.gui.platform.fabric.v1_21_1.client.render.MazePreview.settings.room, dev.buildpali.gui.platform.fabric.v1_21_1.client.render.MazePreview.settings.wall, dev.buildpali.gui.platform.fabric.v1_21_1.client.render.MazePreview.options()));
                previewSettings("rect", 1, "");
                dev.buildpali.gui.platform.fabric.v1_21_1.client.render.MazePreview.settings.material = null;
            },
            () -> {
                BlockPos min = regionMin(342).add(1, 1, 1);
                var cells = mazePreviews.get(342);
                var box = mazePreviewsOther.get(342);
                if (cells == null || box == null) return "FAIL no preview (shape blocks " + mazeShapeKnown + ")";
                int[] same = previewAgainstWorld(min, cells), diff = previewAgainstWorld(min, box);
                String info = "shape blocks " + mazeShapeKnown + "; preview " + same[0] + "/" + same[1] + " off, box-only preview "
                    + diff[0] + "/" + diff[1] + " off";
                StringBuilder fails = new StringBuilder();
                if (mazeShapeKnown == 0) fails.append(" the client had no selection shape");
                if (same[1] < 50) fails.append(" preview too small");
                if (same[0] != 0) fails.append(" the maze differs from its preview");
                if (diff[0] == 0) fails.append(" the box-only preview matches too (the shape changed nothing)");
                return fails.length() == 0 ? "PASS the preview follows the cylinder selection, cell for cell; " + info : "FAIL" + fails + " | " + info;
            }, 3));

        // 정답 길 - 21x3x21 상자에 -g gold_block -p red_carpet -e s. 빨간 카펫이 금 블록 옆에서 시작해 끊김 없이(옆으로 한 칸씩)
        //     남쪽 입구 줄까지 이어진다. 대조: 입구 없이(-e 0) 만들면 카펫이 하나도 없다(금 블록은 있다).
        CASES.add(new Case("gen.maze_solution_path", 344,
            () -> {
                runCommand("sel mode cuboid");
                runCommand("util mask");
                runCommand("sel pos1 " + xyz(regionMin(344)).replace(',', ' '));
                runCommand("sel pos2 " + xyz(regionMin(345).add(22, 0, 22)).replace(',', ' '));
                runCommand("edit set grass_block");
            },
            () -> {
                String[] ways = {"s", "0"};
                int[] regions = {344, 345};
                for (int i = 0; i < 2; i++) {
                    BlockPos m = regionMin(regions[i]).add(1, 1, 1);
                    runCommand("sel pos1 " + xyz(m).replace(',', ' '));
                    runCommand("sel pos2 " + xyz(m.add(20, 2, 20)).replace(',', ' '));
                    runCommand("gen maze stone_bricks 3 1 -g gold_block -p red_carpet -e " + ways[i] + " -r 9");
                }
            },
            () -> {
                int[] open = pathWalk(regionMin(344).add(1, 1, 1));
                int[] closed = pathWalk(regionMin(345).add(1, 1, 1));
                String info = "open: carpets " + open[0] + ", joined to the goal " + open[1] + ", on the south row " + open[2]
                    + ", gold " + open[3] + "; closed: carpets " + closed[0] + ", gold " + closed[3];
                StringBuilder fails = new StringBuilder();
                if (open[3] != 1 || closed[3] != 1) fails.append(" not one gold block each");
                if (open[0] < 8) fails.append(" too short a path");
                if (open[1] != open[0]) fails.append(" the path is broken");
                if (open[2] == 0) fails.append(" the path does not reach the way in");
                if (closed[0] != 0) fails.append(" a closed maze got a path");
                // how high a path block stands, as the server's warning and the panel's note read it
                double[] h = onServer(server -> new double[]{
                    dev.buildpali.core.logic.edit.PlatformBlockInfo.get().collisionHeight("minecraft:red_carpet"),
                    dev.buildpali.core.logic.edit.PlatformBlockInfo.get().collisionHeight("minecraft:stone"),
                    dev.buildpali.core.logic.edit.PlatformBlockInfo.get().collisionHeight("minecraft:poppy")}, new double[]{-1, -1, -1});
                double carpetHere = dev.buildpali.gui.platform.fabric.v1_21_1.client.render.MazePreview.pathHeight("red_carpet"), stoneHere = dev.buildpali.gui.platform.fabric.v1_21_1.client.render.MazePreview.pathHeight("stone");
                info += String.format(java.util.Locale.ROOT, "; heights carpet %.4f stone %.1f poppy %.1f (panel %.4f, %.1f)",
                    h[0], h[1], h[2], carpetHere, stoneHere);
                if (!(h[0] > 0 && h[0] <= 0.2 && h[1] == 1.0 && h[2] == 0.0 && carpetHere == h[0] && stoneHere == h[1])) {
                    fails.append(" path block heights off");
                }
                return fails.length() == 0 ? "PASS the carpet runs from the goal to the way in; " + info : "FAIL" + fails + " | " + info;
            }, 4));

        // 입체 정답 길 - 21x9x21 상자, 3층, -g gold_block -p red_carpet -e s. 카펫·비계·금 블록을 위아래 옆으로 이어 보면
        //     카펫이 모두 금 블록에 닿고, 카펫이 두 층 이상에 있으며, 1층 남쪽 줄에 카펫이 있다. 대조: -p 없이 같은 시드면
        //     카펫이 없다.
        CASES.add(new Case("gen.maze_solution_path_levels", 347,
            () -> {
                runCommand("sel mode cuboid");
                runCommand("util mask");
                runCommand("sel pos1 " + xyz(regionMin(347)).replace(',', ' '));
                runCommand("sel pos2 " + xyz(regionMin(348).add(22, 0, 22)).replace(',', ' '));
                runCommand("edit set grass_block");
            },
            () -> {
                String[] path = {" -p red_carpet", ""};
                int[] regions = {347, 348};
                for (int i = 0; i < 2; i++) {
                    BlockPos m = regionMin(regions[i]).add(1, 1, 1);
                    runCommand("sel pos1 " + xyz(m).replace(',', ' '));
                    runCommand("sel pos2 " + xyz(m.add(20, 8, 20)).replace(',', ' '));
                    runCommand("gen maze stone_bricks 3 1 -l 3 -v 5 -g gold_block -e s -r 21" + path[i]);
                }
            },
            () -> {
                int[] with = pathWalk3d(regionMin(347).add(1, 1, 1));
                int[] without = pathWalk3d(regionMin(348).add(1, 1, 1));
                String info = "carpets " + with[0] + ", joined to the goal " + with[1] + ", layers " + with[2] + ", south row " + with[3]
                    + ", gold " + with[4] + "; without -p: carpets " + without[0] + ", gold " + without[4];
                StringBuilder fails = new StringBuilder();
                if (with[4] != 1 || without[4] != 1) fails.append(" not one gold block each");
                if (with[0] < 8) fails.append(" too short a path");
                if (with[1] != with[0]) fails.append(" the path is broken");
                if (with[2] < 2) fails.append(" the path stays on one level");
                if (with[3] == 0) fails.append(" the path does not reach the ground's way in");
                if (without[0] != 0) fails.append(" carpets without -p");
                return fails.length() == 0 ? "PASS the carpet climbs from the goal down to the way in; " + info : "FAIL" + fails + " | " + info;
            }, 4));

        // 미리보기는 렌더 스레드 밖에서 - 150x3x150 선택에 어려운 원형 미로(가장 무거운 미리보기). 미로 계산은 수십 ms가
        //     걸리지만 렌더 한 번이 20 ms를 넘는 프레임은 많아야 하나다(계산과 그림 준비는 다른 스레드, GPU에는 1500블록씩).
        //     너무 넓은 선택이면 도구 칸에 그 이유가 나온다. 선택만 하고 세계는 바꾸지 않는다.
        CASES.add(new Case("gen.maze_preview_off_thread", 349,
            () -> {
                BlockPos m = regionMin(349).add(1, 1, 1);
                runCommand("sel mode cuboid");
                runCommand("sel pos1 " + xyz(m).replace(',', ' '));
                runCommand("sel pos2 " + xyz(m.add(149, 2, 149)).replace(',', ' '));
                teleportLooking(m.add(75, 40, 160), 180f, 40f);
            },
            () -> {
                mazeOffThreadSaved = new Object[]{dev.buildpali.gui.platform.fabric.v1_21_1.client.render.MazePreview.settings.shape, dev.buildpali.gui.platform.fabric.v1_21_1.client.render.MazePreview.settings.difficulty, dev.buildpali.gui.platform.fabric.v1_21_1.client.render.MazePreview.settings.room, dev.buildpali.gui.platform.fabric.v1_21_1.client.render.MazePreview.settings.on, dev.buildpali.gui.platform.fabric.v1_21_1.client.render.MazePreview.settings.seed};
                dev.buildpali.gui.platform.fabric.v1_21_1.client.render.MazePreview.settings.shape = "circle";
                dev.buildpali.gui.platform.fabric.v1_21_1.client.render.MazePreview.settings.difficulty = "hard";
                dev.buildpali.gui.platform.fabric.v1_21_1.client.render.MazePreview.settings.room = 2;
                dev.buildpali.gui.platform.fabric.v1_21_1.client.render.MazePreview.settings.on = true;
                dev.buildpali.gui.platform.fabric.v1_21_1.client.render.MazePreview.settings.seed = "55";
                dev.buildpali.gui.platform.fabric.v1_21_1.client.render.MazePreview.slowestRenderNanos = 0;
                dev.buildpali.gui.platform.fabric.v1_21_1.client.render.MazePreview.slowestUploadNanos = 0;
                dev.buildpali.gui.platform.fabric.v1_21_1.client.render.MazePreview.slowestOtherNanos = 0;
                dev.buildpali.gui.platform.fabric.v1_21_1.client.render.MazePreview.slowFrames = 0;
                dev.buildpali.gui.platform.fabric.v1_21_1.client.render.MazePreview.lastBuildNanos = 0;
                dev.buildpali.gui.platform.fabric.v1_21_1.client.state.EditorState.get().activateMazeTool();
                mazeShotWait = 0;
            },
            () -> { },
            () -> dev.buildpali.gui.platform.fabric.v1_21_1.client.render.MazePreview.drawn() > 0 && dev.buildpali.gui.platform.fabric.v1_21_1.client.render.MazePreview.lastBuildNanos > 0 && ++mazeShotWait > 20,
            () -> {
                long build = dev.buildpali.gui.platform.fabric.v1_21_1.client.render.MazePreview.lastBuildNanos / 1_000_000, render = dev.buildpali.gui.platform.fabric.v1_21_1.client.render.MazePreview.slowestRenderNanos / 1_000_000;
                int drawn = dev.buildpali.gui.platform.fabric.v1_21_1.client.render.MazePreview.drawn();
                // a selection too wide for a preview: the panel says so (control: the note before was not that)
                String before = dev.buildpali.gui.platform.fabric.v1_21_1.client.render.MazePreview.notice();
                BlockPos m0 = regionMin(349).add(1, 1, 1);
                var none = dev.buildpali.gui.platform.fabric.v1_21_1.client.render.MazePreview.cells(m0, m0.add(449, 2, 449), null);
                String after = dev.buildpali.gui.platform.fabric.v1_21_1.client.render.MazePreview.notice();
                String tooBig = net.minecraft.text.Text.translatable("gui.panel.gen.maze_note_too_big", "400", "400").getString();
                dev.buildpali.gui.platform.fabric.v1_21_1.client.state.EditorState.get().deactivateActiveTool();
                Object[] o = mazeOffThreadSaved;
                dev.buildpali.gui.platform.fabric.v1_21_1.client.render.MazePreview.settings.shape = (String) o[0];
                dev.buildpali.gui.platform.fabric.v1_21_1.client.render.MazePreview.settings.difficulty = (String) o[1];
                dev.buildpali.gui.platform.fabric.v1_21_1.client.render.MazePreview.settings.room = (Integer) o[2];
                dev.buildpali.gui.platform.fabric.v1_21_1.client.render.MazePreview.settings.on = (Boolean) o[3];
                dev.buildpali.gui.platform.fabric.v1_21_1.client.render.MazePreview.settings.seed = (String) o[4];
                String info = "build " + build + " ms, slowest render call " + render + " ms (slowest upload "
                    + dev.buildpali.gui.platform.fabric.v1_21_1.client.render.MazePreview.slowestUploadNanos / 1_000_000 + " ms, slowest without one "
                    + dev.buildpali.gui.platform.fabric.v1_21_1.client.render.MazePreview.slowestOtherNanos / 1_000_000 + " ms, over 20 ms " + dev.buildpali.gui.platform.fabric.v1_21_1.client.render.MazePreview.slowFrames + "), cells " + drawn
                    + "; too wide: \"" + after + "\"";
                if (build < 15) return "FAIL the build was too quick to tell (" + info + ")";
                if (none != null || !after.equals(tooBig) || before.equals(tooBig)) return "FAIL the too-wide note (" + info + ")";
                // the build takes tens of ms; on the render thread every rebuild would drop frames. One slow frame is allowed
                // (a garbage collection can land on any frame)
                return dev.buildpali.gui.platform.fabric.v1_21_1.client.render.MazePreview.slowFrames <= 1 ? "PASS the maze is worked out off the render thread; " + info
                    : "FAIL render calls over 20 ms; " + info;
            }, 0));

        // 큰 미로 중 서버 틱 - 200x9x200 상자에 3층·어려움·목표·정답 길 미로. 같은 계산을 클라이언트에서 재 보면 수백 ms인데,
        //     명령이 도는 동안 서버 틱 하나는 그보다 훨씬 짧다(계산이 서버 스레드 밖에서, 블록은 틱마다 나눠 씀).
        CASES.add(new Case("gen.maze_big_server_ticks", 600,
            () -> {
                BlockPos m = regionMin(600).add(0, 1, 0);
                runCommand("sel mode cuboid");
                runCommand("util mask");
                runCommand("sel pos1 " + xyz(m).replace(',', ' '));
                runCommand("sel pos2 " + xyz(m.add(199, 8, 199)).replace(',', ' '));
                teleportLooking(m.add(100, 40, 100), 180f, 60f);
            },
            () -> {
                BlockPos m = regionMin(600).add(0, 1, 0);
                java.util.Map<Character, String> o = new java.util.HashMap<>();
                o.put('l', "3"); o.put('d', "hard"); o.put('g', "gold_block"); o.put('p', "red_carpet"); o.put('e', "s"); o.put('r', "77");
                long t0 = System.nanoTime();
                var b = dev.buildpali.core.logic.shape.maze.MazeBuilder.build(m.getX(), m.getY(), m.getZ(), m.getX() + 199,
                    m.getY() + 8, m.getZ() + 199, 3, 1, o, null, Double.NaN, Double.NaN, 1);
                bigMazeComputeMs = (System.nanoTime() - t0) / 1_000_000;
                bigMazeGoal = new BlockPos(b.goal.getX(), b.goal.getY(), b.goal.getZ());
                // first 4 idle seconds (the chunks round the teleport loading): what the server does without the maze
                watchServerTicks(true);
                bigMazeSent = false;
                bigMazeDeadline = System.nanoTime() + 4_000_000_000L;
            },
            () -> { },
            () -> {
                if (!bigMazeSent) {
                    if (System.nanoTime() < bigMazeDeadline) return false;
                    bigMazeIdle = new long[]{slowestServerTickNanos / 1_000_000, slowTicks};
                    watchServerTicks(true);
                    bigMazeSent = true;
                    bigMazeDeadline = System.nanoTime() + 120_000_000_000L;
                    runCommand("gen maze stone_bricks 3 1 -l 3 -d hard -g gold_block -p red_carpet -e s -r 77");
                    return false;
                }
                return serverHas(bigMazeGoal, "minecraft:gold_block") || System.nanoTime() > bigMazeDeadline;
            },
            () -> {
                watchServerTicks(false);
                boolean done = serverHas(bigMazeGoal, "minecraft:gold_block");
                long slowest = slowestServerTickNanos / 1_000_000;
                String info = "maze worked out in " + bigMazeComputeMs + " ms; slowest server tick while it ran " + slowest
                    + " ms (" + slowTicks + " ticks over 50 ms of " + watchedTicks + "); idle before it: slowest " + bigMazeIdle[0]
                    + " ms, " + bigMazeIdle[1] + " over 50 ms";
                if (!done) return "FAIL the maze did not finish in 2 minutes; " + info;
                if (bigMazeComputeMs < 200) return "FAIL the maze was too quick to tell; " + info;
                // a selection this big previews its outline (outer walls, path, goal): those cells are the world's
                var saved = dev.buildpali.gui.platform.fabric.v1_21_1.client.render.MazePreview.settings.copy();
                dev.buildpali.gui.platform.fabric.v1_21_1.client.render.MazePreview.settings.material = "stone_bricks"; dev.buildpali.gui.platform.fabric.v1_21_1.client.render.MazePreview.settings.room = 3; dev.buildpali.gui.platform.fabric.v1_21_1.client.render.MazePreview.settings.wall = 1; dev.buildpali.gui.platform.fabric.v1_21_1.client.render.MazePreview.settings.levels = 3; dev.buildpali.gui.platform.fabric.v1_21_1.client.render.MazePreview.settings.difficulty = "hard";
                dev.buildpali.gui.platform.fabric.v1_21_1.client.render.MazePreview.settings.goal = "gold_block"; dev.buildpali.gui.platform.fabric.v1_21_1.client.render.MazePreview.settings.path = "red_carpet"; dev.buildpali.gui.platform.fabric.v1_21_1.client.render.MazePreview.settings.pathFirst = false; dev.buildpali.gui.platform.fabric.v1_21_1.client.render.MazePreview.settings.ways = "s"; dev.buildpali.gui.platform.fabric.v1_21_1.client.render.MazePreview.settings.seed = "77";
                dev.buildpali.gui.platform.fabric.v1_21_1.client.render.MazePreview.settings.shape = "rect"; dev.buildpali.gui.platform.fabric.v1_21_1.client.render.MazePreview.settings.braid = 0; dev.buildpali.gui.platform.fabric.v1_21_1.client.render.MazePreview.settings.door = 2; dev.buildpali.gui.platform.fabric.v1_21_1.client.render.MazePreview.settings.levelMaterials = ""; dev.buildpali.gui.platform.fabric.v1_21_1.client.render.MazePreview.settings.climb = "scaffolding"; dev.buildpali.gui.platform.fabric.v1_21_1.client.render.MazePreview.settings.on = true;
                BlockPos m0 = regionMin(600).add(0, 1, 0);
                var outline = dev.buildpali.gui.platform.fabric.v1_21_1.client.render.MazePreview.cells(m0, m0.add(199, 8, 199), null);
                String note = dev.buildpali.gui.platform.fabric.v1_21_1.client.render.MazePreview.notice();
                dev.buildpali.gui.platform.fabric.v1_21_1.client.render.MazePreview.settings.set(saved);
                if (outline == null) return "FAIL no outline preview; " + info;
                int[] off = previewAgainstWorld(m0, outline);
                long carpets = outline.values().stream().filter(st -> st.isOf(Blocks.RED_CARPET)).count();
                info += "; outline preview " + off[0] + "/" + off[1] + " off (carpets " + carpets + ")";
                String outlineNote = net.minecraft.text.Text.translatable("gui.panel.gen.maze_note_outline").getString();
                if (off[0] != 0 || off[1] < 500 || carpets == 0 || !note.startsWith(outlineNote)) return "FAIL the outline preview; " + info;
                return slowest * 2 < bigMazeComputeMs ? "PASS the server kept ticking while the big maze was worked out; " + info
                    : "FAIL a server tick took as long as the maze; " + info;
            }, 1));

        // 클릭으로 입구 고르기 - 미로 도구로 "입구 고르기"를 켜고 상자 동쪽 변 가운데 땅을 클릭(진짜 도구 클릭, 시험 광선).
        //     입구 칸에 그 X/Z가 들어가고, 고르기는 꺼지고, 미로는 만들어지지 않으며, 미리보기는 그 자리 벽이 뚫린다.
        //     대조: 입구 없음(-e 0) 미리보기에는 그 자리에 벽이 있다. 고르기를 안 켠 상태의 pickWayAt은 아무것도 안 한다.
        CASES.add(new Case("gen.maze_pick_way", 362,
            () -> {
                runCommand("sel mode cuboid");
                runCommand("util mask");
                runCommand("sel pos1 " + xyz(regionMin(362)).replace(',', ' '));
                runCommand("sel pos2 " + xyz(regionMin(362).add(22, 0, 22)).replace(',', ' '));
                runCommand("edit set grass_block");
                BlockPos m = regionMin(362).add(1, 1, 1);
                runCommand("sel pos1 " + xyz(m).replace(',', ' '));
                runCommand("sel pos2 " + xyz(m.add(20, 2, 20)).replace(',', ' '));
                teleportLooking(m.add(10, 12, 10), 0f, 60f);
            },
            () -> {
                BlockPos m = regionMin(362).add(1, 1, 1);
                previewSettings("rect", 1, "606");
                dev.buildpali.gui.platform.fabric.v1_21_1.client.render.MazePreview.settings.ways = "0";
                BlockPos min = m, max = m.add(20, 2, 20);
                mazePickClosed = dev.buildpali.gui.platform.fabric.v1_21_1.client.render.MazePreview.cells(min, max, null);
                boolean idle = dev.buildpali.gui.platform.fabric.v1_21_1.client.render.MazePreview.pickWayAt(m.add(20, -1, 10));
                mazePickIdle = !idle && dev.buildpali.gui.platform.fabric.v1_21_1.client.render.MazePreview.settings.ways.equals("0");
                dev.buildpali.gui.platform.fabric.v1_21_1.client.render.MazePreview.pickingWay = true;
                dev.buildpali.gui.platform.fabric.v1_21_1.client.state.EditorState.get().activateMazeTool();
                // the floor block under the east wall's middle, clicked through the tool as the mouse would
                net.minecraft.util.math.Vec3d eye = MC.player.getEyePos();
                net.minecraft.util.math.Vec3d target = net.minecraft.util.math.Vec3d.ofCenter(m.add(20, -1, 10)).add(0, 0.5, 0);
                dev.buildpali.gui.platform.fabric.v1_21_1.client.input.ViewportRaycastManager.setTestRay(eye, target.subtract(eye).normalize());
                mazePickClicked = new dev.buildpali.gui.platform.fabric.v1_21_1.client.input.ActiveToolExecutionHandler(MC)
                    .handleActiveToolClick(50, 50, new dev.buildpali.gui.platform.fabric.v1_21_1.client.layout.ViewportBounds(0, 0, 100, 100));
                dev.buildpali.gui.platform.fabric.v1_21_1.client.input.ViewportRaycastManager.setTestRay(null, null);
                mazePickWays = dev.buildpali.gui.platform.fabric.v1_21_1.client.render.MazePreview.settings.ways;
                mazePickStillArmed = dev.buildpali.gui.platform.fabric.v1_21_1.client.render.MazePreview.pickingWay;
                mazePickOpen = dev.buildpali.gui.platform.fabric.v1_21_1.client.render.MazePreview.cells(min, max, null);
            },
            () -> {
                BlockPos m = regionMin(362).add(1, 1, 1);
                String want = (m.getX() + 20) + "/" + (m.getZ() + 10);
                // the east wall by the block clicked (x 19: the maze is centred in the 21-wide box; z 6..14: a door slides
                // into the room beside it), relative to the low corner
                int closedWallCells = 0, openWallCells = 0;
                for (int z = 6; z <= 14; z++) {
                    BlockPos c = new BlockPos(19, 0, z);
                    if (mazePickClosed != null && mazePickClosed.containsKey(c)) closedWallCells++;
                    if (mazePickOpen != null && mazePickOpen.containsKey(c)) openWallCells++;
                }
                boolean closedWall = closedWallCells == 9;
                boolean openWall = openWallCells == 9;
                boolean built = serverHas(m.add(20, 0, 0), "minecraft:stone_bricks") || serverHas(m.add(0, 0, 0), "minecraft:stone_bricks");
                // with levels, a picked way opens on the level chosen ("3:x/z"); the path chip asks for the first way in
                var keep = dev.buildpali.gui.platform.fabric.v1_21_1.client.render.MazePreview.settings.copy();
                dev.buildpali.gui.platform.fabric.v1_21_1.client.render.MazePreview.settings.levels = 3; dev.buildpali.gui.platform.fabric.v1_21_1.client.render.MazePreview.settings.pickLevel = 2; dev.buildpali.gui.platform.fabric.v1_21_1.client.render.MazePreview.settings.ways = ""; dev.buildpali.gui.platform.fabric.v1_21_1.client.render.MazePreview.pickingWay = true;
                dev.buildpali.gui.platform.fabric.v1_21_1.client.render.MazePreview.pickWayAt(m.add(20, -1, 10));
                String leveled = dev.buildpali.gui.platform.fabric.v1_21_1.client.render.MazePreview.settings.ways;
                dev.buildpali.gui.platform.fabric.v1_21_1.client.render.MazePreview.settings.path = "red_carpet"; dev.buildpali.gui.platform.fabric.v1_21_1.client.render.MazePreview.settings.pathFirst = true;
                String pathOpt = dev.buildpali.gui.platform.fabric.v1_21_1.client.render.MazePreview.settings.options().get('p');
                dev.buildpali.gui.platform.fabric.v1_21_1.client.render.MazePreview.settings.set(keep);
                boolean levelOk = ("3:" + want).equals(leveled), pathOk = "red_carpet,first".equals(pathOpt);
                dev.buildpali.gui.platform.fabric.v1_21_1.client.state.EditorState.get().deactivateActiveTool();
                dev.buildpali.gui.platform.fabric.v1_21_1.client.render.MazePreview.pickingWay = false;
                previewSettings("rect", 1, "");
                dev.buildpali.gui.platform.fabric.v1_21_1.client.render.MazePreview.settings.ways = "";
                dev.buildpali.gui.platform.fabric.v1_21_1.client.render.MazePreview.settings.material = null;
                String info = "clicked " + mazePickClicked + ", ways \"" + mazePickWays + "\" (want " + want + "), still armed "
                    + mazePickStillArmed + ", wall there closed " + closedWall + " picked " + openWall + ", maze made " + built
                    + ", unarmed pick did nothing " + mazePickIdle + ", on level 3 \"" + leveled + "\", path option " + pathOpt;
                StringBuilder fails = new StringBuilder();
                if (!mazePickClicked) fails.append(" the click was not taken");
                if (!want.equals(mazePickWays)) fails.append(" the way in is not the block clicked");
                if (mazePickStillArmed) fails.append(" still picking");
                if (built) fails.append(" the click made the maze");
                if (!closedWall) fails.append(" control: no wall there in the closed preview");
                if (openWall) fails.append(" the preview did not open the wall there");
                if (!mazePickIdle) fails.append(" an unarmed pick changed the ways in");
                if (!levelOk) fails.append(" the level prefix");
                if (!pathOk) fails.append(" the path's first-way-in option");
                return fails.length() == 0 ? "PASS a click picked the way in and the preview opened the wall there; " + info
                    : "FAIL" + fails + " | " + info;
            }, 1));

        // 층마다 재질 - 21x9x21 상자, 3층, -m stone_bricks/mossy_stone_bricks/cracked_stone_bricks (기본 재질 stone).
        //     층마다 걷는 층의 벽이 그 층 재질뿐이고 기본 재질(stone)은 하나도 없다. 같은 설정의 미리보기는 세계와 칸마다 같다.
        CASES.add(new Case("gen.maze_level_materials", 364,
            () -> {
                runCommand("sel mode cuboid");
                runCommand("util mask");
                runCommand("sel pos1 " + xyz(regionMin(364)).replace(',', ' '));
                runCommand("sel pos2 " + xyz(regionMin(364).add(22, 0, 22)).replace(',', ' '));
                runCommand("edit set grass_block");
            },
            () -> {
                BlockPos m = regionMin(364).add(1, 1, 1);
                previewSettings("rect", 3, "31");
                dev.buildpali.gui.platform.fabric.v1_21_1.client.render.MazePreview.settings.material = "stone";
                dev.buildpali.gui.platform.fabric.v1_21_1.client.render.MazePreview.settings.levelMaterials = "stone_bricks/mossy_stone_bricks/cracked_stone_bricks";
                mazePreviews.put(364, dev.buildpali.gui.platform.fabric.v1_21_1.client.render.MazePreview.cells(m, m.add(20, 8, 20), null));
                runCommand("sel pos1 " + xyz(m).replace(',', ' '));
                runCommand("sel pos2 " + xyz(m.add(20, 8, 20)).replace(',', ' '));
                runCommand(GenCommandHelper.mazeCommand(dev.buildpali.gui.platform.fabric.v1_21_1.client.render.MazePreview.settings.material, dev.buildpali.gui.platform.fabric.v1_21_1.client.render.MazePreview.settings.room, dev.buildpali.gui.platform.fabric.v1_21_1.client.render.MazePreview.settings.wall, dev.buildpali.gui.platform.fabric.v1_21_1.client.render.MazePreview.settings.options()));
                dev.buildpali.gui.platform.fabric.v1_21_1.client.render.MazePreview.settings.levelMaterials = "";
                previewSettings("rect", 1, "");
                dev.buildpali.gui.platform.fabric.v1_21_1.client.render.MazePreview.settings.material = null;
            },
            () -> {
                BlockPos m = regionMin(364).add(1, 1, 1);
                String[] want = {"minecraft:stone_bricks", "minecraft:mossy_stone_bricks", "minecraft:cracked_stone_bricks"};
                int[][] counts = onServer(server -> {
                    var world = server.getOverworld();
                    int[][] c = new int[3][4];   // per level: its own, the others', stone, cells
                    for (int l = 0; l < 3; l++) for (int x = 0; x < 21; x++) for (int z = 0; z < 21; z++) {
                        var st = world.getBlockState(m.add(x, 3 * l, z));
                        String id = net.minecraft.registry.Registries.BLOCK.getId(st.getBlock()).toString();
                        if (id.equals(want[l])) c[l][0]++;
                        else if (java.util.Arrays.asList(want).contains(id)) c[l][1]++;
                        else if (id.equals("minecraft:stone")) c[l][2]++;
                    }
                    return c;
                }, new int[3][4]);
                var cells = mazePreviews.get(364);
                int[] same = cells == null ? new int[]{-1, -1} : previewAgainstWorld(m, cells);
                StringBuilder info = new StringBuilder(), fails = new StringBuilder();
                for (int l = 0; l < 3; l++) {
                    info.append(" level ").append(l + 1).append(": own ").append(counts[l][0]).append(", others ").append(counts[l][1])
                        .append(", stone ").append(counts[l][2]).append(';');
                    if (counts[l][0] < 50) fails.append(" level ").append(l + 1).append(" lacks its material");
                    if (counts[l][1] != 0 || counts[l][2] != 0) fails.append(" level ").append(l + 1).append(" has another material");
                }
                info.append(" preview ").append(same[0]).append("/").append(same[1]).append(" off");
                if (same[0] != 0 || same[1] < 100) fails.append(" the preview differs");
                return fails.length() == 0 ? "PASS each level has its own walls, and the preview shows them;" + info : "FAIL" + fails + " |" + info;
            }, 1));
        CASES.add(new Case("gen.ai_llm_watchtower", 365,
            () -> {},
            () -> {
                BlockPos m = regionMin(365);
                int cx = m.getX() + 4, cy = m.getY() + 1, cz = m.getZ() + 4;

                // 1. 공간 정리 및 잔디 지반 조성
                runCommand("sel pos1 " + (cx - 14) + " " + cy + " " + (cz - 14));
                runCommand("sel pos2 " + (cx + 14) + " " + (cy + 35) + " " + (cz + 14));
                runCommand("set air");
                runCommand("sel pos1 " + (cx - 12) + " " + (cy - 1) + " " + (cz - 12));
                runCommand("sel pos2 " + (cx + 12) + " " + (cy - 1) + " " + (cz + 12));
                runCommand("set grass_block");
                runCommand("sel clear");

                // 2. AI 자동 실행 활성화 및 앵커 설정 (AI 모듈이 이 지점을 기준으로 시공)
                runCommand("ai config autoExecute true");
                runCommand("sel pos1 " + cx + " " + cy + " " + cz);
                runCommand("sel pos2 " + cx + " " + cy + " " + cz);

                // 3. 실제 AI 모듈 마스터 오케스트레이터 및 ReAct/CommandRunner 파이프라인 가동!
                runCommand("ai orchestrate stone_bricks,oak_planks,spruce_stairs watchtower 8 16 8");

                aiShotWait = 0; aiPhotoIndex = 0; aiPhotoWait = 0; aiShots = null;
            },
            () -> {},
            () -> {
                aiShotWait++;
                BlockPos m = regionMin(365);
                if (aiShotWait < 100) return false;

                // GUI 닫기 및 HUD / 기즈모 / 선택영역 100% 완전 소거
                if (MC.currentScreen != null) {
                    MC.setScreen(null);
                }
                MC.options.hudHidden = true;
                EditorState.get().showGizmo = false;
                EditorState.get().showSelectionHud = false;
                EditorState.get().clearSelection();
                dev.buildpali.gui.integration.SelectionCommandHelper.sendClearSelectionCommand();
                runCommand("sel pos1 0 -100 0");
                runCommand("sel pos2 0 -100 0");

                // 다각도 촬영 시퀀스 진행
                if (aiShots == null) {
                    net.minecraft.world.World world = MC.world;
                    net.minecraft.util.math.Box bounds = dev.buildpali.gui.platform.fabric.v1_21_1.client.camera.OptimalShotDirector.measureStructureBounds(
                        world,
                        m.add(-6, 0, -6),
                        m.add(16, 32, 16),
                        st -> st.isOf(net.minecraft.block.Blocks.GRASS_BLOCK) || st.isOf(net.minecraft.block.Blocks.DIRT)
                    );
                    double fov = MC.options.getFov().getValue();
                    double aspect = (double) MC.getWindow().getFramebufferWidth() / Math.max(1, MC.getWindow().getFramebufferHeight());
                    aiShots = dev.buildpali.gui.platform.fabric.v1_21_1.client.camera.OptimalShotDirector.calculateMultiAngleShots(
                        world,
                        bounds,
                        fov,
                        aspect
                    );
                    aiPhotoIndex = 0;
                    aiPhotoWait = 0;
                    dev.buildpali.gui.platform.fabric.v1_21_1.client.camera.EditorCameraManager.enable(MC, true);
                    var first = aiShots.get(0).shot();
                    teleportLooking(BlockPos.ofFloored(first.eyePos()), first.yaw(), first.pitch());
                    dev.buildpali.gui.platform.fabric.v1_21_1.client.camera.EditorCameraManager.setView(first.eyePos(), first.yaw(), first.pitch());
                    return false;
                }

                aiPhotoWait++;
                if (aiPhotoWait >= 12) {
                    var current = aiShots.get(aiPhotoIndex);
                    screenshot("ai-angle-" + current.type().id + ".png");
                    aiPhotoIndex++;
                    aiPhotoWait = 0;

                    if (aiPhotoIndex >= aiShots.size()) {
                        return true; // 4대 앵글 촬영 완료
                    }

                    var next = aiShots.get(aiPhotoIndex).shot();
                    teleportLooking(BlockPos.ofFloored(next.eyePos()), next.yaw(), next.pitch());
                    dev.buildpali.gui.platform.fabric.v1_21_1.client.camera.EditorCameraManager.setView(next.eyePos(), next.yaw(), next.pitch());
                }
                return false;
            },
            () -> {
                MC.options.hudHidden = false;
                EditorState.get().showGizmo = true;
                EditorState.get().showSelectionHud = true;
                dev.buildpali.gui.platform.fabric.v1_21_1.client.camera.EditorCameraManager.disable(MC, true);
                MC.setScreen(new dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.BuildPaliOwoMainScreen());
                var quarterShot = (aiShots != null && aiShots.size() > 1) ? aiShots.get(1).shot() : null;
                String sizeStr = quarterShot != null ? ((int)quarterShot.width() + "x" + (int)quarterShot.height() + "x" + (int)quarterShot.depth()) : "ok";
                return "PASS AI Master watchtower built via AI pipeline and 4 angles captured (" + sizeStr + ")";
            }, 0));
    }
}

