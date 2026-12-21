package dev.buildpali.core.platform.fabric.v1_21_1.service;

import dev.buildpali.core.logic.edit.operation.AsyncEditSession;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.core.logic.edit.light.LightCover;
import dev.buildpali.core.logic.edit.light.LightGrid;
import dev.buildpali.core.logic.edit.light.LightGrid.Mount;
import dev.buildpali.core.logic.edit.light.LightGrid.Side;
import dev.buildpali.core.logic.edit.light.SurfaceEvenness;
import dev.buildpali.core.platform.fabric.v1_21_1.BuildPaliCoreFabricMod;
import dev.buildpali.core.platform.fabric.v1_21_1.command.executor.SessionEditRunner;
import dev.buildpali.core.platform.fabric.v1_21_1.concurrency.FabricScheduler;
import dev.buildpali.core.platform.fabric.v1_21_1.service.selection.SelectionService;
import dev.buildpali.core.platform.fabric.v1_21_1.world.FabricBlockImpl;
import dev.buildpali.core.platform.fabric.v1_21_1.world.FabricBlockStates;
import net.minecraft.block.BlockState;
import net.minecraft.entity.EntityType;
import net.minecraft.particle.ParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.registry.Registries;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.world.LightType;
import net.minecraft.world.SpawnHelper;
import net.minecraft.world.chunk.light.ChunkLightProvider;
import net.minecraft.util.shape.VoxelShape;
import net.minecraft.util.shape.VoxelShapes;

import java.util.BitSet;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.function.Consumer;

/**
 * {@code /bp edit light place|dark}: fills a {@link LightGrid} from the world with the game's own light and spawn rules,
 * places what {@link LightCover} picks through an undoable session, and counts dark cells by the game's light.
 *
 * <p>The world is read on the server thread; the choice runs on a worker; the placement goes through
 * {@link SessionEditRunner}, so lighting follows the same path as every other edit. After the placement it waits for
 * the light engine to settle and reports the cells still below the target from the game's own values.</p>
 *
 * <p>Parts: options and limits; reading the grid (opacity, face occlusion, spawn, placement); place and preview; the
 * dark count; settling and marking.</p>
 */
public final class LightPlacement {

    public static final int ERR_NO_SELECTION = -1;
    public static final int ERR_TOO_LARGE = -2;
    public static final int ERR_NOT_A_LIGHT = -3;
    public static final int ERR_CANT_MOUNT = -4;

    /** Cells one run reads, margin included (it reads on the server thread). */
    public static final long MAX_VOLUME = 2_000_000L;
    /** Ticks to wait for the light engine after placing before reporting without the game's count. */
    static final int SETTLE_TICKS = 200;
    /** Most cells marked with particles. */
    static final int MAX_MARKS = 512;

    /** What the player asked for. {@code source} is null for the dark count. */
    public record Options(BlockState source, Side side, Mount mount, int target, boolean spawnOnly, boolean preview) {}

    /** A filled grid with the cells it must light and the cells sources may take. */
    public record Scan(LightGrid grid, BitSet targets, BitSet candidates) {}

    /** What one placement ended with, for the harness: the choice and the game's count after the light settled. */
    public record Outcome(LightCover.Result result, int darkAfter, boolean settled) {}

    private LightPlacement() {}

    // ---- place ---------------------------------------------------------------------------------------------------

    /** @return 1 when started, or a negative {@code ERR_*} code */
    public static int place(ServerPlayerEntity player, Options o, BlockPos3i[] box) {
        return place(player, o, box, null);
    }

    /** As {@link #place(ServerPlayerEntity, Options, BlockPos3i[])}, handing the outcome to {@code done} (harness). */
    public static int place(ServerPlayerEntity player, Options o, BlockPos3i[] box, Consumer<Outcome> done) {
        ServerWorld world = player.getServerWorld();
        int lum = o.source().getLuminance();
        if (lum <= 0) return ERR_NOT_A_LIGHT;
        if (!mountable(world, o.source(), o.mount())) return ERR_CANT_MOUNT;
        BlockPos3i[] work = workBox(player, box);
        if (work == null) return ERR_NO_SELECTION;
        if (!fits(world, work, o)) return ERR_TOO_LARGE;
        if (o.spawnOnly() && world.getDimension().monsterSpawnBlockLightLimit() >= 15) {
            player.sendMessage(BuildPaliCoreFabricMod.msg("msg.light.place.spawn_unaffected"), false);
        }
        FabricBlockImpl block = new FabricBlockImpl(Registries.BLOCK.getId(o.source().getBlock()).toString(),
            FabricBlockStates.propertiesOf(o.source()));
        Scan[] scanned = {null};
        LightCover.Result[] placed = {null};
        // the grid is read as the player's next job (after the edits issued before this one have written), the choice
        // is made on a worker, and the sources are written in the same job
        SessionEditRunner.applyDecided(player, () -> {
            Scan scan = scan(player, world, work, o);
            if (scan == null || scan.targets().isEmpty()) {
                player.sendMessage(BuildPaliCoreFabricMod.msg("msg.light.place.nothing", "target", o.target()), false);
                if (done != null) done.accept(new Outcome(null, 0, true));
                return CompletableFuture.completedFuture(null);
            }
            scanned[0] = scan;
            return CompletableFuture
                .supplyAsync(() -> LightCover.solve(scan.grid(), scan.targets(), scan.candidates(), lum, o.target()))
                .handle((r, err) -> (Consumer<AsyncEditSession>) session -> {
                    if (err != null || r == null) {
                        player.sendMessage(BuildPaliCoreFabricMod.msg("msg.error", "message", String.valueOf(err)), false);
                        return;
                    }
                    if (o.preview()) {
                        report(player, "msg.light.place.preview", r, o);
                        mark(world, player, r.sources(), ParticleTypes.HAPPY_VILLAGER);
                        mark(world, player, r.uncoverableCells(), ParticleTypes.ANGRY_VILLAGER);
                        if (done != null) done.accept(new Outcome(r, -1, false));
                        return;
                    }
                    if (r.sources().isEmpty()) {
                        report(player, "msg.light.place.none_fit", r, o);
                        if (done != null) done.accept(new Outcome(r, r.targets(), true));
                        return;
                    }
                    report(player, "msg.light.place.queued", r, o);
                    for (BlockPos3i p : r.sources()) session.setBlock(p, block);
                    placed[0] = r;
                });
        }, () -> {
            LightCover.Result r = placed[0];
            if (r == null) return;
            afterSettle(world, () -> {
                boolean settled = !world.getChunkManager().getLightingProvider().hasUpdates();
                int dark = countDark(world, scanned[0].grid(), scanned[0].targets(), o.target());
                player.sendMessage(BuildPaliCoreFabricMod.msg(settled ? "msg.light.place.done" : "msg.light.place.unsettled",
                    "dark", dark, "targets", r.targets(), "target", o.target(), "uncoverable", r.uncoverable()), false);
                if (r.uncoverable() > 0) mark(world, player, r.uncoverableCells(), ParticleTypes.ANGRY_VILLAGER);
                if (done != null) done.accept(new Outcome(r, dark, settled));
            });
        });
        return 1;
    }

    /** Whether the grid {@link #scan} would read for {@code work} is within {@link #MAX_VOLUME} (no world read). */
    static boolean fits(ServerWorld world, BlockPos3i[] work, Options o) {
        int margin = Math.max(1, 15 - o.target());
        int y0 = Math.max(world.getBottomY(), work[0].getY() - margin);
        int y1 = Math.min(world.getTopY() - 1, work[1].getY() + margin);
        if (y1 < y0) return false;
        long volume = (long) (work[1].getX() - work[0].getX() + 1 + 2 * margin) * (y1 - y0 + 1)
            * (work[1].getZ() - work[0].getZ() + 1 + 2 * margin);
        return volume <= MAX_VOLUME;
    }

    private static void report(ServerPlayerEntity player, String key, LightCover.Result r, Options o) {
        player.sendMessage(BuildPaliCoreFabricMod.msg(key, "count", r.sources().size(), "bound", r.lowerBound(),
            "targets", r.targets(), "target", o.target(), "uncoverable", r.uncoverable()), false);
    }

    // ---- dark ----------------------------------------------------------------------------------------------------

    /** Counts and marks the cells on {@code side} below {@code target} now. @return the count, or a negative code */
    public static int dark(ServerPlayerEntity player, Side side, boolean spawnOnly, int target, BlockPos3i[] box) {
        ServerWorld world = player.getServerWorld();
        BlockPos3i[] work = workBox(player, box);
        if (work == null) return ERR_NO_SELECTION;
        Scan scan = scan(player, world, work, new Options(null, side, Mount.ON, target, spawnOnly, true));
        if (scan == null) return ERR_TOO_LARGE;
        BitSet dark = scan.targets();
        LightGrid g = scan.grid();
        List<BlockPos3i> cells = new java.util.ArrayList<>();
        for (int i = dark.nextSetBit(0); i >= 0 && cells.size() < MAX_MARKS; i = dark.nextSetBit(i + 1))
            cells.add(BlockPos3i.of(g.x(i), g.y(i), g.z(i)));
        if (cells.isEmpty()) {
            player.sendMessage(BuildPaliCoreFabricMod.msg("msg.light.dark.none", "target", target), false);
        } else {
            BlockPos3i first = cells.get(0);
            player.sendMessage(BuildPaliCoreFabricMod.msg("msg.light.dark.result", "count", dark.cardinality(),
                "target", target, "x", first.getX(), "y", first.getY(), "z", first.getZ()), false);
            mark(world, player, cells, ParticleTypes.ANGRY_VILLAGER);
        }
        return dark.cardinality();
    }

    /** Convex and concave light evenness of the surface on {@code side}, from the game's light now (harness). */
    public static SurfaceEvenness.Report evenness(ServerPlayerEntity player, Side side, BlockPos3i[] box) {
        ServerWorld world = player.getServerWorld();
        BlockPos3i[] work = workBox(player, box);
        if (work == null) return null;
        // target 16: every open cell is below it, so the whole surface on that side is measured
        Scan scan = scan(player, world, work, new Options(null, side, Mount.ON, 16, false, true));
        if (scan == null) return null;
        LightGrid g = scan.grid();
        byte[] levels = new byte[g.size()];
        for (int i = 0; i < levels.length; i++) levels[i] = (byte) g.light(i);
        return SurfaceEvenness.measure(g, scan.targets(), levels);
    }

    /** Target cells still below {@code target} by the game's block light. */
    static int countDark(ServerWorld world, LightGrid g, BitSet targets, int target) {
        BlockPos.Mutable at = new BlockPos.Mutable();
        int dark = 0;
        for (int i = targets.nextSetBit(0); i >= 0; i = targets.nextSetBit(i + 1)) {
            if (world.getLightLevel(LightType.BLOCK, at.set(g.x(i), g.y(i), g.z(i))) < target) dark++;
        }
        return dark;
    }

    // ---- reading the world ---------------------------------------------------------------------------------------

    /** The selection's (or {@code box}'s) bounds, or null without a selection. */
    private static BlockPos3i[] workBox(ServerPlayerEntity player, BlockPos3i[] box) {
        if (box != null && box.length == 2) {
            return new BlockPos3i[]{
                BlockPos3i.of(Math.min(box[0].getX(), box[1].getX()), Math.min(box[0].getY(), box[1].getY()),
                    Math.min(box[0].getZ(), box[1].getZ())),
                BlockPos3i.of(Math.max(box[0].getX(), box[1].getX()), Math.max(box[0].getY(), box[1].getY()),
                    Math.max(box[0].getZ(), box[1].getZ()))};
        }
        SelectionService sel = BuildPaliCoreFabricMod.getPlayerSelection(player.getUuidAsString());
        if (sel == null || !sel.isComplete()) return null;
        return new BlockPos3i[]{sel.getMin(), sel.getMax()};
    }

    /**
     * Reads the work box grown by the longest light path ({@code 15 - target}, at least 1) so light leaving the box and
     * coming back counts; targets and candidates are kept inside the work box and the selection. Null when too large.
     */
    static Scan scan(ServerPlayerEntity player, ServerWorld world, BlockPos3i[] work, Options o) {
        int margin = Math.max(1, 15 - o.target());
        int bottom = world.getBottomY(), top = world.getTopY() - 1;
        int x0 = work[0].getX() - margin, x1 = work[1].getX() + margin;
        int y0 = Math.max(bottom, work[0].getY() - margin), y1 = Math.min(top, work[1].getY() + margin);
        int z0 = work[0].getZ() - margin, z1 = work[1].getZ() + margin;
        if (y1 < y0) return null;
        long volume = (long) (x1 - x0 + 1) * (y1 - y0 + 1) * (z1 - z0 + 1);
        if (volume > MAX_VOLUME) return null;
        LightGrid g = new LightGrid(x0, y0, z0, x1 - x0 + 1, y1 - y0 + 1, z1 - z0 + 1,
            work[0].getX(), work[0].getY(), work[0].getZ(), work[1].getX(), work[1].getY(), work[1].getZ());
        BlockState source = o.source();
        boolean onOk = source != null && o.mount() == Mount.ON;
        boolean flushOk = source != null && o.mount() == Mount.FLUSH;
        BlockPos.Mutable at = new BlockPos.Mutable(), nb = new BlockPos.Mutable();
        Direction[] plus = {Direction.EAST, Direction.UP, Direction.SOUTH};
        for (int y = y0; y <= y1; y++) {
            for (int z = z0; z <= z1; z++) {
                for (int x = x0; x <= x1; x++) {
                    at.set(x, y, z);
                    BlockState st = world.getBlockState(at);
                    boolean open = st.getCollisionShape(world, at).isEmpty();
                    int flags = open ? LightGrid.OPEN : 0;
                    if (open && spawnable(world, at, st, nb)) flags |= LightGrid.SPAWN;
                    if (onOk && st.isAir() && source.canPlaceAt(world, at)) flags |= LightGrid.ON_OK;
                    if (flushOk && !open && st.isOpaqueFullCube(world, at) && trivial(st) && !st.hasBlockEntity()
                        && st.getOpacity(world, at) >= 15) flags |= LightGrid.FLUSH_OK;
                    g.set(x, y, z, st.getOpacity(world, at), flags, world.getLightLevel(LightType.BLOCK, at));
                    if (trivial(st)) {
                        // a trivial cell has no face shape; a face is blocked only by the neighbour's own face
                        for (int a = 0; a < 3; a++) {
                            if ((a == 0 && x == x1) || (a == 1 && y == y1) || (a == 2 && z == z1)) continue;
                            nb.set(at, plus[a]);
                            BlockState n = world.getBlockState(nb);
                            if (!trivial(n) && covers(world, at, st, nb, n, plus[a])) g.blockFace(x, y, z, a);
                        }
                    } else {
                        for (int a = 0; a < 3; a++) {
                            if ((a == 0 && x == x1) || (a == 1 && y == y1) || (a == 2 && z == z1)) continue;
                            nb.set(at, plus[a]);
                            if (covers(world, at, st, nb, world.getBlockState(nb), plus[a])) g.blockFace(x, y, z, a);
                        }
                    }
                }
            }
        }
        BitSet inSel = selectionMask(player, g, work);
        BitSet targets = g.targets(o.side(), o.spawnOnly(), o.target());
        BitSet candidates = g.candidates(o.side(), o.mount());
        if (inSel != null) {
            targets.and(inSel);
            candidates.and(inSel);
        }
        return new Scan(g, targets, candidates);
    }

    /** Work-box cells inside the player's (non-box) selection shape, or null when every work-box cell counts. */
    private static BitSet selectionMask(ServerPlayerEntity player, LightGrid g, BlockPos3i[] work) {
        SelectionService sel = BuildPaliCoreFabricMod.getPlayerSelection(player.getUuidAsString());
        if (sel == null || !sel.isComplete() || !sel.getMin().equals(work[0]) || !sel.getMax().equals(work[1])) return null;
        BitSet in = new BitSet(g.size());
        for (int x = work[0].getX(); x <= work[1].getX(); x++)
            for (int y = work[0].getY(); y <= work[1].getY(); y++)
                for (int z = work[0].getZ(); z <= work[1].getZ(); z++) {
                    int i = g.index(x, y, z);
                    if (i >= 0 && sel.containsPos(BlockPos3i.of(x, y, z))) in.set(i);
                }
        return in;
    }

    /** The game's ground spawn spot for a monster: clear here and above, and a floor that allows spawning. */
    private static boolean spawnable(ServerWorld world, BlockPos at, BlockState st, BlockPos.Mutable nb) {
        if (!SpawnHelper.isClearForSpawn(world, at, st, st.getFluidState(), EntityType.ZOMBIE)) return false;
        nb.set(at, Direction.UP);
        BlockState up = world.getBlockState(nb);
        if (!SpawnHelper.isClearForSpawn(world, nb, up, up.getFluidState(), EntityType.ZOMBIE)) return false;
        nb.set(at, Direction.DOWN);
        return world.getBlockState(nb).allowsSpawning(world, nb, EntityType.ZOMBIE);
    }

    /** The light engine's own test: a block without sided transparency adds no face shape to occlusion. */
    private static boolean trivial(BlockState st) {
        return !st.isOpaque() || !st.hasSidedTransparency();
    }

    /** Whether light cannot cross from {@code a} to {@code b} in {@code dir} (the two face shapes cover the face). */
    private static boolean covers(ServerWorld world, BlockPos a, BlockState sa, BlockPos b, BlockState sb, Direction dir) {
        VoxelShape fa = ChunkLightProvider.getOpaqueShape(world, a, sa, dir);
        VoxelShape fb = ChunkLightProvider.getOpaqueShape(world, b.toImmutable(), sb, dir.getOpposite());
        return VoxelShapes.unionCoversFullCube(fa, fb);
    }

    /** Whether {@code source} may go in air ({@link Mount#ON}: passes light) or replace a surface block (FLUSH). */
    static boolean mountable(ServerWorld world, BlockState source, Mount mount) {
        if (mount == Mount.ON) return source.getOpacity(world, BlockPos.ORIGIN) == 0 && trivial(source);
        return source.isOpaqueFullCube(world, BlockPos.ORIGIN) && trivial(source) && !source.hasBlockEntity();
    }

    // ---- settling and marking ------------------------------------------------------------------------------------

    /** Runs {@code then} on the server thread once the light engine has no pending updates, or after the wait. */
    private static void afterSettle(ServerWorld world, Runnable then) {
        FabricScheduler scheduler = new FabricScheduler(world.getServer());
        int[] waited = {0};
        Runnable[] check = new Runnable[1];
        check[0] = () -> {
            if (!world.getChunkManager().getLightingProvider().hasUpdates() || waited[0]++ >= SETTLE_TICKS) then.run();
            else scheduler.runLater(check[0], 1);
        };
        scheduler.runLater(check[0], 1);
    }

    private static void mark(ServerWorld world, ServerPlayerEntity player, List<BlockPos3i> cells, ParticleEffect particle) {
        int n = 0;
        for (BlockPos3i p : cells) {
            if (n++ >= MAX_MARKS) break;
            world.spawnParticles(player, particle, true, p.getX() + 0.5, p.getY() + 0.5, p.getZ() + 0.5, 3, 0.2, 0.2, 0.2, 0);
        }
    }
}
