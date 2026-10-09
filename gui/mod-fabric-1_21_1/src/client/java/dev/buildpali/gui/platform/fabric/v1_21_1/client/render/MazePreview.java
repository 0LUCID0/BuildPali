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
 * button makes - for a box selection with no mask, which is all the client knows of.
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

    /** A selection with a bigger footprint than this is not previewed (the build is done on the render thread). */
    static final long MAX_AREA = 160L * 160L;
    /** Rebuilds no more often than this while things change. */
    private static final long MIN_REBUILD_NANOS = 150_000_000L;

    private static final GhostMesh MESH = GhostMesh.blocks();
    private static Object key;
    private static BlockPos keyMin;
    private static long lastBuild;
    /** What the last build drew (cells), or why it did not: -1 none yet, -2 refused, -3 too big. */
    private static volatile int drawn = -1;
    private static volatile String refusal = null;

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
        if ((long) (max.getX() - min.getX() + 1) * (max.getZ() - min.getZ() + 1) > MAX_AREA) {
            drawn = -3;
            refusal = null;
            return null;
        }
        MazeBuilder.Built b = MazeBuilder.build(min.getX(), min.getY(), min.getZ(), max.getX(), max.getY(), max.getZ(),
            Math.max(1, room), Math.max(1, wall), options(), null,
            toward == null ? Double.NaN : toward.getX() + 0.5, toward == null ? Double.NaN : toward.getZ() + 0.5, 0L);
        if (b.refused()) {
            drawn = -2;
            refusal = b.refusal;
            return null;
        }
        java.util.Set<Integer> walkLayers = new java.util.HashSet<>();
        for (BlockPos3i f : b.floors) walkLayers.add(f.getY());
        // the walls in the material's pattern, block by block (a mix shows as a mix)
        dev.buildpali.api.edit.pattern.Pattern pattern = pattern(material());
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
        if (b.goal != null) {
            out.put(new BlockPos(b.goal.getX() - min.getX(), b.goal.getY() - min.getY(), b.goal.getZ() - min.getZ()), state(b.goalBlock));
        }
        drawn = out.size();
        refusal = null;
        return out;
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

    /** Draws the preview when it is on and there is a selection. */
    static void render(MatrixStack matrices, Vec3d cam, EditorState f) {
        if (!on || !"maze".equals(f.activeTool) || f.selectionPos1 == null || f.selectionPos2 == null) return;
        BlockPos min = new BlockPos(Math.min(f.selectionPos1.getX(), f.selectionPos2.getX()),
            Math.min(f.selectionPos1.getY(), f.selectionPos2.getY()), Math.min(f.selectionPos1.getZ(), f.selectionPos2.getZ()));
        BlockPos max = new BlockPos(Math.max(f.selectionPos1.getX(), f.selectionPos2.getX()),
            Math.max(f.selectionPos1.getY(), f.selectionPos2.getY()), Math.max(f.selectionPos1.getZ(), f.selectionPos2.getZ()));
        BlockPos toward = shape.equals("half") || shape.equals("quarter") ? CommandContextHelper.getCrosshairTarget() : null;
        Object k = List.of(min, max, String.valueOf(toward), material(), room, wall, new java.util.TreeMap<>(options()).toString());
        if (!k.equals(key) && (key == null || System.nanoTime() - lastBuild > MIN_REBUILD_NANOS)) {
            Map<BlockPos, BlockState> cells = cells(min, max, toward);
            key = k;
            keyMin = min;
            lastBuild = System.nanoTime();
            MESH.buildBlocks(k, cells == null ? Map.of() : cells, PreviewPalette.A_BLOCK);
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
