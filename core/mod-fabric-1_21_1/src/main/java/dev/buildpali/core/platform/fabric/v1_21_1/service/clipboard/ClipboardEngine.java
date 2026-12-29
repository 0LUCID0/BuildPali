package dev.buildpali.core.platform.fabric.v1_21_1.service.clipboard;

import java.util.ArrayList;
import dev.buildpali.core.logic.edit.operation.AsyncEditSession;
import dev.buildpali.core.platform.fabric.v1_21_1.service.DisplayEdits;
import dev.buildpali.core.platform.fabric.v1_21_1.service.Placement;
import dev.buildpali.core.platform.fabric.v1_21_1.service.brush.BrushExtras;
import dev.buildpali.core.platform.fabric.v1_21_1.service.selection.SelectionService;

import dev.buildpali.api.clipboard.Clipboard;
import dev.buildpali.api.io.WorldAccess;
import dev.buildpali.api.world.Block;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.core.logic.clipboard.ClipboardEntity;
import dev.buildpali.core.logic.clipboard.ClipboardImpl;
import dev.buildpali.core.logic.clipboard.ClipboardMetadataImpl;
import dev.buildpali.core.logic.clipboard.transform.ClipboardTransform;
import dev.buildpali.core.logic.clipboard.transform.ClipboardTransformAdapters;
import dev.buildpali.core.platform.fabric.v1_21_1.BuildPaliCoreFabricMod;
import dev.buildpali.core.platform.fabric.v1_21_1.command.PlayerWorkQueue;
import dev.buildpali.core.platform.fabric.v1_21_1.command.executor.SessionEditRunner;
import dev.buildpali.core.platform.fabric.v1_21_1.io.FabricWorldAccess;
import dev.buildpali.core.platform.fabric.v1_21_1.world.FabricBlockImpl;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import dev.buildpali.api.clipboard.ClipboardBlockEntry;
import dev.buildpali.api.clipboard.ClipboardBounds;
import dev.buildpali.api.clipboard.ClipboardMetadata;
import dev.buildpali.api.edit.pattern.Pattern;
import dev.buildpali.api.region.Region;
import dev.buildpali.core.logic.edit.mask.Mask;
import dev.buildpali.core.logic.edit.mask.MaskBinding;
import dev.buildpali.core.logic.edit.mask.MaskParser;
import dev.buildpali.core.logic.edit.pattern.PatternParser;
import dev.buildpali.core.platform.fabric.v1_21_1.command.executor.ShapeBlockResolver;
import dev.buildpali.core.platform.fabric.v1_21_1.io.PlatformBlock;
import dev.buildpali.core.platform.fabric.v1_21_1.world.FabricBlockStates;
import dev.buildpali.core.platform.fabric.v1_21_1.world.MinecraftStateTransformer;
import net.minecraft.nbt.NbtCompound;
import java.util.List;
import java.util.function.Supplier;
import java.util.stream.Stream;

/**
 * Real clipboard copy / cut / paste.
 *
 * <p>The surrounding scaffolding ({@link ClipboardImpl}, {@code ServerClipboardHandler},
 * the {@code /bp clipboard} command tree) existed, but nothing ever read the world into a
 * clipboard: {@code copyToClipboard} only reported the block count of whatever was
 * already stored. This is the missing engine.</p>
 *
 * <p><b>Coordinate convention:</b> blocks are stored relative to the selection's
 * minimum corner, and {@link #paste} places that minimum corner at the target. This
 * matches the convention the ghost-block preview already uses, so what the preview
 * draws and what paste writes line up.</p>
 *
 * <p>Writes go through {@link SessionEditRunner}, so cut and paste land in the undo
 * history like every other edit.</p>
 */
public final class ClipboardEngine {

    private static final Logger LOGGER = LoggerFactory.getLogger("buildpali-clipboard");
    private static final int DEFAULT_MAX_VOLUME = 200_000;

    private ClipboardEngine() {}

    /** Result of a copy/cut: block count, or a negative code for failure. */
    public static final int ERR_NO_SELECTION = -1;
    public static final int ERR_TOO_LARGE    = -2;

    /**
     * Reads the player's selection into their clipboard.
     *
     * @param cut when true, the source region is cleared to air afterwards
     * @param entities when true, the entities standing in it go along: copied, or taken out of the world by a cut
     * @return blocks captured, or a negative {@code ERR_*} code
     */
    public static int copy(ServerPlayerEntity player, boolean cut, boolean entities) {
        if (player == null) return ERR_NO_SELECTION;

        SelectionService sel = BuildPaliCoreFabricMod.getPlayerSelection(player.getUuidAsString());
        if (sel == null || !sel.isComplete()) return ERR_NO_SELECTION;

        BlockPos3i min = sel.getMin();
        BlockPos3i max = sel.getMax();
        if (volumeOf(min, max) > maxVolume()) return ERR_TOO_LARGE;

        Region shape = sel.getActiveRegion();   // non-cuboid selection, or null
        Mask keep = globalSourceMask(player);
        ServerWorld world = (ServerWorld) player.getWorld();
        if (!entities) return copyCells(player, cut, min, max, shape, keep, List::of);
        if (!cut) return copyCells(player, false, min, max, shape, keep, () -> EntityCopies.read(world, min, max, shape));
        List<ClipboardEntity> taken = new ArrayList<>();
        try (var edit = PlayerWorkQueue.getOrCreate(player.getUuidAsString()).oneEdit("Cut")) {
            // before the blocks: a painting whose wall has gone drops
            SessionEditRunner.inOrder(player, () -> {
                taken.addAll(EntityCopies.asNew(EntityCopies.take(player, min, max, shape, "Cut entities")));
                return null;
            });
            return copyCells(player, true, min, max, shape, keep, () -> taken);
        }
    }

    private static int copyCells(ServerPlayerEntity player, boolean cut, BlockPos3i min, BlockPos3i max, Region shape, Mask keep,
                                 Supplier<List<ClipboardEntity>> entities) {
        // read (and for a cut, cleared) as the player's next job, after the edits issued before this one have written:
        // read at issue, a copy right after a set took the blocks from before the set, and a cut cleared the new ones
        String id = player.getUuidAsString();
        // a paste or turn issued right after this one sees the copy's box now and its blocks once the job has read them
        PendingClipboard pending = new PendingClipboard(min, max);
        BuildPaliCoreFabricMod.setPlayerClipboard(id, pending);
        return SessionEditRunner.applyReading(player, session -> {
            ClipboardImpl clipboard = readRegion((ServerWorld) player.getWorld(), min, max, shape, keep);
            clipboard.setEntities(entities.get());
            pending.resolve(clipboard);
            // unless a command issued after this one has put something else in the clipboard since
            if (BuildPaliCoreFabricMod.getPlayerClipboard(id) == pending) BuildPaliCoreFabricMod.setPlayerClipboard(id, clipboard);
            ClipboardHistory.push(id, clipboard);
            if (cut) {
                WorldAccess access = keep == null ? null : new FabricWorldAccess((ServerWorld) player.getWorld());
                Block air = new FabricBlockImpl("minecraft:air");
                for (int x = min.getX(); x <= max.getX(); x++)
                    for (int y = min.getY(); y <= max.getY(); y++)
                        for (int z = min.getZ(); z <= max.getZ(); z++) {
                            BlockPos3i p = BlockPos3i.of(x, y, z);
                            if (shape != null && !shape.contains(p)) continue;
                            // with a //gsmask, only what was copied is cut
                            if (keep != null) {
                                Block b = access.getBlock(p);
                                if (b == null || !keep.test(p, b.getId())) continue;
                            }
                            session.setBlock(p, air);
                        }
            }
            return clipboard.getBlockCount();
        });
    }

    /**
     * FastAsyncWorldEdit's //lazycopy: the selection by reference. Nothing is read now; every
     * paste (or anything else that reads the clipboard) reads the region as it is then, so a
     * lazy copy of a farm pastes the farm as it has grown since.
     *
     * @return the region's volume, or a negative {@code ERR_*} code
     */
    public static int lazyCopy(ServerPlayerEntity player) {
        if (player == null) return ERR_NO_SELECTION;
        SelectionService sel = BuildPaliCoreFabricMod.getPlayerSelection(player.getUuidAsString());
        if (sel == null || !sel.isComplete()) return ERR_NO_SELECTION;
        BlockPos3i min = sel.getMin(), max = sel.getMax();
        long volume = volumeOf(min, max);
        if (volume > maxVolume()) return ERR_TOO_LARGE;
        ServerWorld world = (ServerWorld) player.getWorld();
        Region shape = sel.getActiveRegion();
        BuildPaliCoreFabricMod.setPlayerClipboard(player.getUuidAsString(),
            new LazyClipboard(() -> readRegion(world, min, max, shape)));
        return (int) volume;
    }

    /**
     * The clipboard of a copy whose job has not run yet: its box (origin and bounds) is known when the copy is issued,
     * its blocks once the job has read them. Jobs run in issue order, so an edit issued after the copy reads the blocks;
     * before that it sees none.
     */
    private static final class PendingClipboard implements Clipboard {
        private final BlockPos3i min, max;
        private volatile Clipboard read;

        PendingClipboard(BlockPos3i min, BlockPos3i max) {
            this.min = min;
            this.max = max;
        }

        void resolve(Clipboard clipboard) { read = clipboard; }

        @Override public ClipboardBounds getBounds() {
            Clipboard r = read;
            return r != null ? r.getBounds() : new dev.buildpali.api.clipboard.impl.SimpleClipboardBounds(BlockPos3i.ORIGIN,
                BlockPos3i.of(max.getX() - min.getX(), max.getY() - min.getY(), max.getZ() - min.getZ()));
        }
        @Override public BlockPos3i getOrigin() { Clipboard r = read; return r != null ? r.getOrigin() : min; }
        @Override public Clipboard withOrigin(BlockPos3i newOrigin) {
            Clipboard r = read;
            return r != null ? r.withOrigin(newOrigin) : new ClipboardImpl(new ClipboardMetadataImpl(), newOrigin);
        }
        @Override public ClipboardMetadata getMetadata() { Clipboard r = read; return r != null ? r.getMetadata() : new ClipboardMetadataImpl(); }
        @Override public Stream<ClipboardBlockEntry> streamBlocks() { Clipboard r = read; return r != null ? r.streamBlocks() : Stream.empty(); }
        @Override public int getBlockCount() { Clipboard r = read; return r != null ? r.getBlockCount() : (int) volumeOf(min, max); }

        /** The read clipboard once the copy's job has run, else this one. */
        Clipboard readOrSelf() { Clipboard r = read; return r != null ? r : this; }
    }

    /** Pastes {@code clipboard} entry by entry into {@code session}; how many it set. */
    private static int pasteEntries(Clipboard clipboard, AsyncEditSession session, BlockPos3i target, boolean ignoreAir) {
        int[] placed = {0};
        clipboard.streamBlocks().forEach(entry -> {
            BlockPos3i rel = entry.position();
            Block block = entry.block();
            if (rel == null || block == null) return;
            if (ignoreAir && isAir(block)) return;
            session.setBlock(BlockPos3i.of(target.getX() + rel.getX(), target.getY() + rel.getY(),
                target.getZ() + rel.getZ()), block);
            placed[0]++;
        });
        return placed[0];
    }

    /** A clipboard that reads its region each time it is read. */
    private static final class LazyClipboard implements Clipboard {
        private final Supplier<Clipboard> read;

        LazyClipboard(Supplier<Clipboard> read) {
            this.read = read;
        }

        @Override public ClipboardBounds getBounds() { return read.get().getBounds(); }
        @Override public BlockPos3i getOrigin() { return read.get().getOrigin(); }
        @Override public Clipboard withOrigin(BlockPos3i newOrigin) { return read.get().withOrigin(newOrigin); }
        @Override public ClipboardMetadata getMetadata() { return read.get().getMetadata(); }
        @Override public Stream<ClipboardBlockEntry> streamBlocks() { return read.get().streamBlocks(); }
        @Override public int getBlockCount() { return read.get().getBlockCount(); }
    }

    /**
     * The player's selection as a clipboard, <em>without</em> touching their
     * clipboard or its history — for saving a selection straight to a blueprint.
     *
     * @param entities with the entities standing in it
     * @return the captured region, or null with no complete selection / too large
     */
    public static Clipboard captureSelection(ServerPlayerEntity player, boolean entities) {
        if (player == null) return null;
        SelectionService sel = BuildPaliCoreFabricMod.getPlayerSelection(player.getUuidAsString());
        if (sel == null || !sel.isComplete()) return null;
        if (volumeOf(sel.getMin(), sel.getMax()) > maxVolume()) return null;
        ServerWorld world = (ServerWorld) player.getWorld();
        ClipboardImpl captured = readRegion(world, sel.getMin(), sel.getMax(), sel.getActiveRegion(), null);
        if (entities) captured.setEntities(EntityCopies.read(world, sel.getMin(), sel.getMax(), sel.getActiveRegion()));
        return captured;
    }

    /**
     * Region min..max, positions relative to min. With {@code shape} (a union /
     * intersection / difference of boxes), cells outside it are left out, so a paste
     * doesn't overwrite what lay in the gaps.
     */
    private static Clipboard readRegion(ServerWorld world, BlockPos3i min, BlockPos3i max,
                                        Region shape) {
        return readRegion(world, min, max, shape, null);
    }

    static BlockPos3i[] normalizeBox(BlockPos3i[] box) {
        return new BlockPos3i[]{
            BlockPos3i.of(
                Math.min(box[0].getX(), box[1].getX()),
                Math.min(box[0].getY(), box[1].getY()),
                Math.min(box[0].getZ(), box[1].getZ())),
            BlockPos3i.of(
                Math.max(box[0].getX(), box[1].getX()),
                Math.max(box[0].getY(), box[1].getY()),
                Math.max(box[0].getZ(), box[1].getZ()))
        };
    }

    /** min..max inside {@code shape} (null: all of it), read as a copy reads it, without touching the clipboard. */
    static Clipboard captureRegion(ServerPlayerEntity player, BlockPos3i min, BlockPos3i max, Region shape) {
        if (player == null) return null;
        if (volumeOf(min, max) > maxVolume()) return null;
        return readRegion((ServerWorld) player.getWorld(), min, max, shape, globalSourceMask(player));
    }

    /** Captures an explicit cuboid box without touching the player's clipboard or history. */
    static Clipboard captureBox(ServerPlayerEntity player, BlockPos3i min, BlockPos3i max) {
        if (player == null) return null;
        if (volumeOf(min, max) > maxVolume()) return null;
        return readRegion((ServerWorld) player.getWorld(), min, max, null, globalSourceMask(player));
    }

    /**
     * FastAsyncWorldEdit's //gsmask on a copy: only the blocks it matches are copied, so a paste
     * leaves the rest of its box alone. Null without one (or with one that won't parse).
     */
    private static Mask globalSourceMask(ServerPlayerEntity player) {
        String expr = BrushExtras.globalSourceMask(player.getUuidAsString());
        if (expr == null) return null;
        try {
            return MaskParser.parse(expr);
        } catch (Exception e) {
            return null;
        }
    }

    private static ClipboardImpl readRegion(ServerWorld world, BlockPos3i min, BlockPos3i max,
                                            Region shape, Mask keep) {
        WorldAccess access = new FabricWorldAccess(world);
        if (keep != null) MaskBinding.bind(keep, access, min, max);
        ClipboardImpl clipboard = new ClipboardImpl(new ClipboardMetadataImpl(), min, BlockPos3i.of(
            max.getX() - min.getX() + 1, max.getY() - min.getY() + 1, max.getZ() - min.getZ() + 1));
        for (int x = min.getX(); x <= max.getX(); x++) {
            for (int y = min.getY(); y <= max.getY(); y++) {
                for (int z = min.getZ(); z <= max.getZ(); z++) {
                    if (shape != null && !shape.contains(BlockPos3i.of(x, y, z))) continue;
                    Block block = access.getBlock(BlockPos3i.of(x, y, z));
                    if (block == null) continue;
                    if (keep != null && !keep.test(BlockPos3i.of(x, y, z), block.getId())) continue;
                    // Air is stored too: pasting must be able to carve holes the
                    // original had, otherwise a copied room comes back solid.
                    clipboard.set(
                        BlockPos3i.of(x - min.getX(), y - min.getY(), z - min.getZ()),
                        block, null);
                }
            }
        }
        return clipboard;
    }

    /**
     * Writes the player's clipboard into the world with its minimum corner at
     * {@code target}.
     *
     * @param ignoreAir when true, air cells in the clipboard are skipped so the
     *                  paste blends into existing terrain instead of cutting it out
     * @return blocks queued, or a negative {@code ERR_*} code
     */
    public static int paste(ServerPlayerEntity player, BlockPos3i target, boolean ignoreAir) {
        if (player == null || target == null) return ERR_NO_SELECTION;

        // after /bp schematic loadall, one of the loaded clipboards at random
        return paste(player, ClipboardPool.forPaste(player.getUuidAsString()), target, ignoreAir);
    }

    /** The entities {@code clipboard} holds beside its blocks (none before a copy's job has run). */
    public static List<ClipboardEntity> entitiesOf(Clipboard clipboard) {
        Clipboard held = clipboard instanceof PendingClipboard pending ? pending.readOrSelf() : clipboard;
        return held instanceof ClipboardImpl impl ? impl.entities() : List.of();
    }

    /** {@link #paste(ServerPlayerEntity, Clipboard, BlockPos3i, boolean)} with the clipboard's entities, one step to undo. */
    public static int pasteWithEntities(ServerPlayerEntity player, Clipboard clipboard, BlockPos3i target, boolean ignoreAir) {
        if (player == null || !(clipboard instanceof PendingClipboard) && entitiesOf(clipboard).isEmpty()) {
            return paste(player, clipboard, target, ignoreAir);
        }
        try (var edit = PlayerWorkQueue.getOrCreate(player.getUuidAsString()).oneEdit("Paste")) {
            int n = paste(player, clipboard, target, ignoreAir);
            if (n < 0) return n;
            // after the blocks: a painting needs its wall
            SessionEditRunner.inOrder(player, () -> {
                List<ClipboardEntity> entities = entitiesOf(clipboard);
                int coming = EntityCopies.count(entities);
                if (coming > DisplayEdits.MAX_ROTATED_DISPLAYS) {
                    player.sendMessage(BuildPaliCoreFabricMod.msg("msg.entity.too_many", "count", coming, "max", DisplayEdits.MAX_ROTATED_DISPLAYS));
                } else {
                    EntityCopies.place(player, EntityCopies.allowed(player, entities), List.of(target), "Paste entities");
                }
                return null;
            });
            return n;
        }
    }

    /** Pastes {@code clipboard} (not necessarily the player's current one) with its offsets from {@code target}. */
    public static int paste(ServerPlayerEntity player, Clipboard clipboard, BlockPos3i target, boolean ignoreAir) {
        if (player == null || target == null) return ERR_NO_SELECTION;
        if (clipboard == null || clipboard.getBlockCount() == 0) return ERR_NO_SELECTION;
        if (clipboard.getBlockCount() > maxVolume()) return ERR_TOO_LARGE;

        final int[] placed = {0};
        Clipboard held = clipboard instanceof PendingClipboard ? ((PendingClipboard) clipboard).readOrSelf() : clipboard;
        if (held instanceof ClipboardImpl) {
            // a section of the target at a time: the writer takes whole sections in one go instead of cell by cell
            SessionEditRunner.apply(player, session -> {
                Clipboard now = clipboard instanceof PendingClipboard ? ((PendingClipboard) clipboard).readOrSelf() : clipboard;
                if (!(now instanceof ClipboardImpl)) {
                    placed[0] = pasteEntries(now, session, target, ignoreAir);
                    return;
                }
                ClipboardImpl impl = (ClipboardImpl) now;
                int fastPlaced = impl.submitDenseToSession(
                    target.getX(), target.getY(), target.getZ(), ignoreAir, ClipboardEngine::isAir, session);
                if (fastPlaced >= 0) {
                    placed[0] = fastPlaced;
                    return;
                }
                impl.forEachBySection(target.getX(), target.getY(), target.getZ(), (x, y, z, block, data) -> {
                    if (block == null || (ignoreAir && isAir(block))) return;
                    session.setBlock(BlockPos3i.of(x, y, z), block);
                    placed[0]++;
                });
            });
            return placed[0];
        }
        SessionEditRunner.apply(player, session ->
            clipboard.streamBlocks().forEach(entry -> {
                BlockPos3i rel = entry.position();
                Block block = entry.block();
                if (rel == null || block == null) return;
                if (ignoreAir && isAir(block)) return;
                session.setBlock(
                    BlockPos3i.of(target.getX() + rel.getX(),
                                  target.getY() + rel.getY(),
                                  target.getZ() + rel.getZ()),
                    block);
                placed[0]++;
            }));
        return placed[0];
    }

    /**
     * Rotates the held clipboard about the Y axis.
     *
     * <p>{@link dev.buildpali.core.logic.clipboard.transform.ClipboardTransform}
     * already implemented this, including block-state rotation for stairs, logs
     * and signs — it was simply never called by anything.</p>
     *
     * @param degrees 90 / 180 / 270 (other values are snapped)
     * @return blocks in the rotated clipboard, or a negative {@code ERR_*} code
     */
    public static int rotate(ServerPlayerEntity player, int degrees) {
        return ClipboardTransformService.rotate(player, degrees);
    }

    /** Rotates the held clipboard by {@code degrees} about {@code axis} ("x", "y" or "z"). */
    public static int rotate(ServerPlayerEntity player, int degrees, String axis) {
        return ClipboardTransformService.rotate(player, degrees, axis);
    }

    /** Flips the held clipboard across {@code axis} ("x", "y" or "z"). */
    public static int flip(ServerPlayerEntity player, String axis) {
        return ClipboardTransformService.flip(player, axis);
    }

    /** Most blocks a scaled clipboard may hold. */
    public static final int MAX_SCALED_BLOCKS = ClipboardTransformService.MAX_SCALED_BLOCKS;

    /**
     * Scales the held clipboard by {@code factor} (0.25 to 4; Axiom's Rotate/Scale Placement),
     * nearest block: 2 makes every block a 2x2x2 of itself, 0.5 keeps every other one. States
     * (stair facing...) are kept. Scaling up gives a block's data (chest contents, sign text) to
     * one of its copies only, so nothing is duplicated.
     *
     * @return blocks in the scaled clipboard, or a negative {@code ERR_*} code
     */
    public static int scale(ServerPlayerEntity player, double factor) {
        return ClipboardTransformService.scale(player, factor);
    }

    /**
     * Rotates the <em>selection itself</em> in the world, about its own centre —
     * what a rotation gizmo does, as opposed to {@link #rotate}, which only
     * transforms the clipboard. The player's clipboard is left as it was.
     *
     * @return blocks written, or a negative {@code ERR_*} code
     */
    public static int rotateSelectionInPlace(ServerPlayerEntity player, int degrees) {
        return ClipboardTransformService.rotateSelectionInPlace(player, degrees);
    }

    /**
     * {@link #rotateSelectionInPlace(ServerPlayerEntity, int)} by any angle (whole quarter turns exactly, others
     * resampled) about {@code axis} ("x", "y" or "z"; anything else y).
     */
    public static int rotateSelectionInPlace(ServerPlayerEntity player, double degrees, String axis) {
        return rotateSelectionInPlace(player, degrees, axis, null);
    }

    /** {@link #rotateSelectionInPlace(ServerPlayerEntity, double, String)} over {@code boxOverride} when non-null. */
    public static int rotateSelectionInPlace(ServerPlayerEntity player, double degrees, String axis, BlockPos3i[] boxOverride) {
        return ClipboardTransformService.rotateSelectionInPlace(player, degrees,
            ClipboardTransform.RotationAxis.parse(axis), boxOverride);
    }

    /** Mirrors the selection in place across {@code axis} ("x", "y" or "z"). */
    public static int flipSelectionInPlace(ServerPlayerEntity player, String axis) {
        return flipSelectionInPlace(player, axis, null);
    }

    /** Mirrors {@code boxOverride} (or the player's selection when null) in place across {@code axis}. */
    public static int flipSelectionInPlace(ServerPlayerEntity player, String axis, BlockPos3i[] boxOverride) {
        return ClipboardTransformService.flipSelectionInPlace(player, axis, boxOverride);
    }

    /**
     * Extrudes one face of the selection: the boundary layer on side
     * {@code direction} is replicated {@code amount} layers outward (only its
     * solid cells, so extruding does not erase what lies beyond), or, when
     * {@code amount} is negative, that many layers are carved away inward.
     * The selection follows the result.
     *
     * @return cells written, or a negative {@code ERR_*} code
     */
    public static int extrude(ServerPlayerEntity player, String direction, int amount) {
        return extrude(player, direction, amount, null);
    }

    /** Extrudes {@code boxOverride} (or the player's selection when null) without mutating selection when overridden. */
    public static int extrude(ServerPlayerEntity player, String direction, int amount, BlockPos3i[] boxOverride) {
        return ClipboardTransformService.extrude(player, direction, amount, boxOverride);
    }

    /**
     * WorldEdit {@code //hollow} semantics on the held clipboard: air reachable
     * from outside the clipboard's bounds is flood-filled first, then every
     * solid block more than {@code thickness} steps (6-connected) from that
     * outside air is cleared. Enclosed air pockets do not count as "outside",
     * so a room keeps its walls rather than growing a shell around the cavity.
     *
     * @return blocks cleared, or a negative {@code ERR_*} code
     */
    public static int applyHollow(ServerPlayerEntity player, int thickness) {
        return ClipboardTransformService.applyHollow(player, thickness);
    }

    /**
     * WorldEdit {@code //center} semantics on the held clipboard: sets the
     * centre cell of each axis — two cells where that axis has even length —
     * so up to eight blocks, drawn from {@code patternExpr}.
     *
     * @return blocks set, or a negative {@code ERR_*} code
     */
    public static int applyCenter(ServerPlayerEntity player, String patternExpr) {
        return ClipboardTransformService.applyCenter(player, patternExpr);
    }

    /** Block count currently held, 0 when empty. */
    public static int size(ServerPlayerEntity player) {
        if (player == null) return 0;
        Clipboard cb = BuildPaliCoreFabricMod.getPlayerClipboard(player.getUuidAsString());
        return cb == null ? 0 : cb.getBlockCount();
    }

    static boolean isAir(Block block) {
        String id = block.getId();
        return id == null || Block.isAirId(id);
    }

    static long volumeOf(BlockPos3i min, BlockPos3i max) {
        return (long) (max.getX() - min.getX() + 1)
             * (max.getY() - min.getY() + 1)
             * (max.getZ() - min.getZ() + 1);
    }

    static int maxVolume() {
        try {
            var cfg = BuildPaliCoreFabricMod.getConfig();
            if (cfg != null) return cfg.getMaxSelectionVolume();
        } catch (Exception e) {
            LOGGER.debug("config unavailable, using default clipboard cap");
        }
        return DEFAULT_MAX_VOLUME;
    }
}
