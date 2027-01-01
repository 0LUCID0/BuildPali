package dev.buildpali.gui.platform.fabric.v1_21_1.client.render;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.tool.LastToolEdit;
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
import dev.buildpali.api.edit.pattern.Pattern;
import dev.buildpali.api.world.Block;
import dev.buildpali.api.world.impl.SimpleBlock;
import dev.buildpali.core.logic.edit.pattern.PatternParser;
import dev.buildpali.core.logic.shape.maze.MazeLevels;
import dev.buildpali.gui.integration.GenCommandHelper;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.SelectionShapeStore;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.Set;
import java.util.TreeMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.Predicate;
import net.minecraft.block.LadderBlock;
import net.minecraft.text.Text;
import net.minecraft.util.math.Direction;
import net.minecraft.world.EmptyBlockView;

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

    /** The panel's settings: the Generate button sends their {@link MazeSettings#options()}, the preview builds them. */
    public static final MazeSettings settings = new MazeSettings();
    /** Whether the seed was picked here (not typed): then each maze made is followed by a new one in the preview. */
    private static boolean seedPicked = false;

    /** Up to this footprint the preview is every wall; past it, up to {@link #OUTLINE_AREA}, the outline. */
    static final long MAX_AREA = 160L * 160L;
    /** Up to this footprint a bigger selection shows its outer walls, the path and the goal; past it no preview. */
    static final long OUTLINE_AREA = 400L * 400L;
    /** The side of {@link #OUTLINE_AREA}'s square, for the panel's note. */
    static final int MAX_SIDE = 400;
    /** Blocks per mesh part: a big preview goes to the GPU a part a frame (5753 blocks at once held a frame 31 ms). */
    static final int PART_CELLS = 1500;
    /** Rebuilds no more often than this while things change. */
    private static final long MIN_REBUILD_NANOS = 150_000_000L;

    /** The meshes drawn (the preview in parts), and the parts of the next one going up a part a frame. */
    private static List<GhostMesh> meshes = new ArrayList<>();
    private static List<GhostMesh> incoming;
    private static List<GhostMesh.Prepared> incomingParts;
    private static Object incomingKey;
    private static BlockPos incomingMin;
    private static Object key;
    private static BlockPos keyMin;
    private static long lastBuild;
    /**
     * The maze is worked out on this thread, not the render thread (a hard round maze takes ~55 ms at the largest
     * previewed size: a frame held that long each time a slider moves); the mesh is built from its cells on the render
     * thread when they are ready, and the last preview stays drawn meanwhile.
     */
    private static final ExecutorService BUILDER = Executors.newSingleThreadExecutor(r -> {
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

    /** The walls' pattern: the settings' own when set, else the material every tool shares. */
    public static String material() {
        return settings.material();
    }

    /** The command's options from the settings, in the order the command line puts them. */
    public static Map<Character, String> options() {
        return settings.options();
    }

    /** Fixes a seed when there is none, so the preview and the maze made after it are the same. */
    public static void fixSeed() {
        if (settings.seed == null || !settings.seed.trim().matches("-?\\d{1,18}")) {
            settings.seed = String.valueOf(ThreadLocalRandom.current().nextLong(1, 1_000_000_000L));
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
    public static boolean generate() {
        EditorState st = EditorState.get();
        // no selection: the box round the block aimed at becomes the selection (sent first, so the server has it when
        // the maze comes), and the maze fills it
        boolean boxed = st.selectionPos1 == null || st.selectionPos2 == null;
        BlockPos at = CommandContextHelper.getCrosshairTarget();
        if (boxed && at == null) return false;
        fixSeed();
        String seed = settings.seed, aim = CommandContextHelper.crosshairAtOption();
        boolean picked = seedPicked;
        LastToolEdit.run(() -> {
            if (boxed) {
                BlockPos[] box = boxAt(at);
                dev.buildpali.gui.integration.GuiEditorPackets.selectPos(1, box[0]);
                dev.buildpali.gui.integration.GuiEditorPackets.selectPos(2, box[1]);
            }
            Map<Character, String> options = new LinkedHashMap<>(options());
            if (picked && seedPicked) options.put('r', seed);   // this maze's own, not the one picked for the next
            CommandContextHelper.sendCommand(GenCommandHelper.mazeCommand(material(), settings.room, settings.wall, options) + aim);
        });
        if (seedPicked) {
            settings.seed = "";
            fixSeed();
        }
        return true;
    }

    /**
     * With no selection, where a click builds: {@link MazeSettings#cols} x {@link MazeSettings#rows} rooms round the
     * block aimed at, standing on it, the walls' height a level times the levels; null when no block is aimed at.
     */
    public static BlockPos[] cursorBox() {
        BlockPos at = CommandContextHelper.getCrosshairTarget();
        return at == null ? null : boxAt(at);
    }

    private static BlockPos[] boxAt(BlockPos at) {
        int wall = Math.max(1, settings.wall), cell = Math.max(1, settings.room) + wall;
        int sx = Math.max(1, settings.cols) * cell + wall, sz = Math.max(1, settings.rows) * cell + wall;
        int h = Math.max(1, settings.height) * Math.max(1, settings.levels);
        BlockPos min = at.up().add(-sx / 2, 0, -sz / 2);
        return new BlockPos[] { min, min.add(sx - 1, h - 1, sz - 1) };
    }

    /** The cells to draw, relative to the selection's low corner; null with {@link #drawn} saying why. */
    public static Map<BlockPos, BlockState> cells(BlockPos min, BlockPos max, BlockPos toward) {
        return cells(min, max, toward, options(), material(), settings.room, settings.wall, region());
    }

    /** {@link #cells} from settings read beforehand (a build on another thread must not see them change halfway). */
    static Map<BlockPos, BlockState> cells(BlockPos min, BlockPos max, BlockPos toward, Map<Character, String> options,
                                           String material, int room, int wall, Predicate<BlockPos3i> region) {
        long area = (long) (max.getX() - min.getX() + 1) * (max.getZ() - min.getZ() + 1);
        boolean outline = area > MAX_AREA;
        if (area > OUTLINE_AREA) {
            drawn = -3;
            refusal = null;
            // say so (the last preview's notes would otherwise stand, about another maze)
            notice = Text.translatable("gui.panel.gen.maze_note_too_big", String.valueOf(MAX_SIDE), String.valueOf(MAX_SIDE)).getString();
            return null;
        }
        int top = MazeBuilder.top(min.getY(), max.getY(), options);   // -h: as tall as the server will build
        MazeBuilder.Built b = MazeBuilder.build(min.getX(), min.getY(), min.getZ(), max.getX(), top, max.getZ(),
            Math.max(1, room), Math.max(1, wall), options, region,
            toward == null ? Double.NaN : toward.getX() + 0.5, toward == null ? Double.NaN : toward.getZ() + 0.5, 0L);
        if (b.refused()) {
            drawn = -2;
            refusal = b.refusal;
            notice = Text.translatable("gui.panel.gen.maze_note_refused").getString();
            return null;
        }
        notice = noticeOf(b);
        if (outline) {
            String o = Text.translatable("gui.panel.gen.maze_note_outline").getString();
            notice = notice.isEmpty() ? o : o + " " + notice;
        }
        Set<Integer> walkLayers = new HashSet<>();
        for (BlockPos3i f : b.floors) walkLayers.add(f.getY());
        // the walls in the material's pattern, block by block (a mix shows as a mix)
        Pattern pattern = pattern(material);
        // each level its own material when -m gives them (round again past the last)
        List<Pattern> perLevel = new ArrayList<>();
        if (options.containsKey('m')) for (String part : options.get('m').split("/")) if (!part.isEmpty()) perLevel.add(pattern(part));
        MazeLevels lv = perLevel.isEmpty() ? null
            : MazeLevels.of(b.levels, min.getY(), top);
        // the outline: walls with a side that is neither wall nor floor (the outer wall, and round a gap)
        Set<BlockPos3i> wallSet = outline ? new HashSet<>(b.walls) : null;
        Set<BlockPos3i> floorSet = outline ? new HashSet<>(b.floors) : null;
        Map<String, BlockState> states = new HashMap<>();
        BlockState scaffold = Blocks.SCAFFOLDING.getDefaultState(), fallback = Blocks.STONE.getDefaultState();
        Map<BlockPos, BlockState> out = new HashMap<>();
        for (BlockPos3i p : b.walls) {
            if (!walkLayers.contains(p.getY())) continue;
            if (outline && !onOutline(p, wallSet, floorSet)) continue;
            Pattern use = lv == null ? pattern : perLevel.get(lv.levelOf(p.getY()) % perLevel.size());
            BlockState st = fallback;
            if (use != null) {
                Block blk = use.apply(null, p, null);
                if (blk != null) st = states.computeIfAbsent(blk.getId() + blk.getProperties(), k -> state(blk.getId()));
            }
            out.put(new BlockPos(p.getX() - min.getX(), p.getY() - min.getY(), p.getZ() - min.getZ()), st);
        }
        if (!outline) for (BlockPos3i p : b.climbs) out.put(new BlockPos(p.getX() - min.getX(), p.getY() - min.getY(), p.getZ() - min.getZ()), scaffold);
        BlockState ladder = Blocks.LADDER.getDefaultState().with(LadderBlock.FACING, Direction.EAST);
        if (!outline) for (BlockPos3i p : b.ladders) out.put(new BlockPos(p.getX() - min.getX(), p.getY() - min.getY(), p.getZ() - min.getZ()), ladder);
        if (!b.path.isEmpty()) {
            BlockState mark = state(b.pathBlock);
            for (BlockPos3i p : b.path) out.put(new BlockPos(p.getX() - min.getX(), p.getY() - min.getY(), p.getZ() - min.getZ()), mark);
        }
        if (b.goal != null) {
            out.put(new BlockPos(b.goal.getX() - min.getX(), b.goal.getY() - min.getY(), b.goal.getZ() - min.getZ()), state(b.goalBlock));
        }
        if (!outline) {
            // what the maze clears to air (the whole box, or the corridors' columns) where a block stands now: red
            Set<Long> walls = new HashSet<>(b.walls.size() * 2);
            for (BlockPos3i p : b.walls) walls.add(BlockPos.asLong(p.getX() - min.getX(), p.getY() - min.getY(), p.getZ() - min.getZ()));
            List<BlockPos> cleared = new ArrayList<>();
            int h = top - min.getY();
            if (b.clearsBox) {
                for (int x = 0; x <= max.getX() - min.getX(); x++)
                    for (int z = 0; z <= max.getZ() - min.getZ(); z++)
                        for (int y = 0; y <= h; y++) if (!walls.contains(BlockPos.asLong(x, y, z))) cleared.add(new BlockPos(x, y, z));
            } else {
                for (BlockPos3i f : b.floors)
                    for (int y = 0; y <= h; y++) {
                        int x = f.getX() - min.getX(), z = f.getZ() - min.getZ();
                        if (!walls.contains(BlockPos.asLong(x, y, z))) cleared.add(new BlockPos(x, y, z));
                    }
            }
            if (cleared.size() <= GhostRemovals.MAX_CHECKED) GhostRemovals.add(out, min, cleared);
        }
        drawn = out.size();
        refusal = null;
        return out;
    }

    /** Whether the preview follows the selection's shape (the harness turns it off for its box-only control). */
    public static boolean useShape = true;

    /** Where the maze may build as the client knows it: the selection's blocks when it is not a plain box, else null. */
    static Predicate<BlockPos3i> region() {
        if (!useShape) return null;
        // the selection's shape however it came (a line for a sphere, cylinder... or its blocks): the blocks alone
        // missed every shape sent as a line
        dev.buildpali.api.region.Region shape = SelectionShapeStore.region();
        if (shape == null) return null;
        return shape::contains;
    }

    /** Whether wall {@code p} has a side (same layer) that is neither wall nor floor: the outer wall, or one round a gap. */
    static boolean onOutline(BlockPos3i p, Set<BlockPos3i> walls, Set<BlockPos3i> floors) {
        int[][] sides = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}};
        for (int[] sd : sides) {
            BlockPos3i n = BlockPos3i.of(p.getX() + sd[0], p.getY(), p.getZ() + sd[1]);
            if (!walls.contains(n) && !floors.contains(n)) return true;
        }
        return false;
    }

    /** The cells' mesh vertices in parts of at most {@link #PART_CELLS} blocks (at least one part, maybe empty). */
    static List<GhostMesh.Prepared> parts(Map<BlockPos, BlockState> cells) {
        List<GhostMesh.Prepared> out = new ArrayList<>();
        Map<BlockPos, BlockState> part = new HashMap<>();
        for (Map.Entry<BlockPos, BlockState> e : cells.entrySet()) {
            part.put(e.getKey(), e.getValue());
            if (part.size() >= PART_CELLS) {
                out.add(GhostMesh.prepareBlocks(part, PreviewPalette.A_BLOCK));
                part = new HashMap<>();
            }
        }
        if (!part.isEmpty() || out.isEmpty()) out.add(GhostMesh.prepareBlocks(part, PreviewPalette.A_BLOCK));
        return out;
    }

    /** Whether the next click in the world picks a way in (its X/Z added to the ways in) instead of generating. */
    public static boolean pickingWay = false;

    /** A click while {@link #pickingWay}: the block's X/Z joins the ways in (a lone count gives way to it); false otherwise. */
    public static boolean pickWayAt(BlockPos at) {
        if (!pickingWay || at == null) return false;
        // on the level chosen for it when there are several ("2:x/z"; the ground needs no prefix)
        String place = (settings.levels > 1 && settings.pickLevel > 0 ? (settings.pickLevel + 1) + ":" : "") + at.getX() + "/" + at.getZ();
        String w = settings.ways == null ? "" : settings.ways.trim();
        settings.ways = w.isEmpty() || w.matches("\\d+") ? place : w + "," + place;
        pickingWay = false;
        return true;
    }

    /** How high the path block stands on the floor (its collision box), 0 for none or an unknown name. */
    public static double pathHeight(String name) {
        String id = name == null ? "" : name.trim().toLowerCase(Locale.ROOT);
        int at = id.indexOf('[');
        if (at >= 0) id = id.substring(0, at);
        Identifier ident = Identifier.tryParse(id.contains(":") ? id : "minecraft:" + id);
        if (ident == null || !Registries.BLOCK.containsId(ident)) return 0;
        var shape = Registries.BLOCK.get(ident).getDefaultState()
            .getCollisionShape(EmptyBlockView.INSTANCE, BlockPos.ORIGIN);
        return shape.isEmpty() ? 0 : shape.getMax(Direction.Axis.Y);
    }

    /** What a build changed from the settings, in the panel's words. */
    static String noticeOf(MazeBuilder.Built b) {
        StringBuilder out = new StringBuilder();
        if (b.fellBackFrom != null) {
            out.append(Text.translatable("gui.panel.gen.maze_note_fallback", b.fellBackFrom, b.algorithm).getString());
        }
        if (b.scaffoldingForLadders) {
            if (out.length() > 0) out.append(' ');
            out.append(Text.translatable("gui.panel.gen.maze_note_scaffolding").getString());
        }
        if (b.fitted && !b.shape.equals("selection")) {
            if (out.length() > 0) out.append(' ');
            out.append(Text.translatable("gui.panel.gen.maze_note_cut", String.valueOf(b.roomCount)).getString());
        }
        if (b.pathBlock != null && b.path.isEmpty()) {
            if (out.length() > 0) out.append(' ');
            out.append(Text.translatable("gui.panel.gen.maze_note_no_path").getString());
        }
        // a corridor is two blocks high and people 1.8: a path block over 0.2 stops them
        if (b.pathBlock != null && !b.path.isEmpty() && pathHeight(b.pathBlock) > 0.2) {
            if (out.length() > 0) out.append(' ');
            out.append(Text.translatable("gui.panel.gen.maze_note_path_blocks", b.pathBlock).getString());
        }
        return out.toString();
    }

    /** What the last preview changed from the settings ("" for nothing, or no preview). */
    public static String notice() {
        return settings.on ? notice : "";
    }

    /** The material as a pattern ("weight(3,stone),andesite"), or null when it does not read as one. */
    static Pattern pattern(String text) {
        try {
            return PatternParser.parse(text,
                name -> SimpleBlock.of(name.contains(":") ? name : "minecraft:" + name));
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
    /** The longest part upload, and the longest render call with no upload in it (ns). */
    public static volatile long slowestUploadNanos, slowestOtherNanos;
    /** Render calls over {@link #slowFrameNanos} (20 ms: a frame dropped at 50 fps). */
    public static volatile int slowFrames;
    /** What counts as a slow render call; the harness raises it on a software-rendered runner. */
    public static volatile long slowFrameNanos = 20_000_000L;
    private static long uploadThisFrame;

    /** Draws the preview when it is on and there is a selection. */
    static void render(MatrixStack matrices, Vec3d cam, EditorState f) {
        long t0 = System.nanoTime();
        uploadThisFrame = 0;
        renderNow(matrices, cam, f);
        long took = System.nanoTime() - t0;
        slowestRenderNanos = Math.max(slowestRenderNanos, took);
        if (took > slowFrameNanos) slowFrames++;
        if (uploadThisFrame > 0) slowestUploadNanos = Math.max(slowestUploadNanos, uploadThisFrame);
        else slowestOtherNanos = Math.max(slowestOtherNanos, took);
    }

    private static void renderNow(MatrixStack matrices, Vec3d cam, EditorState f) {
        if (!settings.on || !"maze".equals(f.activeTool)) return;
        boolean free = f.selectionPos1 == null || f.selectionPos2 == null;
        BlockPos min, max;
        if (free) {
            // no selection: the maze a click would build round the block aimed at
            BlockPos[] box = cursorBox();
            if (box == null) return;
            min = box[0];
            max = box[1];
        } else {
            min = new BlockPos(Math.min(f.selectionPos1.getX(), f.selectionPos2.getX()),
                Math.min(f.selectionPos1.getY(), f.selectionPos2.getY()), Math.min(f.selectionPos1.getZ(), f.selectionPos2.getZ()));
            max = new BlockPos(Math.max(f.selectionPos1.getX(), f.selectionPos2.getX()),
                Math.max(f.selectionPos1.getY(), f.selectionPos2.getY()), Math.max(f.selectionPos1.getZ(), f.selectionPos2.getZ()));
        }
        BlockPos toward = settings.shape.equals("half") || settings.shape.equals("quarter") ? CommandContextHelper.getCrosshairTarget() : null;
        // the selection's shape by identity: a new shape from the server is a new set
        Object k = List.of(min, max, String.valueOf(toward), material(), settings.room, settings.wall, new TreeMap<>(options()).toString(),
            System.identityHashCode(SelectionShapeStore.regionKey()));
        // a finished build: its mesh, here on the render thread
        Object[] done = ready;
        if (done != null && incomingParts == null) {
            ready = null;
            incomingKey = done[0];
            incomingMin = (BlockPos) done[1];
            @SuppressWarnings("unchecked") List<GhostMesh.Prepared> parts = (List<GhostMesh.Prepared>) done[2];
            incomingParts = new ArrayList<>(parts);
            incoming = new ArrayList<>();
        }
        if (incomingParts != null) {
            // one part a frame; the old preview stays drawn until the new one is all up
            if (!incomingParts.isEmpty()) {
                GhostMesh m = GhostMesh.blocks();
                long u0 = System.nanoTime();
                m.upload(incomingKey, incomingParts.remove(0));
                uploadThisFrame = Math.max(1, System.nanoTime() - u0);
                incoming.add(m);
            }
            if (incomingParts.isEmpty()) {
                for (GhostMesh m : meshes) m.close();
                meshes = incoming;
                key = incomingKey;
                keyMin = incomingMin;
                incoming = null;
                incomingParts = null;
            }
        }
        if (!k.equals(key) && !building && ready == null && incomingParts == null
                && (key == null || System.nanoTime() - lastBuild > MIN_REBUILD_NANOS)) {
            // the settings as they are now, then the maze on the builder thread
            Map<Character, String> opts = options();
            String mat = material();
            int r = settings.room, w = settings.wall;
            Predicate<BlockPos3i> reg = free ? null : region();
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
                    ready = new Object[]{k, min, parts(cells == null ? Map.<BlockPos, BlockState>of() : cells)};
                } finally {
                    building = false;
                }
            });
        }
        if (key != null && keyMin != null) for (GhostMesh m : meshes) if (m.builtFor(key)) m.draw(matrices, cam, keyMin);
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
