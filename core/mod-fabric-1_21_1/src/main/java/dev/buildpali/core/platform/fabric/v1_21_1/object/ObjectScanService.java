package dev.buildpali.core.platform.fabric.v1_21_1.object;

import dev.buildpali.api.clipboard.ClipboardBlockEntry;
import dev.buildpali.api.object.HalfBlockPos;
import dev.buildpali.api.object.RotationMode;
import dev.buildpali.api.object.Transform3d;
import dev.buildpali.api.object.VoxelObject;
import dev.buildpali.api.object.VoxelObjectMetadata;
import dev.buildpali.api.object.VoxelObjectType;
import dev.buildpali.api.object.classify.ClassifiedObject;
import dev.buildpali.api.object.classify.ObjectClassifier;
import dev.buildpali.api.object.classify.ObjectScan;
import dev.buildpali.api.object.classify.ObjectScene;
import dev.buildpali.api.world.Block;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.core.logic.object.classify.RuleObjectClassifier;
import dev.buildpali.core.platform.fabric.v1_21_1.command.executor.SessionEditRunner;
import dev.buildpali.core.platform.fabric.v1_21_1.io.FabricWorldAccess;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.chunk.WorldChunk;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Set;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.function.Consumer;
import java.util.function.Predicate;

/**
 * Finds the objects of an area: reads it over several ticks, classifies off the server thread, and registers what stands there.
 *
 * <p>Parts:
 * <ul>
 *   <li>{@link Area}: what is asked for, and {@link #scan}, one job in the player's edit order;</li>
 *   <li>reading again with more room round it while a tree or a building goes on past the edge;</li>
 *   <li>turning the found cells into objects, with what their chests hold.</li>
 * </ul>
 */
public final class ObjectScanService {

    /** The most cells one scan reads at a time; the classifier takes about 30 bytes for each (0.15 s for 5 million). */
    static final long MAX_CELLS = 12_000_000;
    /** Room read round the asked box at first: half the width of the widest vanilla crowns. */
    private static final int MARGIN = 8;
    /** How much more is read on a side where something goes on, and how often. */
    private static final int GROW = 24, MAX_GROWS = 2;

    private static final Logger LOGGER = LoggerFactory.getLogger("buildpali-object");
    private static final ObjectClassifier CLASSIFIER = new RuleObjectClassifier();

    private ObjectScanService() {}

    /**
     * What to scan: the box (x0, y0, z0, x1, y1, z1), which of its cells count, the point the results are ordered
     * from, and whether the caves far under the surface can be left out.
     */
    public record Area(int[] box, Predicate<BlockPos3i> asked, BlockPos from, boolean surface) {

        /** The cube round {@code centre}. */
        public static Area round(BlockPos centre, int radius) {
            int[] box = {centre.getX() - radius, centre.getY() - radius, centre.getZ() - radius,
                centre.getX() + radius, centre.getY() + radius, centre.getZ() + radius};
            return new Area(box, p -> inside(box, p), centre, true);
        }

        long cells() {
            return (box[3] - box[0] + 1L) * (box[4] - box[1] + 1L) * (box[5] - box[2] + 1L);
        }
    }

    /** One object found: how it is listed, and what the classifier said of it. */
    public record Found(VoxelObject object, ClassifiedObject what) {}

    /**
     * What a scan found, nearest first. {@code blocks}: blocks read; {@code ground}: those that are natural ground;
     * {@code cut}: objects that go on past what was read; {@code tooLarge}: nothing was read, the area is too big.
     */
    public record Outcome(List<Found> found, long blocks, int ground, int cut, long totalNanos, boolean tooLarge) {}

    /**
     * Scans {@code area} as the player's next job and makes the result their objects; {@code report} gets the outcome
     * on the server thread (null when it failed). Edits issued after it wait for it.
     */
    public static void scan(ServerPlayerEntity player, Area area, Consumer<Outcome> report) {
        ServerWorld world = player.getServerWorld();
        String dimension = VoxelObjectSessionManager.dimension(world);
        SessionEditRunner.uncounted(player, () -> {
            long start = System.nanoTime();
            int[] box = area.box().clone();
            box[1] = Math.max(box[1], world.getBottomY());
            box[4] = Math.min(box[4], world.getTopY() - 1);
            if (area.surface()) box[1] = Math.min(box[4], ObjectSceneReader.floor(world, box, area.from().getY()));
            if (box[4] >= box[1]) box[4] = ObjectSceneReader.ceiling(world, box);
            if (box[4] < box[1] || volume(box) > MAX_CELLS) {
                report.accept(new Outcome(List.of(), 0, 0, 0, 0, box[4] >= box[1]));
                return null;
            }
            int[] wide = box.clone();
            for (int side = 0; side < 6; side++) grow(world, wide, side, MARGIN);
            return read(world, area, wide, 0)
                .thenApplyAsync(r -> withData(world, r), world.getServer())
                .thenApplyAsync(r -> build(area, r, dimension))
                .handleAsync((r, err) -> {
                    if (err != null) {
                        LOGGER.error("object scan failed", err);
                        report.accept(null);
                        return null;
                    }
                    VoxelObjectSessionManager.getInstance().registerObjects(player.getUuidAsString(), r.standing);
                    report.accept(new Outcome(r.found, r.blocks, r.ground, r.cut, System.nanoTime() - start, false));
                    return null;
                }, world.getServer());
        });
    }

    /** What one reading gave: the objects with a part in the asked area, and then what they become. */
    private static final class Reading {
        ObjectScene scene;
        final List<ClassifiedObject> kept = new ArrayList<>();
        /** The sides of the box that kept objects touch: x0, y0, z0, x1, y1, z1. */
        final boolean[] sides = new boolean[6];
        long blocks;
        int ground, cut;
        /** The blocks with data (a chest, a sign) in the box, by cell. */
        final Map<Integer, Block> data = new HashMap<>();
        final List<Found> found = new ArrayList<>();
        final List<VoxelObjectSessionManager.Standing> standing = new ArrayList<>();
    }

    private static CompletableFuture<Reading> read(ServerWorld world, Area area, int[] box, int grown) {
        return ObjectSceneReader.copy(world, box).thenApplyAsync(copy -> classify(ObjectSceneReader.decode(copy), area, box))
            .thenComposeAsync(r -> {
                if (r.cut == 0 || grown == MAX_GROWS) return CompletableFuture.completedFuture(r);
                int[] more = box.clone();
                for (int side = 0; side < 6; side++) if (r.sides[side]) grow(world, more, side, GROW);
                return Arrays.equals(more, box) ? CompletableFuture.completedFuture(r) : read(world, area, more, grown + 1);
            }, world.getServer());
    }

    private static Reading classify(ObjectScene scene, Area area, int[] box) {
        Reading r = new Reading();
        if (scene == null) return r;
        r.scene = scene;
        ObjectScan scan = CLASSIFIER.classify(scene);
        r.ground = scan.groundCells();
        for (int c = 0; c < scene.cellCount(); c++) if (!scene.isAir(c)) r.blocks++;
        for (ClassifiedObject o : scan.objects()) {
            boolean kept = o.type() == VoxelObjectType.TREE && stands(scene, o, area), cut = false;
            boolean[] at = new boolean[6];
            for (int c : o.cells()) {
                int x = scene.x(c), y = scene.y(c), z = scene.z(c);
                if (!kept && o.type() != VoxelObjectType.TREE && area.asked().test(new BlockPos3i(x, y, z))) kept = true;
                // the scene ends early where only air was left; that is no edge
                at[0] |= x == box[0]; at[1] |= y == box[1]; at[2] |= z == box[2];
                at[3] |= x == box[3]; at[4] |= y == box[4]; at[5] |= z == box[5];
            }
            if (!kept) continue;
            r.kept.add(o);
            for (int side = 0; side < 6; side++) {
                cut |= at[side];
                r.sides[side] |= at[side];
            }
            if (cut) r.cut++;
        }
        return r;
    }

    /** Whether a tree stands in the area: its trunk does, not just a branch of a tree outside. */
    private static boolean stands(ObjectScene scene, ClassifiedObject tree, Area area) {
        int foot = Integer.MAX_VALUE;
        for (int c : tree.cells()) foot = Math.min(foot, scene.y(c));
        Set<Long> columns = new HashSet<>();
        for (int c : tree.cells()) if (scene.y(c) == foot) columns.add(BlockPos.asLong(scene.x(c), 0, scene.z(c)));
        for (int c : tree.cells()) {
            if (columns.contains(BlockPos.asLong(scene.x(c), 0, scene.z(c)))
                && area.asked().test(new BlockPos3i(scene.x(c), scene.y(c), scene.z(c)))) return true;
        }
        return false;
    }

    /** Moves one side of {@code box} out, as far as the world and {@link #MAX_CELLS} allow. */
    private static void grow(ServerWorld world, int[] box, int side, int by) {
        int[] more = box.clone();
        more[side] += side < 3 ? -by : by;
        more[1] = Math.max(more[1], world.getBottomY());
        more[4] = Math.min(more[4], world.getTopY() - 1);
        if (volume(more) <= MAX_CELLS) System.arraycopy(more, 0, box, 0, 6);
    }

    private static long volume(int[] b) {
        return (b[3] - b[0] + 1L) * (b[4] - b[1] + 1L) * (b[5] - b[2] + 1L);
    }

    private static boolean inside(int[] b, BlockPos3i p) {
        return p.getX() >= b[0] && p.getX() <= b[3] && p.getY() >= b[1] && p.getY() <= b[4] && p.getZ() >= b[2] && p.getZ() <= b[5];
    }

    // ---- objects ----

    /** Reads what the box's chests and signs hold; on the server thread. */
    private static Reading withData(ServerWorld world, Reading r) {
        if (r.kept.isEmpty()) return r;
        FabricWorldAccess access = new FabricWorldAccess(world);
        ObjectScene s = r.scene;
        for (int cx = s.minX() >> 4; cx <= (s.minX() + s.width() - 1) >> 4; cx++) {
            for (int cz = s.minZ() >> 4; cz <= (s.minZ() + s.depth() - 1) >> 4; cz++) {
                WorldChunk chunk = world.getChunkManager().getWorldChunk(cx, cz);
                if (chunk == null) continue;
                for (BlockPos p : chunk.getBlockEntities().keySet()) {
                    int cell = s.cellAt(p.getX(), p.getY(), p.getZ());
                    if (cell >= 0) r.data.put(cell, access.getBlock(new BlockPos3i(p.getX(), p.getY(), p.getZ())));
                }
            }
        }
        return r;
    }

    private static Reading build(Area area, Reading r, String dimension) {
        Map<ClassifiedObject, Double> distance = new IdentityHashMap<>();
        for (ClassifiedObject o : r.kept) distance.put(o, distance(r.scene, o, area.from()));
        r.kept.sort(Comparator.comparingDouble(distance::get));
        Map<String, Integer> numbers = new HashMap<>();
        for (ClassifiedObject o : r.kept) {
            VoxelObject object = objectOf(r, o, numbers);
            r.found.add(new Found(object, o));
            r.standing.add(VoxelObjectSessionManager.standing(object, dimension));
        }
        return r;
    }

    private static double distance(ObjectScene scene, ClassifiedObject o, BlockPos from) {
        double nearest = Double.MAX_VALUE;
        for (int c : o.cells()) {
            nearest = Math.min(nearest, from.getSquaredDistance(scene.x(c), scene.y(c), scene.z(c)));
        }
        return nearest;
    }

    private static VoxelObject objectOf(Reading r, ClassifiedObject o, Map<String, Integer> numbers) {
        ObjectScene scene = r.scene;
        int[] min = {Integer.MAX_VALUE, Integer.MAX_VALUE, Integer.MAX_VALUE}, max = {Integer.MIN_VALUE, Integer.MIN_VALUE, Integer.MIN_VALUE};
        for (int c : o.cells()) {
            int[] p = {scene.x(c), scene.y(c), scene.z(c)};
            for (int i = 0; i < 3; i++) {
                min[i] = Math.min(min[i], p[i]);
                max[i] = Math.max(max[i], p[i]);
            }
        }
        HalfBlockPos pivot = HalfBlockPos.centreOf(new BlockPos3i(min[0], min[1], min[2]), new BlockPos3i(max[0], max[1], max[2]));
        BlockPos3i anchor = pivot.floorBlock();
        Map<BlockPos3i, ClipboardBlockEntry> blocks = new HashMap<>(o.cellCount() * 2);
        for (int c : o.cells()) {
            BlockPos3i at = new BlockPos3i(scene.x(c), scene.y(c), scene.z(c));
            BlockPos3i relative = new BlockPos3i(at.getX() - anchor.getX(), at.getY() - anchor.getY(), at.getZ() - anchor.getZ());
            Block block = r.data.getOrDefault(c, scene.block(scene.state(c)));
            blocks.put(relative, new ClipboardBlockEntry(relative, block, null));
        }
        return new VoxelObject("obj_" + UUID.randomUUID().toString().substring(0, 8), name(o, numbers), pivot, blocks,
            Transform3d.identity(), VoxelObjectMetadata.createDefault("Scan").withFinding(o.kind(), o.origin(), o.confidence()), o.type(), null, RotationMode.SHEAR,
            VoxelObject.CURRENT_BAKE_RULE);
    }

    /** {@code oak_tree_1}, {@code spruce_building_2}, {@code redstone_1}: what it is and a number, for telling them apart in a list. */
    private static String name(ClassifiedObject o, Map<String, Integer> numbers) {
        String of = o.kind().isEmpty() ? "" : o.kind() + "_", base;
        switch (o.type()) {
            case TREE: base = o.kind().endsWith("mushroom") ? o.kind() : of + "tree"; break;
            case BUILDING: base = of + "building"; break;
            case ROAD_PATH: base = o.kind().endsWith("path") ? o.kind() : of + "path"; break;
            case REDSTONE_CIRCUIT: base = "redstone"; break;
            case DECORATION: base = o.kind().equals("fence") ? "fence" : of + "decoration"; break;
            case TERRAIN_FEATURE: base = "terrain"; break;
            default: base = o.kind().isEmpty() ? "object" : o.kind();
        }
        return base + "_" + numbers.merge(base, 1, Integer::sum);
    }
}
