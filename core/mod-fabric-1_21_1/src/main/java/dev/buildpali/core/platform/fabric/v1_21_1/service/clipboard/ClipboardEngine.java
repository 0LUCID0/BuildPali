package dev.buildpali.core.platform.fabric.v1_21_1.service.clipboard;

import dev.buildpali.core.logic.clipboard.ClipboardHistory;

import java.util.function.IntSupplier;
import java.util.function.Function;
import dev.buildpali.core.platform.fabric.v1_21_1.command.JobFootprint;
import java.util.ArrayList;
import dev.buildpali.core.logic.edit.operation.AsyncEditSession;
import dev.buildpali.core.platform.fabric.v1_21_1.service.DisplayEdits;
import dev.buildpali.core.platform.fabric.v1_21_1.service.Placement;
import dev.buildpali.core.platform.fabric.v1_21_1.service.brush.BrushExtras;
import dev.buildpali.core.platform.fabric.v1_21_1.service.selection.SelectionService;

import dev.buildpali.api.clipboard.Clipboard;
import dev.buildpali.api.io.WorldAccess;
import dev.buildpali.api.world.Block;
import dev.buildpali.core.logic.clipboard.transform.PasteStamp;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.core.logic.clipboard.ClipboardEntity;
import dev.buildpali.core.logic.clipboard.ClipboardImpl;
import dev.buildpali.core.logic.clipboard.ClipboardMetadataImpl;
import dev.buildpali.core.logic.clipboard.transform.ClipboardTransform;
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
import dev.buildpali.api.region.Region;
import dev.buildpali.core.logic.clipboard.EntityFilter;
import dev.buildpali.core.logic.edit.mask.CompositeMask;
import dev.buildpali.core.logic.edit.mask.Mask;
import dev.buildpali.core.logic.edit.mask.MaskBinding;
import dev.buildpali.core.logic.edit.mask.MaskParser;
import dev.buildpali.api.edit.pattern.Pattern;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;
import java.util.stream.Stream;

/**
 * Real clipboard copy / cut / paste.
 *
 * <p><b>Coordinate convention:</b> blocks are stored relative to the selection's
 * minimum corner, and {@link #paste} places that minimum corner at the target. This
 * matches the convention the ghost-block preview already uses, so what the preview
 * draws and what paste writes line up.</p>
 *
 * <p>Writes go through {@link SessionEditRunner}, so cut and paste land in the undo
 * history like every other edit.</p>
 *
 * <p>Parts: reading the selection ({@link #copy}, {@link #lazyCopy}, {@link #selectionReader}), placing it
 * ({@link #paste}, {@link #pasteWithEntities}), turning the clipboard ({@link #rotate}, {@link #flip}, {@link #scale}),
 * edits of the selection in place ({@link #rotateSelectionInPlace}, {@link #flipSelectionInPlace}, {@link #extrude}).</p>
 */
public final class ClipboardEngine {

    private static final Logger LOGGER = LoggerFactory.getLogger("buildpali-clipboard");
    private static final int DEFAULT_MAX_VOLUME = 200_000;

    private ClipboardEngine() {}

    /** Result of a copy/cut: block count, or a negative code for failure. */
    public static final int ERR_NO_SELECTION = -1;
    public static final int ERR_TOO_LARGE    = -2;
    /** The limits of the player's group forbid it; they have been told which. */
    public static final int REFUSED = -9;

    /** Nothing in the selection matches the mask; the clipboard stays as it was. */
    public static final int ERR_NO_MATCH = -3;

    /**
     * Reads the player's selection into their clipboard.
     *
     * @param cut when true, what was copied is taken out of the world afterwards
     * @param entities which of the entities standing in it go along: copied, or taken out of the world by a cut
     * @param mask only the blocks it matches are copied or cut, or null for all
     * @param fill what a cut leaves behind, or null for air
     * @param biomes whether the box's biomes go along; a cut leaves them in the world too
     * @return blocks captured, a negative {@code ERR_*} code, or 0 when it was refused and the player has been told
     */
    public static int copy(ServerPlayerEntity player, boolean cut, EntityFilter entities, Mask mask, Pattern fill, boolean biomes) {
        if (player == null) return ERR_NO_SELECTION;

        SelectionService sel = BuildPaliCoreFabricMod.getPlayerSelection(player.getUuidAsString());
        if (sel == null || !sel.isComplete()) return ERR_NO_SELECTION;

        BlockPos3i min = sel.getMin();
        BlockPos3i max = sel.getMax();
        if (volumeOf(min, max) > maxVolume()) return ERR_TOO_LARGE;

        Region shape = sel.getActiveRegion();   // non-cuboid selection, or null
        String id = player.getUuidAsString();
        ServerWorld world = (ServerWorld) player.getWorld();
        BlockPos3i stood = from(min, standing(player));
        Supplier<ClipboardImpl> blocks = cellReader(player, min, max, shape, mask);
        Supplier<ClipboardImpl> cells = !biomes ? blocks : () -> {
            ClipboardImpl read = blocks.get();
            read.setBiomes(ClipboardBiomes.read(world, min, max));
            return read;
        };
        // read (and for a cut, cleared) as the player's next job, after the edits issued before this one have written:
        // read at issue, a copy right after a set took the blocks from before the set, and a cut cleared the new ones
        if (!cut) {
            return SessionEditRunner.reading(player, () -> hold(id, cells.get(), stood,
                entities == EntityFilter.OFF ? List.of() : EntityCopies.read(world, min, max, shape, entities)));
        }
        if (entities == EntityFilter.OFF) return cutCells(player, cells, min, stood, fill, List::of);
        if (!SessionEditRunner.allows(player, 0)) return 0;
        List<ClipboardEntity> taken = new ArrayList<>();
        int[] result = {0};
        boolean[] held = {false};
        try (var edit = PlayerWorkQueue.getOrCreate(id).oneEdit("Cut")) {
            SessionEditRunner.click(() -> {
                // before the blocks: a painting whose wall has gone drops
                SessionEditRunner.uncounted(player, () -> {
                    taken.addAll(EntityCopies.take(player, min, max, shape, "Cut entities", entities));
                    return null;
                });
                result[0] = cutCells(player, cells, min, stood, fill, () -> {
                    held[0] = true;
                    return EntityCopies.asNew(taken);
                });
                // a cut that took no blocks (over the group's limit, nothing matched) takes no entities either
                SessionEditRunner.uncounted(player, () -> {
                    if (!held[0]) EntityCopies.place(player, taken, List.of(min), "Cut entities");
                    return null;
                });
            });
            return result[0];
        }
    }

    /** Makes {@code clipboard} the player's; how many blocks it has. With none the one they have stays. */
    private static int hold(String playerId, ClipboardImpl clipboard, BlockPos3i stood, List<ClipboardEntity> entities) {
        if (clipboard.getBlockCount() == 0) return ERR_NO_MATCH;
        clipboard.setEntities(entities);
        clipboard.setCopyPoint(stood);
        BuildPaliCoreFabricMod.setPlayerClipboard(playerId, clipboard);
        ClipboardHistory.push(playerId, clipboard);
        return clipboard.getBlockCount();
    }

    /** The block the player stands in. */
    public static BlockPos3i standing(ServerPlayerEntity player) {
        return BlockPos3i.of((int) Math.floor(player.getX()), (int) Math.floor(player.getY()), (int) Math.floor(player.getZ()));
    }

    /** {@code p} counted from {@code corner}. */
    private static BlockPos3i from(BlockPos3i corner, BlockPos3i p) {
        return BlockPos3i.of(p.getX() - corner.getX(), p.getY() - corner.getY(), p.getZ() - corner.getZ());
    }

    /** Where cell 0, 0, 0 of {@code clipboard} goes for the place its player stood at when copying to come to {@code here}. */
    public static BlockPos3i relativeTo(BlockPos3i here, Clipboard clipboard) {
        BlockPos3i stood = clipboard.getCopyPoint();
        return stood == null ? here : from(stood, here);
    }

    /** Cuts exactly the cells {@code cells} reads: what is not copied stays where it is. */
    private static int cutCells(ServerPlayerEntity player, Supplier<ClipboardImpl> cells, BlockPos3i min, BlockPos3i stood,
                                Pattern fill, Supplier<List<ClipboardEntity>> entities) {
        return SessionEditRunner.applyReading(player, session -> {
            ClipboardImpl clipboard = cells.get();
            if (clipboard.getBlockCount() == 0) return ERR_NO_MATCH;
            Block air = new FabricBlockImpl("minecraft:air");
            clipboard.forEachBySection(min.getX(), min.getY(), min.getZ(), (x, y, z, block, data) -> {
                BlockPos3i p = BlockPos3i.of(x, y, z);
                if (fill == null) session.setBlock(p, air);
                else session.setBlockWithPattern(p, fill);
            });
            // only now: over the group's block limit, the writes have thrown and nothing was cut
            return hold(player.getUuidAsString(), clipboard, stood, entities.get());
        });
    }

    /** Reads min..max each time it is asked: the blocks {@code mask} and the player's //gsmask match, as both are now. */
    private static Supplier<ClipboardImpl> cellReader(ServerPlayerEntity player, BlockPos3i min, BlockPos3i max, Region shape,
                                                      Mask mask) {
        Mask source = globalSourceMask(player);
        Mask keep = mask == null ? source : source == null ? mask : CompositeMask.and(mask, source);
        String id = player.getUuidAsString();
        long seed = SessionEditRunner.seedFor(id);   // one for every read: a lazy copy keeps its random cells
        ServerWorld world = (ServerWorld) player.getWorld();
        return () -> {
            WorldAccess access = new FabricWorldAccess(world);
            return readRegion(access, min, max, shape, MaskBinding.bind(keep, access, min, max, min, id, seed));
        };
    }

    /**
     * FastAsyncWorldEdit's //lazycopy: the selection by reference. Nothing is read now; every
     * paste (or anything else that reads the clipboard) reads the region as it is then, so a
     * lazy copy of a farm pastes the farm as it has grown since.
     *
     * @param mask only the blocks it matches when read, or null for all
     * @return the region's volume, or a negative {@code ERR_*} code
     */
    public static int lazyCopy(ServerPlayerEntity player, Mask mask) {
        if (player == null) return ERR_NO_SELECTION;
        SelectionService sel = BuildPaliCoreFabricMod.getPlayerSelection(player.getUuidAsString());
        if (sel == null || !sel.isComplete()) return ERR_NO_SELECTION;
        BlockPos3i min = sel.getMin(), max = sel.getMax();
        long volume = volumeOf(min, max);
        if (volume > maxVolume()) return ERR_TOO_LARGE;
        Supplier<ClipboardImpl> cells = cellReader(player, min, max, sel.getActiveRegion(), mask);
        BlockPos3i stood = from(min, standing(player));
        inTurn(player, () -> {
            BuildPaliCoreFabricMod.setPlayerClipboard(player.getUuidAsString(),
                new LazyClipboard(cells, stood));
            return 1;
        });
        return (int) volume;
    }

    /**
     * Runs {@code work}, which reads or changes what the player holds, after the edits issued before it: a copy behind a
     * slow edit has not read its blocks yet. Its result, {@link SessionEditRunner#QUEUED} when it has to wait.
     */
    public static int inTurn(ServerPlayerEntity player, IntSupplier work) {
        boolean[] ran = {false};
        int result = PlayerWorkQueue.getOrCreate(player.getUuidAsString())
            .runInTurn(player.getServer(), JobFootprint.NO_BLOCKS, "clipboard", () -> {
                ran[0] = true;
                return work.getAsInt();
            });
        return ran[0] ? result : SessionEditRunner.QUEUED;
    }

    /** Pastes {@code clipboard} entry by entry into {@code session}; how many it set. */
    private static int pasteEntries(Clipboard clipboard, AsyncEditSession session, BlockPos3i target, boolean ignoreAir,
                                    PasteStamp.Landing landing) {
        int[] placed = {0};
        clipboard.streamBlocks().forEach(entry -> {
            BlockPos3i rel = entry.position();
            Block block = entry.block();
            if (rel == null || block == null) return;
            if (isAir(block) && (ignoreAir || landing != null && !landing.clears(rel.getX(), rel.getY(), rel.getZ()))) return;
            session.setBlock(BlockPos3i.of(target.getX() + rel.getX(), target.getY() + rel.getY(),
                target.getZ() + rel.getZ()), block);
            placed[0]++;
        });
        return placed[0];
    }

    /** A clipboard that reads its region each time it is read. */
    private static final class LazyClipboard implements Clipboard {
        private final Supplier<? extends Clipboard> read;
        private final BlockPos3i copyPoint;

        LazyClipboard(Supplier<? extends Clipboard> read, BlockPos3i copyPoint) {
            this.read = read;
            this.copyPoint = copyPoint;
        }

        @Override public BlockPos3i getCopyPoint() { return copyPoint; }

        @Override public ClipboardBounds getBounds() { return read.get().getBounds(); }
        @Override public BlockPos3i getOrigin() { return read.get().getOrigin(); }
        @Override public Clipboard withOrigin(BlockPos3i newOrigin) { return read.get().withOrigin(newOrigin); }
        @Override public ClipboardMetadata getMetadata() { return read.get().getMetadata(); }
        @Override public Stream<ClipboardBlockEntry> streamBlocks() { return read.get().streamBlocks(); }
        @Override public int getBlockCount() { return read.get().getBlockCount(); }
    }

    /**
     * Reads the box selected now, when it is asked: a save behind an edit reads what that edit wrote. Null without a
     * selection, or with one over the volume limit. The player's clipboard stays as it is.
     */
    public static Supplier<Clipboard> selectionReader(ServerPlayerEntity player, EntityFilter entities) {
        if (player == null) return null;
        SelectionService sel = BuildPaliCoreFabricMod.getPlayerSelection(player.getUuidAsString());
        if (sel == null || !sel.isComplete()) return null;
        BlockPos3i min = sel.getMin(), max = sel.getMax();
        if (volumeOf(min, max) > maxVolume()) return null;
        ServerWorld world = (ServerWorld) player.getWorld();
        Region shape = sel.getActiveRegion();
        return () -> {
            ClipboardImpl captured = readRegion(new FabricWorldAccess(world), min, max, shape, null);
            captured.setEntities(EntityCopies.read(world, min, max, shape, entities));
            return captured;
        };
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
        return cellReader(player, min, max, shape, null).get();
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

    /**
     * Region min..max, positions relative to min. Cells outside {@code shape} (a union, intersection or difference of
     * boxes) and those {@code keep} does not match are left out, so a paste leaves what lies there alone.
     */
    private static ClipboardImpl readRegion(WorldAccess access, BlockPos3i min, BlockPos3i max,
                                            Region shape, Mask keep) {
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

    /** The entities {@code clipboard} holds beside its blocks. */
    public static List<ClipboardEntity> entitiesOf(Clipboard clipboard) {
        return clipboard instanceof ClipboardImpl impl ? impl.entities() : List.of();
    }

    /** Turn before computing the corner, so copy points, masks and brush centres follow the stamp. */
    public static Clipboard orient(ServerPlayerEntity player, Clipboard cb, PasteStamp stamp) {
        if (refusal(cb) < 0) return cb;
        if (stamp.rotation() != ClipboardTransform.Rotation.NONE)
            cb = ClipboardTransformService.transformed(player, cb, stamp.rotation(), null);
        if (stamp.flip() != null)
            cb = ClipboardTransformService.transformed(player, cb, ClipboardTransform.Rotation.NONE, stamp.flip());
        return cb;
    }

    public static PasteStamp.Landing landing(ServerPlayerEntity player, Clipboard cb, BlockPos3i target, PasteStamp stamp) {
        if (!stamp.ground()) return new PasteStamp.Landing(target, List.of(), null);
        var floor = new PasteStamp.Floor();
        cb.streamBlocks().forEach(e -> {
            var p = e.position();
            if (!isAir(e.block())) floor.include(p.getX(), p.getY(), p.getZ());
        });
        var world = player.getServerWorld();
        var access = new FabricWorldAccess(world);
        return floor.land(target, access::getBlockSnapshot,
            world.getBottomY(), world.getTopY() - 1, stamp.fillGap());
    }

    public static final int ERR_NO_GROUND = -5;

    /** What a paste did: the clipboard it took (null: none), where it went, and the blocks written or an {@code ERR_*} code. */
    @FunctionalInterface
    public interface PasteReport {
        void accept(Clipboard clipboard, BlockPos3i target, int blocks);
    }

    /**
     * Pastes what {@code which} gives once the player's edits issued before this one are done (a queued copy, turn or
     * load decides it), entities included, to the place {@code where} finds for it. One step to undo.
     */
    public static void pasteInTurn(ServerPlayerEntity player, Supplier<Clipboard> which, Function<Clipboard, BlockPos3i> where,
                                   boolean ignoreAir, PasteReport report) {
        pasteInTurn(player, which, where, ignoreAir, PasteStamp.NONE, report);
    }

    public static void pasteInTurn(ServerPlayerEntity player, Supplier<Clipboard> which, Function<Clipboard, BlockPos3i> where,
                                   boolean ignoreAir, PasteStamp stamp, PasteReport report) {
        PlayerWorkQueue queue = PlayerWorkQueue.getOrCreate(player.getUuidAsString());
        if (queue.isIdle() && !stamp.ground()) {
            Clipboard held = which.get();
            int refused = refusal(held);
            BlockPos3i target = refused < 0 ? null : where.apply(held);
            report.accept(held, target, refused < 0 ? refused : pasteWithEntities(player, held, target, ignoreAir));
            return;
        }
        if (!SessionEditRunner.allows(player, 0)) {
            report.accept(null, null, REFUSED);
            return;
        }
        Clipboard[] taken = {null};
        BlockPos3i[] at = {null};
        try (var edit = queue.oneEdit("Paste")) {
            SessionEditRunner.apply(player, session -> {
                Clipboard held = which.get();
                int refused = refusal(held);
                if (refused < 0) {
                    report.accept(held, null, refused);
                    return;
                }
                var landing = landing(player, held, where.apply(held), stamp);
                if (landing == null) {
                    report.accept(held, null, ERR_NO_GROUND);
                    return;
                }
                at[0] = landing.corner();
                int blocks = stamp.ground() ? pasteEntries(held, session, at[0], ignoreAir, landing)
                    : fill(held, session, at[0], ignoreAir);
                for (var support : landing.supports()) {
                    // Repeat the ground's state only, never a container's contents.
                    Block material = new FabricBlockImpl(support.material().getId(), support.material().getProperties());
                    for (int y = support.from(); y < support.until(); y++) {
                        session.setBlock(BlockPos3i.of(at[0].getX() + support.x(), y, at[0].getZ() + support.z()), material);
                        blocks++;
                    }
                }
                taken[0] = held;   // only now: over the block limit, fill has thrown and no entity may come either
                report.accept(held, at[0], blocks);
            });
            // after the blocks: a painting needs its wall
            SessionEditRunner.inOrder(player, () -> {
                if (taken[0] != null) placeEntities(player, taken[0], at[0]);
                return null;
            });
        }
    }

    /**
     * {@code clipboard} for a paste of some of it: only the blocks {@code mask} matches (null: all), read in the clipboard
     * itself, and its biomes only when asked for.
     */
    public static Clipboard part(ServerPlayerEntity player, Clipboard clipboard, Mask mask, boolean biomes) {
        if (clipboard == null || clipboard.getBlockCount() == 0) return clipboard;
        if (mask == null && (biomes || ClipboardBiomes.of(clipboard) == null)) return clipboard;
        Map<BlockPos3i, Block> cells = new HashMap<>();
        clipboard.streamBlocks().forEach(e -> cells.put(e.position(), e.block()));
        BlockPos3i min = clipboard.getBounds().getMin(), max = clipboard.getBounds().getMax();
        Block air = new FabricBlockImpl("minecraft:air");
        WorldAccess inside = new WorldAccess() {
            @Override public Block getBlock(BlockPos3i p) { return cells.getOrDefault(p, air); }
            @Override public void setBlock(BlockPos3i p, Block b) { }
            @Override public String getWorldName() { return "clipboard"; }
            @Override public void flush() { }
        };
        String id = player.getUuidAsString();
        Mask keep = MaskBinding.bind(mask, inside, min, max, min, id, SessionEditRunner.seedFor(id));
        ClipboardImpl out = new ClipboardImpl(clipboard.getMetadata());
        clipboard.streamBlocks().forEach(e -> {
            if (keep == null || keep.test(e.position(), e.block().getId())) out.set(e.position(), e.block(), e.entityData());
        });
        out.carryOver(clipboard);
        if (biomes) out.setBiomeBox(clipboard.getBounds());
        else out.setBiomes(null);
        return out;
    }

    /** Why {@code clipboard} can't be pasted ({@code ERR_*}), or 0. */
    private static int refusal(Clipboard clipboard) {
        if (clipboard == null || clipboard.getBlockCount() == 0) return ERR_NO_SELECTION;
        return clipboard.getBlockCount() > maxVolume() ? ERR_TOO_LARGE : 0;
    }

    /** The clipboard's biomes and entities, after its blocks. */
    private static void placeEntities(ServerPlayerEntity player, Clipboard clipboard, BlockPos3i target) {
        ClipboardBiomes.paste(player, clipboard, target);
        List<ClipboardEntity> entities = entitiesOf(clipboard);
        int coming = EntityCopies.count(entities);
        if (coming > DisplayEdits.MAX_ROTATED_DISPLAYS) {
            player.sendMessage(BuildPaliCoreFabricMod.msg("msg.entity.too_many", "count", coming, "max", DisplayEdits.MAX_ROTATED_DISPLAYS));
        } else if (coming > 0) {
            EntityCopies.place(player, EntityCopies.allowed(player, entities), List.of(target), "Paste entities");
        }
    }

    /** {@link #paste(ServerPlayerEntity, Clipboard, BlockPos3i, boolean)} with the clipboard's entities, one step to undo. */
    public static int pasteWithEntities(ServerPlayerEntity player, Clipboard clipboard, BlockPos3i target, boolean ignoreAir) {
        if (player == null || (entitiesOf(clipboard).isEmpty() && ClipboardBiomes.of(clipboard) == null)) {
            return paste(player, clipboard, target, ignoreAir);
        }
        try (var edit = PlayerWorkQueue.getOrCreate(player.getUuidAsString()).oneEdit("Paste")) {
            int[] placed = {0};
            int n = paste(player, clipboard, target, ignoreAir, placed);
            if (n < 0) return n;
            // after the blocks: a painting needs its wall
            SessionEditRunner.inOrder(player, () -> {
                if (placed[0] >= 0) placeEntities(player, clipboard, target);
                return null;
            });
            return n;
        }
    }

    /** Pastes {@code clipboard} (not necessarily the player's current one) with its offsets from {@code target}. */
    public static int paste(ServerPlayerEntity player, Clipboard clipboard, BlockPos3i target, boolean ignoreAir) {
        return paste(player, clipboard, target, ignoreAir, new int[1]);
    }

    /** {@code placed} gets the blocks written, or {@link #REFUSED}, once the paste's turn has come. */
    private static int paste(ServerPlayerEntity player, Clipboard clipboard, BlockPos3i target, boolean ignoreAir, int[] placed) {
        if (player == null || target == null) return ERR_NO_SELECTION;
        int refused = refusal(clipboard);
        if (refused < 0) return refused;
        if (!SessionEditRunner.allows(player, 0)) return REFUSED;
        SessionEditRunner.apply(player, session -> {
            placed[0] = REFUSED;   // stays so when fill throws
            placed[0] = fill(clipboard, session, target, ignoreAir);
        });
        return placed[0];
    }

    /** Writes {@code clipboard} at {@code target}, a section at a time where it can: the writer takes whole sections in one go. */
    private static int fill(Clipboard clipboard, AsyncEditSession session, BlockPos3i target, boolean ignoreAir) {
        if (!(clipboard instanceof ClipboardImpl impl)) return pasteEntries(clipboard, session, target, ignoreAir, null);
        int dense = impl.submitDenseToSession(
            target.getX(), target.getY(), target.getZ(), ignoreAir, ClipboardEngine::isAir, session);
        if (dense >= 0) return dense;
        int[] placed = {0};
        impl.forEachBySection(target.getX(), target.getY(), target.getZ(), (x, y, z, block, data) -> {
            if (block == null || (ignoreAir && isAir(block))) return;
            session.setBlock(BlockPos3i.of(x, y, z), block);
            placed[0]++;
        });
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
