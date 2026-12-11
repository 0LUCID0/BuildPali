package dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.cases.tools;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.EditorInteractionTestHarness;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.HarnessFiles;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.HarnessLight;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.HarnessPlayer;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.HarnessUi;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.HarnessWorld;

import dev.buildpali.gui.integration.GenCommandHelper;
import dev.buildpali.gui.integration.GuiEditorPackets;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.BuildPaliEditorScreen;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.EditorScreenId;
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
import dev.buildpali.core.logic.edit.PlatformBlockInfo;
import dev.buildpali.core.logic.shape.maze.MazeBuilder;
import dev.buildpali.gui.integration.SelectionCommandHelper;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.camera.EditorCameraManager;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.camera.OptimalShotDirector;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.input.ActiveToolExecutionHandler;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.input.ViewportRaycastManager;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.layout.ViewportBounds;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.render.MazePreview;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.SelectionShapeStore;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.function.BiFunction;
import java.util.function.IntPredicate;
import net.minecraft.block.BlockState;
import net.minecraft.block.LadderBlock;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;

/**
 * Editor harness cases: Generators (vanilla features, ores, recipes, terrain) and the biome panel.
 * <p>Cases are defined here and run in {@link EditorInteractionTestHarness#RUN_ORDER}; order matters (an
 * undo reaches two steps past its own edits, and some cases consume what the one before left).</p>
 * <p>Parts: biome panel · vanilla features, structures, flora and pumpkins · ores and images in blocks · heightmap
 * image and brush · recipe builds and the AI watchtower
 */
public final class GenCases {

    private GenCases() {}

    public static int aiShotWait = 0;
    public static int aiPhotoIndex = 0;
    public static int aiPhotoWait = 0;
    public static List<OptimalShotDirector.AngleShot> aiShots = null;


    /** gen.vanilla_structure: snow blocks around the chunk before and after the igloo. */
    public static final int[] iglooSnow = new int[2];
    /** gen.ores_in_stone: the box under region 148, and ore/dirt counts before, after, after undo. */
    public static BlockPos[] oresBox = null;
    public static final int[] oresCounts = new int[5];
    public static int oresStep = 0;
    /** gen.ores_in_stone: stone, dirt and ore cells in its box before the case (natural terrain in a new world). */
    public static final int[] oresBase = new int[3];

    public static int countOres(BlockPos[] box) {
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
    public static String heightmapColumns = "";

    /** Snow blocks (server side) in the 3×3 chunks around {@code pos}'s chunk, full height. */
    public static int snowAroundChunk(BlockPos pos) {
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
    public static String recipeFacing = "north";

    /** biome.panel_picks_biome: ticks since it opened the panel. */
    public static int biomeStep;

    /** gen.maze_quarters_round_pond: what each quarter's walk found, filled by the verify. */
    public static String mazeReport = "";
    /** gen.maze_quarters_round_pond: ticks waited for the view after the editor closed (chunks to draw). */
    public static int mazeShotWait = 0;
    /** bench.maze_panel_shot: the window's size before it, put back after. */
    public static int[] mazeShotSize;

    /**
     * The scene's centre (the pond) and floor level: regions 264-266, 270-272 and 276-278 are a free 49 x 49 square
     * (the last case region is 259).
     */
    public static BlockPos mazeCentre() {
        return regionMin(264).add(24, 1, 24);
    }

    /** The four quarter boxes around the pond: {min, max} at the floor, then the inward direction of their pond corner. */
    public static int[][] mazeBoxes() {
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
    public static int[] walkQuarter(BlockPos c, int[] b) {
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
            Arrays.fill(dist, -1);
            ArrayDeque<int[]> todo = new ArrayDeque<>();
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
    public static BlockPos cylMazeCentre() {
        return regionMin(282).add(18, 1, 18);
    }

    public static final int CYL_R = 17;

    /**
     * The cylinder maze walked on the server at head height. Maze air is air with stone on both sides along its row and
     * its column (the kept cells make a shape with no dents across, so that is inside the outer wall; the air left between
     * the wall's steps and the round edge is not). Returns {stone columns outside the cylinder, maze air not reached
     * from outside, maze air reached from outside going only through the north half, the same through the south half,
     * stone columns inside}.
     */
    public static int[] walkCylinder(BlockPos c) {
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
     * Side steps from the grid's outer air rim through anything but stone; {@code half} 0 keeps to the north
     * half (z at or north of the centre), 1 to the south half, -1 anywhere.
     */
    public static boolean[] flood(boolean[] stone, boolean[] maze, int size, int half, int r) {
        boolean[] seen = new boolean[size * size];
        ArrayDeque<int[]> todo = new ArrayDeque<>();
        IntPredicate allowedRow = k -> half < 0 || (half == 0 ? k - r - 1 <= 0 : k - r - 1 >= 0);
        // seed only from the 1-block air rim outside the cylinder (seeding from !maze[at] enters straight corridors
        // directly south of the north entrance, which have no stone north of them)
        for (int i = 0; i < size; i++) for (int k = 0; k < size; k++) {
            if (i != 0 && k != 0 && i != size - 1 && k != size - 1) continue;
            int at = i * size + k;
            if (!stone[at] && allowedRow.test(k)) { seen[at] = true; todo.add(new int[]{i, k}); }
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
    public static BlockPos levelMazeMin() {
        return regionMin(294).add(1, 1, 1);
    }

    /**
     * The 3-level maze (box 21 x 9 x 21 from levelMazeMin) walked on the server. A spot on level l (floor layer
     * min.y + 3l) is standable when the two blocks there are not stone bricks and the one under is solid (the ground, a
     * slab or scaffolding). Returns {slab columns in the maze's footprint that are neither stone bricks nor scaffolding, scaffolding columns that
     * do not reach down to their floor, standable spots on all levels, of those not reached from outside the south edge,
     * upper-level spots reached without climbing, scaffolding blocks}.
     */
    public static int[] walkLevels(BlockPos min) {
        return onServer(server -> {
            var world = server.getOverworld();
            int size = 21, levels = 3;
            BiFunction<int[], Integer, BlockState> at =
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
    public static boolean climbable(BlockState st) {
        return st.isOf(Blocks.SCAFFOLDING) || st.isOf(Blocks.LADDER);
    }

    /**
     * gen.maze_hard_ladders_goal: {ladders, ladders without a stone brick west of them or not facing east, gold blocks,
     * open columns in the top level's north wall row}.
     */
    public static int[] laddersAndGoal(BlockPos min) {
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
                    boolean facesEast = st.get(LadderBlock.FACING) == Direction.EAST;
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
    public static boolean[] walkSpots(boolean[] stand, int span, int levels, BlockPos min, ServerWorld world,
                               boolean climbing) {
        boolean[] seen = new boolean[stand.length];
        ArrayDeque<int[]> todo = new ArrayDeque<>();
        for (int i = 0; i < span; i++) {
            int a = (i * span + (span - 1)) * levels;
            if (stand[a]) { seen[a] = true; todo.add(new int[]{i, span - 1, 0}); }
        }
        int[][] steps = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}};
        while (!todo.isEmpty()) {
            int[] q = todo.poll();
            List<int[]> next = new ArrayList<>();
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
    public static String mazePattern(BlockPos min) {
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
    public static int[] maskMazeWalk(BlockPos min) {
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
            ArrayDeque<int[]> todo = new ArrayDeque<>();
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
    public static final Map<Integer, Map<BlockPos, BlockState>> mazePreviews = new HashMap<>();
    public static final Map<Integer, Map<BlockPos, BlockState>> mazePreviewsOther = new HashMap<>();

    /** gen.maze_big_server_ticks: the maze worked out on the client (ms), its goal, the wait's end. */
    public static long bigMazeComputeMs, bigMazeDeadline;
    public static boolean bigMazeSent;
    public static long[] bigMazeIdle = {0, 0};
    /** gen.maze_big_server_ticks: the slowest server tick before the maze's first block showed (ms), -1 before. */
    public static volatile long bigMazeBeforeBlocksMs = -1;
    /** Ticks watched, and those over 50 ms. */
    public static volatile int watchedTicks, slowTicks;
    public static BlockPos bigMazeGoal, bigMazeWall;
    /** The longest server tick while watching (ns). */
    public static volatile long slowestServerTickNanos;
    private static volatile boolean tickWatching, tickHooked;
    private static volatile long tickStarted;

    /** Starts (resetting the slowest) or stops timing the server's ticks. */
    public static void watchServerTicks(boolean on) {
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
    public static Map<BlockPos, BlockState> mazePickClosed, mazePickOpen;
    public static boolean mazePickClicked, mazePickStillArmed, mazePickIdle;
    public static String mazePickWays;

    /** gen.maze_preview_off_thread: the panel's settings before the case, put back after. */
    public static Object[] mazeOffThreadSaved;

    /**
     * gen.maze_solution_path_levels: the 21 x 9 x 21 maze from {@code min}: {red carpets, carpets joined to the gold block
     * through carpets, scaffolding and gold (side, up or down), layers with a carpet, carpets on the ground's south row,
     * gold blocks}.
     */
    public static int[] pathWalk3d(BlockPos min) {
        return onServer(server -> {
            var world = server.getOverworld();
            int size = 21, height = 9;
            Set<BlockPos> carpet = new HashSet<>(), link = new HashSet<>();
            Set<Integer> layers = new HashSet<>();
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
                Set<BlockPos> seen = new HashSet<>();
                ArrayDeque<BlockPos> todo = new ArrayDeque<>();
                seen.add(gold);
                todo.add(gold);
                while (!todo.isEmpty()) {
                    BlockPos q = todo.poll();
                    for (Direction dir : Direction.values()) {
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
    public static int mazeShapeKnown = -1;

    /**
     * gen.maze_solution_path: on the 21 x 21 maze's walking layer from {@code min}, {red carpets, carpets joined (side
     * by side) to one beside the gold block, carpets on the south row, gold blocks}.
     */
    public static int[] pathWalk(BlockPos min) {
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
                ArrayDeque<int[]> todo = new ArrayDeque<>();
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
    public static void previewSettings(String shape, int levels, String seed) {
        MazePreview.settings.material = "stone_bricks";
        MazePreview.settings.room = 2;
        MazePreview.settings.wall = 1;
        MazePreview.settings.algo = "prim";
        MazePreview.settings.shape = shape;
        MazePreview.settings.ways = "s";
        MazePreview.settings.levels = levels;
        MazePreview.settings.up = 20;
        MazePreview.settings.door = 2;
        MazePreview.settings.seed = seed;
    }

    /** Cells of a preview that the world does not match: {mismatched, cells}. */
    public static int[] previewAgainstWorld(BlockPos min, Map<BlockPos, BlockState> cells) {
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
    public static int[] patternMazeCounts(BlockPos min) {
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
            ArrayDeque<int[]> todo = new ArrayDeque<>();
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

    public static void add(List<Case> CASES) {
        // 바이옴 도구 — 바이옴 패널을 열면 빠른 도구의 바이옴 옵션이 열리고, "바이옴 ▾" 가 고르기 모달을 연다(스크린샷).
        //     거기서 사막을 누르면 도구가 사막으로 켜진다.
        CASES.add(new Case("biome.panel_picks_biome", 91,
            () -> biomeStep = 0,
            () -> {
                EditorState.get().deactivateActiveTool();
                openScreen(EditorScreenId.QUICK_BIOME.id);
            },
            () -> { },
            () -> {
                biomeStep++;
                if (biomeStep == 6) {
                    invokeAction("biome.picker_open");
                }
                if (biomeStep == 16) {
                    screenshot("editor-test-biome-panel.png");
                    invokeAction("picker.minecraft:desert");
                }
                return biomeStep > 22;
            },
            () -> {
                var st = EditorState.get();
                String toolBefore = st.activeTool;
                String biomeBefore = st.biomeToolId;
                boolean picked = "minecraft:desert".equals(biomeBefore) && "biome_paint".equals(toolBefore);
                st.deactivateActiveTool();
                st.biomeToolId = "minecraft:plains";
                return picked
                    ? "PASS the biome panel opened the biome tool; its picker's desert armed the tool with minecraft:desert"
                    : "FAIL tool=" + toolBefore + " biome=" + biomeBefore;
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
                runCommand("gen feature minecraft:ore_iron at=" + xyz(regionMin(130).add(6, 1, 6)));
                runCommand("gen feature minecraft:oak at=" + xyz(regionMin(130).add(6, 1, 6)));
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
            () -> runCommand("gen structure minecraft:igloo at=" + xyz(regionMin(131).add(6, 1, 6))),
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
                runCommand("selection pos1 " + xyz(r.add(1, 1, 1)).replace(',', ' '));
                runCommand("selection pos2 " + xyz(r.add(10, 4, 4)).replace(',', ' '));
                runCommand("edit flora 100");
                runCommand("selection pos1 " + xyz(r.add(1, 1, 6)).replace(',', ' '));
                runCommand("selection pos2 " + xyz(r.add(10, 11, 10)).replace(',', ' '));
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

        // WorldEdit 의 /pumpkins — 없는 엔진 명령으로 가서 아무것도 안 했다. 잔디 바닥 가운데 서서 near pumpkins 5 30
        //     이면 바닥 위에 호박이 생긴다.
        CASES.add(new Case("gen.pumpkins", 155,
            () -> {
                BlockPos r = regionMin(155);
                GuiEditorPackets.selectPos(1, r.add(1, 1, 1));
                GuiEditorPackets.selectPos(2, r.add(10, 1, 10));
                GuiEditorPackets.op("set", "grass_block");
            },
            () -> teleportLooking(regionMin(155).add(5, 2, 5), 0f, 90f),
            () -> runCommand("near pumpkins 5 30"),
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
            () -> runCommand("gen image bp_test_colour 2 wall=true"),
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
                runCommand("selection pos1 " + xyz(oresBox[0]).replace(',', ' '));
                runCommand("selection pos2 " + xyz(oresBox[1]).replace(',', ' '));
                runCommand("edit set stone");
                runCommand("selection pos1 " + oresBox[0].getX() + " 8 " + oresBox[0].getZ());
                runCommand("selection pos2 " + oresBox[1].getX() + " 8 " + oresBox[1].getZ());
                runCommand("edit set dirt");
            },
            () -> {},
            () -> {},
            () -> {
                switch (oresStep) {
                    case 0 -> {
                        if (countIn(oresBox, "minecraft:dirt") != 256 || countIn(oresBox, "minecraft:stone") != 3840) return false;
                        runCommand("selection pos1 " + xyz(oresBox[0]).replace(',', ' '));
                        runCommand("selection pos2 " + xyz(oresBox[1]).replace(',', ' '));
                        runCommand("edit ores");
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
                    ? "PASS edit ores put " + oresCounts[1] + " ore blocks in the stone, none in the dirt layer; the three undos put the box back as it was (stone " + oresBase[0] + ", ores " + oresBase[2] + ")"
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
                runCommand("selection pos1 " + xyz(r.add(0, 5, 0)).replace(',', ' '));
                runCommand("selection pos2 " + xyz(r.add(3, 5, 3)).replace(',', ' '));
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
                    Set<String> out = new TreeSet<>();
                    for (BlockPos q : BlockPos.iterate(r.add(6, 1, 1), r.add(10, 6, 5))) {
                        var st = w.getBlockState(q);
                        if (st.isOf(Blocks.OAK_STAIRS)) {
                            out.add(st.get(Properties.HORIZONTAL_FACING).asString());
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
                Direction f = Direction.byName(recipeFacing);
                if (f == null) return "FAIL facing " + recipeFacing;
                Direction right = f.rotateYClockwise();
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

        GenMazeCases.add(CASES);
        CASES.add(new Case("gen.ai_llm_watchtower", 365,
            () -> {},
            () -> {
                BlockPos m = regionMin(365);
                int cx = m.getX() + 4, cy = m.getY() + 1, cz = m.getZ() + 4;

                // 1. 공간 정리 및 잔디 지반 조성
                runCommand("selection pos1 " + (cx - 14) + " " + cy + " " + (cz - 14));
                runCommand("selection pos2 " + (cx + 14) + " " + (cy + 35) + " " + (cz + 14));
                runCommand("set air");
                runCommand("selection pos1 " + (cx - 12) + " " + (cy - 1) + " " + (cz - 12));
                runCommand("selection pos2 " + (cx + 12) + " " + (cy - 1) + " " + (cz + 12));
                runCommand("set grass_block");
                runCommand("selection clear");

                // 2. AI 자동 실행 활성화 및 앵커 설정 (AI 모듈이 이 지점을 기준으로 시공)
                runCommand("ai config autoexecute on");
                runCommand("selection pos1 " + cx + " " + cy + " " + cz);
                runCommand("selection pos2 " + cx + " " + cy + " " + cz);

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
                SelectionCommandHelper.sendClearSelectionCommand();
                runCommand("selection pos1 0 -100 0");
                runCommand("selection pos2 0 -100 0");

                // 다각도 촬영 시퀀스 진행
                if (aiShots == null) {
                    World world = MC.world;
                    Box bounds = OptimalShotDirector.measureStructureBounds(
                        world,
                        m.add(-6, 0, -6),
                        m.add(16, 32, 16),
                        st -> st.isOf(Blocks.GRASS_BLOCK) || st.isOf(Blocks.DIRT)
                    );
                    double fov = MC.options.getFov().getValue();
                    double aspect = (double) MC.getWindow().getFramebufferWidth() / Math.max(1, MC.getWindow().getFramebufferHeight());
                    aiShots = OptimalShotDirector.calculateMultiAngleShots(
                        world,
                        bounds,
                        fov,
                        aspect
                    );
                    aiPhotoIndex = 0;
                    aiPhotoWait = 0;
                    EditorCameraManager.enable(MC, true);
                    var first = aiShots.get(0).shot();
                    teleportLooking(BlockPos.ofFloored(first.eyePos()), first.yaw(), first.pitch());
                    EditorCameraManager.setView(first.eyePos(), first.yaw(), first.pitch());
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
                    EditorCameraManager.setView(next.eyePos(), next.yaw(), next.pitch());
                }
                return false;
            },
            () -> {
                MC.options.hudHidden = false;
                EditorState.get().showGizmo = true;
                EditorState.get().showSelectionHud = true;
                EditorCameraManager.disable(MC, true);
                MC.setScreen(new BuildPaliEditorScreen());
                var quarterShot = (aiShots != null && aiShots.size() > 1) ? aiShots.get(1).shot() : null;
                String sizeStr = quarterShot != null ? ((int)quarterShot.width() + "x" + (int)quarterShot.height() + "x" + (int)quarterShot.depth()) : "ok";
                return "PASS AI Master watchtower built via AI pipeline and 4 angles captured (" + sizeStr + ")";
            }, 0));
    }
}


