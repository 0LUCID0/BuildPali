package dev.buildpali.gui.platform.fabric.v1_21_1.client.render;

import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.core.logic.shape.maze.MazeBuilder;
import dev.buildpali.gui.integration.CommandContextHelper;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.EditorState;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.registry.Registries;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * The maze panel's settings and their preview. The panel edits these, the Generate button sends exactly
 * {@link #options()}, and the preview builds the maze from the same options with the same builder the server uses
 * ({@link MazeBuilder}), so with the seed fixed (turning the preview on fixes one) the preview is the maze that the
 * button makes. It knows the selection's shape (a cylinder, polygon, ...: the server sends its blocks), not the masks.
 *
 * <p>The preview draws each level's walls on its walking layer, the scaffolding or ladders where the ways up are,
 * and the goal block.</p>
 */
public final class MazePreview {

    /** The walls' pattern when set (tests); null: the material every tool shares. */
    public static String material = null;
    public static int room = 3;
    public static int wall = 1;
    public static String algo = "dfs";
    public static String shape = "rect";
    public static String ways = "";
    public static int levels = 1;
    public static int up = 2;
    /** Share of dead ends opened into loops, percent. */
    public static int braid = 0;
    /** A block for the room farthest from the way in; blank for none. */
    public static String goal = "";
    /** A block laid along the way from the goal room out (the solution); blank for none. */
    public static String path = "";
    /** scaffolding or ladder. */
    public static String climb = "scaffolding";
    /** easy, normal, hard, or blank: fills in what is left as it was. */
    public static String difficulty = "";
    public static int door = 2;
    public static String seed = "";
    /** Whether the preview is drawn while the maze tool is in hand. */
    public static boolean on = true;
    /** Whether the seed was picked here (not typed): then each maze made is followed by a new one in the preview. */
    private static boolean seedPicked = false;

    /** A selection with a bigger footprint than this is not previewed. */
    static final long MAX_AREA = 160L * 160L;
    /** Rebuilds no more often than this while things change. */
    private static final long MIN_REBUILD_NANOS = 150_000_000L;

    private static final GhostMesh MESH = GhostMesh.blocks();
    private static Object key;
    private static BlockPos keyMin;
    private static long lastBuild;
    /**
     * The maze is worked out on this thread, not the render thread (a hard round maze takes ~55 ms at the largest
     * previewed size: a frame held that long each time a slider moves); the mesh is built from its cells on the render
     * thread when they are ready, and the last preview stays drawn meanwhile.
     */
    private static final java.util.concurrent.ExecutorService BUILDER = java.util.concurrent.Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "buildpali-maze-preview");
        t.setDaemon(true);
        return t;
    });
    /** Whether a build is under way (one at a time: settings changed meanwhile are picked up when it ends). */
    private static volatile boolean building;
    /** A finished build waiting for the render thread: its key, low corner and the mesh's vertices. */
    private static volatile Object[] ready;
    /** What the last build drew (cells), or why it did not: -1 none yet, -2 refused, -3 too big. */
    private static volatile int drawn = -1;
    private static volatile String refusal = null;
    /** What the last build changed from the settings, for the panel; "" for nothing. */
    private static volatile String notice = "";

    private MazePreview() {}

    /** The walls' pattern: {@link #material} when set, else the material every tool shares. */
    public static String material() {
        return material != null ? material : dev.buildpali.gui.platform.fabric.v1_21_1.client.state.CurrentMaterial.get();
    }

    /** The command's options from the settings, in the order the command line puts them. */
    public static Map<Character, String> options() {
        Map<Character, String> o = new LinkedHashMap<>();
        o.put('a', algo.equals("backtracker") ? "dfs" : algo);
        if (!shape.equals("rect")) o.put('s', shape);
        String w = ways == null ? "" : ways.trim().toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9,./-]", "");
        if (!w.isEmpty()) o.put('e', w);
        if (levels > 1) {
            o.put('l', String.valueOf(levels));
            o.put('v', String.valueOf(up));
        }
        if (door > 0) o.put('w', String.valueOf(door));
        boolean preset = difficulty != null && !difficulty.isEmpty();
        if (preset) {
            // the difficulty chooses these: leave them out
            o.remove('a');
            o.remove('v');
        } else if (braid > 0) {
            o.put('b', String.valueOf(braid));
        }
        String g = goal == null ? "" : goal.trim().toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9_:]", "");
        if (!g.isEmpty()) o.put('g', g);
        String pa = path == null ? "" : path.trim().toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9_:]", "");
        if (!pa.isEmpty()) o.put('p', pa);
        if (levels > 1 && climb.equals("ladder")) o.put('c', "ladder");
        if (preset) o.put('d', difficulty);
        String r = seed == null ? "" : seed.trim();
        if (r.matches("-?\\d{1,18}")) o.put('r', r);
        return o;
    }

    /** Fixes a seed when there is none, so the preview and the maze made after it are the same. */
    public static void fixSeed() {
        if (seed == null || !seed.trim().matches("-?\\d{1,18}")) {
            seed = String.valueOf(java.util.concurrent.ThreadLocalRandom.current().nextLong(1, 1_000_000_000L));
            seedPicked = true;
        }
    }

    /** The seed was typed in: keep it after a maze is made. */
    public static void seedTyped() {
        seedPicked = false;
    }

    /**
     * Makes the maze the preview shows (the maze tool's click and its Generate button), then - when the seed was picked
     * here, not typed - picks the next one, so the preview moves on to a new maze.
     */
    public static void generate() {
        fixSeed();
        dev.buildpali.gui.integration.GenCommandHelper.sendGenMazeCommand(material(), room, wall, options());
        if (seedPicked) {
            seed = "";
            fixSeed();
        }
    }

    /** The cells to draw, relative to the selection's low corner; null with {@link #drawn} saying why. */
    public static Map<BlockPos, BlockState> cells(BlockPos min, BlockPos max, BlockPos toward) {
        return cells(min, max, toward, options(), material(), room, wall, region());
    }

    /** {@link #cells} from settings read beforehand (a build on another thread must not see them change halfway). */
    static Map<BlockPos, BlockState> cells(BlockPos min, BlockPos max, BlockPos toward, Map<Character, String> options,
                                           String material, int room, int wall, java.util.function.Predicate<BlockPos3i> region) {
        if ((long) (max.getX() - min.getX() + 1) * (max.getZ() - min.getZ() + 1) > MAX_AREA) {
            drawn = -3;
            refusal = null;
            return null;
        }
        MazeBuilder.Built b = MazeBuilder.build(min.getX(), min.getY(), min.getZ(), max.getX(), max.getY(), max.getZ(),
            Math.max(1, room), Math.max(1, wall), options, region,
            toward == null ? Double.NaN : toward.getX() + 0.5, toward == null ? Double.NaN : toward.getZ() + 0.5, 0L);
        if (b.refused()) {
            drawn = -2;
            refusal = b.refusal;
            notice = net.minecraft.text.Text.translatable("gui.panel.gen.maze_note_refused").getString();
            return null;
        }
        notice = noticeOf(b);
        java.util.Set<Integer> walkLayers = new java.util.HashSet<>();
        for (BlockPos3i f : b.floors) walkLayers.add(f.getY());
        // the walls in the material's pattern, block by block (a mix shows as a mix)
        dev.buildpali.api.edit.pattern.Pattern pattern = pattern(material);
        Map<String, BlockState> states = new HashMap<>();
        BlockState scaffold = Blocks.SCAFFOLDING.getDefaultState(), fallback = Blocks.STONE.getDefaultState();
        Map<BlockPos, BlockState> out = new HashMap<>();
        for (BlockPos3i p : b.walls) {
            if (!walkLayers.contains(p.getY())) continue;
            BlockState st = fallback;
            if (pattern != null) {
                dev.buildpali.api.world.Block blk = pattern.apply(null, p, null);
                if (blk != null) st = states.computeIfAbsent(blk.getId() + blk.getProperties(), k -> state(blk.getId()));
            }
            out.put(new BlockPos(p.getX() - min.getX(), p.getY() - min.getY(), p.getZ() - min.getZ()), st);
        }
        for (BlockPos3i p : b.climbs) out.put(new BlockPos(p.getX() - min.getX(), p.getY() - min.getY(), p.getZ() - min.getZ()), scaffold);
        BlockState ladder = Blocks.LADDER.getDefaultState().with(net.minecraft.block.LadderBlock.FACING, net.minecraft.util.math.Direction.EAST);
        for (BlockPos3i p : b.ladders) out.put(new BlockPos(p.getX() - min.getX(), p.getY() - min.getY(), p.getZ() - min.getZ()), ladder);
        if (!b.path.isEmpty()) {
            BlockState mark = state(b.pathBlock);
            for (BlockPos3i p : b.path) out.put(new BlockPos(p.getX() - min.getX(), p.getY() - min.getY(), p.getZ() - min.getZ()), mark);
        }
        if (b.goal != null) {
            out.put(new BlockPos(b.goal.getX() - min.getX(), b.goal.getY() - min.getY(), b.goal.getZ() - min.getZ()), state(b.goalBlock));
        }
        drawn = out.size();
        refusal = null;
        return out;
    }

    /** Whether the preview follows the selection's shape (the harness turns it off for its box-only control). */
    public static boolean useShape = true;

    /** Where the maze may build as the client knows it: the selection's blocks when it is not a plain box, else null. */
    static java.util.function.Predicate<BlockPos3i> region() {
        if (!useShape) return null;
        java.util.Set<Long> shape = dev.buildpali.gui.platform.fabric.v1_21_1.client.state.SelectionShapeStore.blocks();
        if (shape.isEmpty()) return null;
        return p -> shape.contains(BlockPos.asLong(p.getX(), p.getY(), p.getZ()));
    }

    /** What a build changed from the settings, in the panel's words. */
    static String noticeOf(MazeBuilder.Built b) {
        StringBuilder out = new StringBuilder();
        if (b.fellBackFrom != null) {
            out.append(net.minecraft.text.Text.translatable("gui.panel.gen.maze_note_fallback", b.fellBackFrom, b.algorithm).getString());
        }
        if (b.scaffoldingForLadders) {
            if (out.length() > 0) out.append(' ');
            out.append(net.minecraft.text.Text.translatable("gui.panel.gen.maze_note_scaffolding").getString());
        }
        if (b.fitted && !b.shape.equals("selection")) {
            if (out.length() > 0) out.append(' ');
            out.append(net.minecraft.text.Text.translatable("gui.panel.gen.maze_note_cut", String.valueOf(b.roomCount)).getString());
        }
        if (b.pathBlock != null && b.path.isEmpty()) {
            if (out.length() > 0) out.append(' ');
            out.append(net.minecraft.text.Text.translatable("gui.panel.gen.maze_note_no_path").getString());
        }
        return out.toString();
    }

    /** What the last preview changed from the settings ("" for nothing, or no preview). */
    public static String notice() {
        return on ? notice : "";
    }

    /** The material as a pattern ("60%stone,40%andesite"), or null when it does not read as one. */
    static dev.buildpali.api.edit.pattern.Pattern pattern(String text) {
        try {
            return dev.buildpali.core.logic.edit.pattern.PatternParser.parse(text,
                name -> dev.buildpali.api.world.impl.SimpleBlock.of(name.contains(":") ? name : "minecraft:" + name));
        } catch (RuntimeException e) {
            return null;
        }
    }

    /** The block a material names (states in [...] dropped), stone when it names none. */
    static BlockState state(String name) {
        String id = name == null ? "" : name.trim().toLowerCase(Locale.ROOT);
        int at = id.indexOf('[');
        if (at >= 0) id = id.substring(0, at);
        Identifier ident = Identifier.tryParse(id.contains(":") ? id : "minecraft:" + id);
        if (ident == null || !Registries.BLOCK.containsId(ident)) return Blocks.STONE.getDefaultState();
        return Registries.BLOCK.get(ident).getDefaultState();
    }

    /** The longest a {@link #render} call took, and the last maze build (ns): the harness's check that one is not the other. */
    public static volatile long slowestRenderNanos, lastBuildNanos;

    /** Draws the preview when it is on and there is a selection. */
    static void render(MatrixStack matrices, Vec3d cam, EditorState f) {
        long t0 = System.nanoTime();
        renderNow(matrices, cam, f);
        slowestRenderNanos = Math.max(slowestRenderNanos, System.nanoTime() - t0);
    }

    private static void renderNow(MatrixStack matrices, Vec3d cam, EditorState f) {
        if (!on || !"maze".equals(f.activeTool) || f.selectionPos1 == null || f.selectionPos2 == null) return;
        BlockPos min = new BlockPos(Math.min(f.selectionPos1.getX(), f.selectionPos2.getX()),
            Math.min(f.selectionPos1.getY(), f.selectionPos2.getY()), Math.min(f.selectionPos1.getZ(), f.selectionPos2.getZ()));
        BlockPos max = new BlockPos(Math.max(f.selectionPos1.getX(), f.selectionPos2.getX()),
            Math.max(f.selectionPos1.getY(), f.selectionPos2.getY()), Math.max(f.selectionPos1.getZ(), f.selectionPos2.getZ()));
        BlockPos toward = shape.equals("half") || shape.equals("quarter") ? CommandContextHelper.getCrosshairTarget() : null;
        // the selection's shape by identity: a new shape from the server is a new set
        Object k = List.of(min, max, String.valueOf(toward), material(), room, wall, new java.util.TreeMap<>(options()).toString(),
            System.identityHashCode(dev.buildpali.gui.platform.fabric.v1_21_1.client.state.SelectionShapeStore.blocks()));
        // a finished build: its mesh, here on the render thread
        Object[] done = ready;
        if (done != null) {
            ready = null;
            key = done[0];
            keyMin = (BlockPos) done[1];
            MESH.upload(key, (GhostMesh.Prepared) done[2]);
        }
        if (!k.equals(key) && !building && (key == null || System.nanoTime() - lastBuild > MIN_REBUILD_NANOS)) {
            // the settings as they are now, then the maze on the builder thread
            Map<Character, String> opts = options();
            String mat = material();
            int r = room, w = wall;
            java.util.function.Predicate<BlockPos3i> reg = region();
            building = true;
            lastBuild = System.nanoTime();
            BUILDER.execute(() -> {
                try {
                    Map<BlockPos, BlockState> cells;
                    long b0 = System.nanoTime();
                    try {
                        cells = cells(min, max, toward, opts, mat, r, w, reg);
                        lastBuildNanos = System.nanoTime() - b0;
                    } catch (RuntimeException e) {
                        cells = null;
                        drawn = -2;
                        refusal = e.toString();
                    }
                    // the vertices here too: the models of a few thousand blocks took ~140 ms of a frame
                    ready = new Object[]{k, min, GhostMesh.prepareBlocks(cells == null ? Map.of() : cells, PreviewPalette.A_BLOCK)};
                } finally {
                    building = false;
                }
            });
        }
        if (key != null && keyMin != null && MESH.builtFor(key)) MESH.draw(matrices, cam, keyMin);
    }

    /** Cells the last preview drew; -1 none yet, -2 the options were refused ({@link #refusal()}), -3 too big. */
    public static int drawn() {
        return drawn;
    }

    /** The message key the builder refused the options with, or null. */
    public static String refusal() {
        return refusal;
    }
}
