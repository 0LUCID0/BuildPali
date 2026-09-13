package dev.buildpali.core.platform.fabric.v1_21_1.service;

import dev.buildpali.api.clipboard.Clipboard;
import dev.buildpali.api.io.WorldAccess;
import dev.buildpali.api.world.Block;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.core.logic.clipboard.ClipboardImpl;
import dev.buildpali.core.logic.clipboard.ClipboardIOImpl;
import dev.buildpali.core.logic.clipboard.transform.ClipboardTransform;
import dev.buildpali.core.logic.clipboard.transform.ClipboardTransformAdapters;
import dev.buildpali.core.platform.fabric.v1_21_1.BuildPaliCoreFabricMod;
import dev.buildpali.core.platform.fabric.v1_21_1.command.executor.SessionEditRunner;
import dev.buildpali.core.platform.fabric.v1_21_1.io.FabricWorldAccess;
import dev.buildpali.core.platform.fabric.v1_21_1.world.FabricBlockImpl;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;

import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Real clipboard copy / cut / paste.
 *
 * <p>The surrounding scaffolding ({@link ClipboardImpl}, {@code ServerClipboardHandler},
 * the {@code /bp clip} command tree) existed, but nothing ever read the world into a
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

    private static final Logger LOGGER = Logger.getLogger(ClipboardEngine.class.getName());
    private static final int DEFAULT_MAX_VOLUME = 200_000;

    private ClipboardEngine() {}

    /** Result of a copy/cut: block count, or a negative code for failure. */
    public static final int ERR_NO_SELECTION = -1;
    public static final int ERR_TOO_LARGE    = -2;

    /**
     * Reads the player's selection into their clipboard.
     *
     * @param cut when true, the source region is cleared to air afterwards
     * @return blocks captured, or a negative {@code ERR_*} code
     */
    public static int copy(ServerPlayerEntity player, boolean cut) {
        return copyInternal(player, cut, true);
    }

    /**
     * @param recordHistory false for copies made internally (e.g. by an in-place
     *                      rotate), which restore the user's clipboard afterwards
     *                      and must not leave a phantom entry in their history
     */
    private static int copyInternal(ServerPlayerEntity player, boolean cut, boolean recordHistory) {
        if (player == null) return ERR_NO_SELECTION;

        SelectionService sel = BuildPaliCoreFabricMod.getPlayerSelection(player.getUuidAsString());
        if (sel == null || !sel.isComplete()) return ERR_NO_SELECTION;

        BlockPos3i min = sel.getMin();
        BlockPos3i max = sel.getMax();
        if (volumeOf(min, max) > maxVolume()) return ERR_TOO_LARGE;

        dev.buildpali.api.region.Region shape = sel.getActiveRegion();   // non-cuboid selection, or null
        dev.buildpali.core.logic.edit.mask.Mask keep = globalSourceMask(player);
        Clipboard clipboard = readRegion((ServerWorld) player.getWorld(), min, max, shape, keep);
        int captured = clipboard.getBlockCount();

        BuildPaliCoreFabricMod.setPlayerClipboard(player.getUuidAsString(), clipboard);
        if (recordHistory) ClipboardHistory.push(player.getUuidAsString(), clipboard);

        if (cut) {
            final BlockPos3i cmin = min, cmax = max;
            WorldAccess access = keep == null ? null : new FabricWorldAccess((ServerWorld) player.getWorld());
            SessionEditRunner.apply(player, session -> {
                Block air = new FabricBlockImpl("minecraft:air");
                for (int x = cmin.getX(); x <= cmax.getX(); x++)
                    for (int y = cmin.getY(); y <= cmax.getY(); y++)
                        for (int z = cmin.getZ(); z <= cmax.getZ(); z++) {
                            BlockPos3i p = BlockPos3i.of(x, y, z);
                            if (shape != null && !shape.contains(p)) continue;
                            // with a //gsmask, only what was copied is cut
                            if (keep != null) {
                                Block b = access.getBlock(p);
                                if (b == null || !keep.test(p, b.getId())) continue;
                            }
                            session.setBlock(p, air);
                        }
            });
        }
        return captured;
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
        dev.buildpali.api.region.Region shape = sel.getActiveRegion();
        BuildPaliCoreFabricMod.setPlayerClipboard(player.getUuidAsString(),
            new LazyClipboard(() -> readRegion(world, min, max, shape)));
        return (int) volume;
    }

    /** A clipboard that reads its region each time it is read. */
    private static final class LazyClipboard implements Clipboard {
        private final java.util.function.Supplier<Clipboard> read;

        LazyClipboard(java.util.function.Supplier<Clipboard> read) {
            this.read = read;
        }

        @Override public dev.buildpali.api.clipboard.ClipboardBounds getBounds() { return read.get().getBounds(); }
        @Override public BlockPos3i getOrigin() { return read.get().getOrigin(); }
        @Override public Clipboard withOrigin(BlockPos3i newOrigin) { return read.get().withOrigin(newOrigin); }
        @Override public dev.buildpali.api.clipboard.ClipboardMetadata getMetadata() { return read.get().getMetadata(); }
        @Override public java.util.stream.Stream<dev.buildpali.api.clipboard.ClipboardBlockEntry> streamBlocks() { return read.get().streamBlocks(); }
        @Override public int getBlockCount() { return read.get().getBlockCount(); }
    }

    /**
     * The player's selection as a clipboard, <em>without</em> touching their
     * clipboard or its history — for saving a selection straight to a blueprint.
     *
     * @return the captured region, or null with no complete selection / too large
     */
    public static Clipboard captureSelection(ServerPlayerEntity player) {
        if (player == null) return null;
        SelectionService sel = BuildPaliCoreFabricMod.getPlayerSelection(player.getUuidAsString());
        if (sel == null || !sel.isComplete()) return null;
        if (volumeOf(sel.getMin(), sel.getMax()) > maxVolume()) return null;
        return readRegion(player, sel.getMin(), sel.getMax(), sel.getActiveRegion());
    }

    /**
     * Region min..max, positions relative to min. With {@code shape} (a union /
     * intersection / difference of boxes), cells outside it are left out, so a paste
     * doesn't overwrite what lay in the gaps.
     */
    private static Clipboard readRegion(ServerPlayerEntity player, BlockPos3i min, BlockPos3i max,
                                        dev.buildpali.api.region.Region shape) {
        return readRegion((ServerWorld) player.getWorld(), min, max, shape);
    }

    private static Clipboard readRegion(ServerWorld world, BlockPos3i min, BlockPos3i max,
                                        dev.buildpali.api.region.Region shape) {
        return readRegion(world, min, max, shape, null);
    }

    /**
     * FastAsyncWorldEdit's //gsmask on a copy: only the blocks it matches are copied, so a paste
     * leaves the rest of its box alone. Null without one (or with one that won't parse).
     */
    private static dev.buildpali.core.logic.edit.mask.Mask globalSourceMask(ServerPlayerEntity player) {
        String expr = BrushExtras.globalSourceMask(player.getUuidAsString());
        if (expr == null) return null;
        try {
            return dev.buildpali.core.logic.edit.mask.MaskParser.parse(expr);
        } catch (Exception e) {
            return null;
        }
    }

    private static Clipboard readRegion(ServerWorld world, BlockPos3i min, BlockPos3i max,
                                        dev.buildpali.api.region.Region shape, dev.buildpali.core.logic.edit.mask.Mask keep) {
        WorldAccess access = new FabricWorldAccess(world);
        if (keep != null) dev.buildpali.core.logic.edit.mask.MaskBinding.bind(keep, access, min, max);
        ClipboardImpl clipboard = new ClipboardImpl(new ClipboardIOImpl.ClipboardMetadataImpl());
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

        // after /bp schem loadall, one of the loaded clipboards at random
        return paste(player, ClipboardPool.forPaste(player.getUuidAsString()), target, ignoreAir);
    }

    /** Pastes {@code clipboard} (not necessarily the player's current one) with its offsets from {@code target}. */
    public static int paste(ServerPlayerEntity player, Clipboard clipboard, BlockPos3i target, boolean ignoreAir) {
        if (player == null || target == null) return ERR_NO_SELECTION;
        if (clipboard == null || clipboard.getBlockCount() == 0) return ERR_NO_SELECTION;
        if (clipboard.getBlockCount() > maxVolume()) return ERR_TOO_LARGE;

        final int[] placed = {0};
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
        return recorded(player, transform(player, degrees, null));
    }

    /** Flips the held clipboard across {@code axis} ("x", "y" or "z"). */
    public static int flip(ServerPlayerEntity player, String axis) {
        return recorded(player, transform(player, 0, axis == null ? "x" : axis));
    }

    /** Most blocks a scaled clipboard may hold. */
    public static final int MAX_SCALED_BLOCKS = 2_000_000;

    /**
     * Scales the held clipboard by {@code factor} (0.25 to 4; Axiom's Rotate/Scale Placement),
     * nearest block: 2 makes every block a 2x2x2 of itself, 0.5 keeps every other one. States
     * (stair facing...) are kept. Scaling up gives a block's data (chest contents, sign text) to
     * one of its copies only, so nothing is duplicated.
     *
     * @return blocks in the scaled clipboard, or a negative {@code ERR_*} code
     */
    public static int scale(ServerPlayerEntity player, double factor) {
        if (player == null) return ERR_NO_SELECTION;
        Clipboard current = BuildPaliCoreFabricMod.getPlayerClipboard(player.getUuidAsString());
        if (current == null || current.getBlockCount() == 0) return ERR_NO_SELECTION;
        double f = Math.max(0.25, Math.min(4.0, factor));
        BlockPos3i min = current.getBounds().getMin(), max = current.getBounds().getMax();
        int w = max.getX() - min.getX() + 1, h = max.getY() - min.getY() + 1, l = max.getZ() - min.getZ() + 1;
        int nw = Math.max(1, (int) Math.round(w * f)), nh = Math.max(1, (int) Math.round(h * f)), nl = Math.max(1, (int) Math.round(l * f));
        if ((long) nw * nh * nl > MAX_SCALED_BLOCKS) return ERR_NO_SELECTION;
        java.util.Map<BlockPos3i, Block> src = new java.util.HashMap<>();
        current.streamBlocks().forEach(e -> src.put(BlockPos3i.of(e.position().getX() - min.getX(),
            e.position().getY() - min.getY(), e.position().getZ() - min.getZ()), e.block()));
        java.util.Set<BlockPos3i> dataGiven = new java.util.HashSet<>();
        ClipboardImpl out = new ClipboardImpl(new ClipboardIOImpl.ClipboardMetadataImpl());
        int n = 0;
        for (int y = 0; y < nh; y++) {
            for (int z = 0; z < nl; z++) {
                for (int x = 0; x < nw; x++) {
                    BlockPos3i from = BlockPos3i.of(Math.min(w - 1, (int) (x / f)), Math.min(h - 1, (int) (y / f)), Math.min(l - 1, (int) (z / f)));
                    Block b = src.get(from);
                    if (b == null) continue;
                    net.minecraft.nbt.NbtCompound nbt =
                        dev.buildpali.core.platform.fabric.v1_21_1.world.FabricBlockStates.blockEntityNbt(b);
                    if (nbt != null && !dataGiven.add(from)) {
                        b = new FabricBlockImpl(b.getId(), b.getProperties());   // a copy without the contents
                    }
                    out.set(BlockPos3i.of(x, y, z), b, null);
                    n++;
                }
            }
        }
        BuildPaliCoreFabricMod.setPlayerClipboard(player.getUuidAsString(), out);
        return recorded(player, n);
    }

    /** Pushes the now-current clipboard into history when a transform succeeded. */
    private static int recorded(ServerPlayerEntity player, int result) {
        if (result >= 0 && player != null) {
            Clipboard cb = BuildPaliCoreFabricMod.getPlayerClipboard(player.getUuidAsString());
            if (cb != null) ClipboardHistory.push(player.getUuidAsString(), cb);
        }
        return result;
    }

    private static int transform(ServerPlayerEntity player, int degrees, String flipAxis) {
        if (player == null) return ERR_NO_SELECTION;
        Clipboard current = BuildPaliCoreFabricMod.getPlayerClipboard(player.getUuidAsString());
        if (current == null || current.getBlockCount() == 0) return ERR_NO_SELECTION;

        try {
            ClipboardTransformAdapters.ApiClipboardData source =
                new ClipboardTransformAdapters.ApiClipboardData(current);

            ClipboardTransform.ClipboardData result;
            ClipboardTransform.FlipAxis axis = flipAxis != null ? parseFlipAxis(flipAxis) : null;
            ClipboardTransform.Rotation rotation = ClipboardTransform.Rotation.fromDegrees(degrees);
            if (axis != null) {
                result = ClipboardTransform.flip(source, axis,
                        dev.buildpali.core.platform.fabric.v1_21_1.world.MinecraftStateTransformer.INSTANCE);
            } else {
                result = ClipboardTransform.rotate(source, rotation,
                        dev.buildpali.core.platform.fabric.v1_21_1.world.MinecraftStateTransformer.INSTANCE);
            }

            // Block-entity data (chest contents, sign text) travels beside the states, so move
            // it to the cell its block lands in; rebuilding from state strings alone emptied it.
            BlockPos3i min = current.getBounds().getMin();
            int w = source.getWidth(), h = source.getHeight(), l = source.getLength();
            java.util.Map<BlockPos3i, net.minecraft.nbt.NbtCompound> dataAt = new java.util.HashMap<>();
            current.streamBlocks().forEach(e -> {
                net.minecraft.nbt.NbtCompound nbt =
                    dev.buildpali.core.platform.fabric.v1_21_1.world.FabricBlockStates.blockEntityNbt(e.block());
                if (nbt == null) return;
                int x = e.position().getX() - min.getX();
                int y = e.position().getY() - min.getY();
                int z = e.position().getZ() - min.getZ();
                int[] d = axis != null
                    ? ClipboardTransform.flippedPosition(x, y, z, w, h, l, axis)
                    : ClipboardTransform.rotatedPosition(x, y, z, w, l, rotation);
                dataAt.put(BlockPos3i.of(d[0], d[1], d[2]), nbt);
            });

            ClipboardImpl out = new ClipboardImpl(new ClipboardIOImpl.ClipboardMetadataImpl());
            int n = 0;
            for (int y = 0; y < result.getHeight(); y++) {
                for (int z = 0; z < result.getLength(); z++) {
                    for (int x = 0; x < result.getWidth(); x++) {
                        String state = result.getBlock(x, y, z);
                        if (state == null) continue;
                        ClipboardTransformAdapters.ParsedState parsed =
                            ClipboardTransformAdapters.parseBlockState(state);
                        BlockPos3i pos = BlockPos3i.of(x, y, z);
                        net.minecraft.nbt.NbtCompound nbt = dataAt.get(pos);
                        Block b = nbt != null
                            ? new dev.buildpali.core.platform.fabric.v1_21_1.io.PlatformBlock(parsed.id, parsed.properties, nbt)
                            : new FabricBlockImpl(parsed.id, parsed.properties);
                        out.set(pos, b, null);
                        n++;
                    }
                }
            }
            BuildPaliCoreFabricMod.setPlayerClipboard(player.getUuidAsString(), out);
            return n;
        } catch (Exception e) {
            LOGGER.log(Level.WARNING, "clipboard transform failed", e);
            return ERR_NO_SELECTION;
        }
    }

    /**
     * Rotates the <em>selection itself</em> in the world, about its own centre —
     * what a rotation gizmo does, as opposed to {@link #rotate}, which only
     * transforms the clipboard. The player's clipboard is left as it was.
     *
     * @return blocks written, or a negative {@code ERR_*} code
     */
    public static int rotateSelectionInPlace(ServerPlayerEntity player, int degrees) {
        return transformSelectionInPlace(player, degrees, null);
    }

    /** Mirrors the selection in place across {@code axis} ("x", "y" or "z"). */
    public static int flipSelectionInPlace(ServerPlayerEntity player, String axis) {
        return transformSelectionInPlace(player, 0, axis == null ? "x" : axis);
    }

    private static int transformSelectionInPlace(ServerPlayerEntity player, int degrees, String flipAxis) {
        if (player == null) return ERR_NO_SELECTION;
        String id = player.getUuidAsString();
        SelectionService sel = BuildPaliCoreFabricMod.getPlayerSelection(id);
        if (sel == null || !sel.isComplete()) return ERR_NO_SELECTION;
        BlockPos3i min = sel.getMin();
        BlockPos3i max = sel.getMax();

        // Reuse copy + the tested ClipboardTransform, but don't leave the
        // player's clipboard clobbered by a gizmo gesture.
        Clipboard previous = BuildPaliCoreFabricMod.getPlayerClipboard(id);
        Clipboard transformed;
        try {
            int captured = copyInternal(player, false, false);
            if (captured < 0) return captured;
            int t = transform(player, degrees, flipAxis);
            if (t < 0) return t;
            transformed = BuildPaliCoreFabricMod.getPlayerClipboard(id);
        } finally {
            BuildPaliCoreFabricMod.setPlayerClipboard(id, previous);
        }
        if (transformed == null) return ERR_NO_SELECTION;

        // Extents of the result (rotating 90/270 swaps the X and Z sizes).
        int[] ext = {0, 0, 0};
        transformed.streamBlocks().forEach(e -> {
            BlockPos3i p = e.position();
            if (p == null) return;
            ext[0] = Math.max(ext[0], p.getX());
            ext[1] = Math.max(ext[1], p.getY());
            ext[2] = Math.max(ext[2], p.getZ());
        });
        int srcW = max.getX() - min.getX(), srcL = max.getZ() - min.getZ();
        // Keep the centre fixed: shift the new min by half the change in extent.
        BlockPos3i newMin = BlockPos3i.of(
                min.getX() + Math.floorDiv(srcW - ext[0], 2),
                min.getY(),
                min.getZ() + Math.floorDiv(srcL - ext[2], 2));

        // Final state per cell: the old footprint becomes air, then the result
        // overwrites wherever it lands. One write per cell, so there is no
        // dependency on the edit buffer's flush order, and undo records a
        // single change per position.
        java.util.Map<BlockPos3i, Block> finalState = new java.util.LinkedHashMap<>();
        Block air = new FabricBlockImpl("minecraft:air");
        for (int x = min.getX(); x <= max.getX(); x++)
            for (int y = min.getY(); y <= max.getY(); y++)
                for (int z = min.getZ(); z <= max.getZ(); z++)
                    finalState.put(BlockPos3i.of(x, y, z), air);
        transformed.streamBlocks().forEach(e -> {
            BlockPos3i rel = e.position();
            if (rel == null || e.block() == null) return;
            finalState.put(BlockPos3i.of(newMin.getX() + rel.getX(),
                                         newMin.getY() + rel.getY(),
                                         newMin.getZ() + rel.getZ()), e.block());
        });
        SessionEditRunner.apply(player, session -> finalState.forEach(session::setBlock));

        // Move the selection box onto the result so the gizmo stays on the object.
        BuildPaliCoreFabricMod.setPlayerPos1(id, newMin);
        BuildPaliCoreFabricMod.setPlayerPos2(id, BlockPos3i.of(
                newMin.getX() + ext[0], newMin.getY() + ext[1], newMin.getZ() + ext[2]));
        return finalState.size();
    }

    // -------------------------------------------------------------- extrude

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
        if (player == null || amount == 0) return ERR_NO_SELECTION;
        String id = player.getUuidAsString();
        SelectionService sel = BuildPaliCoreFabricMod.getPlayerSelection(id);
        if (sel == null || !sel.isComplete()) return ERR_NO_SELECTION;
        int[] d = directionVector(direction);
        if (d == null) return ERR_NO_SELECTION;

        BlockPos3i min = sel.getMin(), max = sel.getMax();
        int axis = d[0] != 0 ? 0 : d[1] != 0 ? 1 : 2;
        int sign = d[0] + d[1] + d[2];
        int[] lo = {min.getX(), min.getY(), min.getZ()};
        int[] hi = {max.getX(), max.getY(), max.getZ()};
        int faceCoord = sign > 0 ? hi[axis] : lo[axis];
        int span = hi[axis] - lo[axis] + 1;

        ServerWorld world = (ServerWorld) player.getWorld();
        WorldAccess access = new FabricWorldAccess(world);
        java.util.Map<BlockPos3i, Block> finalState = new java.util.LinkedHashMap<>();

        if (amount > 0) {
            // Replicate the face layer outward.
            for (int a = lo[(axis + 1) % 3]; a <= hi[(axis + 1) % 3]; a++) {
                for (int b = lo[(axis + 2) % 3]; b <= hi[(axis + 2) % 3]; b++) {
                    int[] c = new int[3];
                    c[axis] = faceCoord; c[(axis + 1) % 3] = a; c[(axis + 2) % 3] = b;
                    Block block = access.getBlock(BlockPos3i.of(c[0], c[1], c[2]));
                    if (block == null || isAir(block)) continue;
                    for (int i = 1; i <= amount; i++) {
                        finalState.put(BlockPos3i.of(c[0] + d[0] * i, c[1] + d[1] * i, c[2] + d[2] * i), block);
                    }
                }
            }
            if (sign > 0) hi[axis] += amount; else lo[axis] -= amount;
        } else {
            // Carve inward, never past the opposite face.
            int layers = Math.min(-amount, span);
            Block air = new FabricBlockImpl("minecraft:air");
            for (int i = 0; i < layers; i++) {
                int layer = faceCoord - sign * i;
                for (int a = lo[(axis + 1) % 3]; a <= hi[(axis + 1) % 3]; a++) {
                    for (int b = lo[(axis + 2) % 3]; b <= hi[(axis + 2) % 3]; b++) {
                        int[] c = new int[3];
                        c[axis] = layer; c[(axis + 1) % 3] = a; c[(axis + 2) % 3] = b;
                        finalState.put(BlockPos3i.of(c[0], c[1], c[2]), air);
                    }
                }
            }
            if (layers < span) {
                if (sign > 0) hi[axis] -= layers; else lo[axis] += layers;
            }
        }
        if (finalState.isEmpty()) return 0;

        SessionEditRunner.apply(player, session -> finalState.forEach(session::setBlock));
        BuildPaliCoreFabricMod.setPlayerPos1(id, BlockPos3i.of(lo[0], lo[1], lo[2]));
        BuildPaliCoreFabricMod.setPlayerPos2(id, BlockPos3i.of(hi[0], hi[1], hi[2]));
        return finalState.size();
    }

    private static int[] directionVector(String dir) {
        if (dir == null) return null;
        switch (dir.toLowerCase(java.util.Locale.ROOT)) {
            case "east":  case "e": case "+x": return new int[]{1, 0, 0};
            case "west":  case "w": case "-x": return new int[]{-1, 0, 0};
            case "up":    case "u": case "+y": return new int[]{0, 1, 0};
            case "down":  case "d": case "-y": return new int[]{0, -1, 0};
            case "south": case "s": case "+z": return new int[]{0, 0, 1};
            case "north": case "n": case "-z": return new int[]{0, 0, -1};
            default: return null;
        }
    }

    // ------------------------------------------------------------ apply ops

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
        Clipboard cb = held(player);
        if (cb == null) return ERR_NO_SELECTION;
        int t = Math.max(1, thickness);

        int[] ext = extents(cb);
        int w = ext[0] + 1, h = ext[1] + 1, l = ext[2] + 1;
        // Grid padded by one cell on every side so "outside" can surround it.
        int pw = w + 2, ph = h + 2, pl = l + 2;
        boolean[] solid = new boolean[pw * ph * pl];
        java.util.Map<BlockPos3i, Block> blocks = new java.util.HashMap<>();
        cb.streamBlocks().forEach(e -> {
            BlockPos3i p = e.position();
            if (p == null || e.block() == null) return;
            blocks.put(p, e.block());
            if (!isAir(e.block())) solid[idx(p.getX() + 1, p.getY() + 1, p.getZ() + 1, pw, ph)] = true;
        });

        // 1) Flood the outside air from a padded corner.
        int[] depth = new int[pw * ph * pl];
        java.util.Arrays.fill(depth, -1);
        java.util.ArrayDeque<int[]> q = new java.util.ArrayDeque<>();
        depth[idx(0, 0, 0, pw, ph)] = 0;
        q.add(new int[]{0, 0, 0});
        int[][] dirs = {{1,0,0},{-1,0,0},{0,1,0},{0,-1,0},{0,0,1},{0,0,-1}};
        java.util.List<int[]> outside = new java.util.ArrayList<>();
        while (!q.isEmpty()) {
            int[] c = q.poll();
            outside.add(c);
            for (int[] d : dirs) {
                int x = c[0] + d[0], y = c[1] + d[1], z = c[2] + d[2];
                if (x < 0 || y < 0 || z < 0 || x >= pw || y >= ph || z >= pl) continue;
                int i = idx(x, y, z, pw, ph);
                if (depth[i] != -1 || solid[i]) continue;
                depth[i] = 0;
                q.add(new int[]{x, y, z});
            }
        }

        // 2) Multi-source BFS from outside air into solid, up to thickness t.
        q.addAll(outside);
        while (!q.isEmpty()) {
            int[] c = q.poll();
            int dc = depth[idx(c[0], c[1], c[2], pw, ph)];
            if (dc >= t) continue;
            for (int[] d : dirs) {
                int x = c[0] + d[0], y = c[1] + d[1], z = c[2] + d[2];
                if (x < 0 || y < 0 || z < 0 || x >= pw || y >= ph || z >= pl) continue;
                int i = idx(x, y, z, pw, ph);
                if (depth[i] != -1 || !solid[i]) continue;
                depth[i] = dc + 1;
                q.add(new int[]{x, y, z});
            }
        }

        // 3) Solid cells the shell BFS never reached are interior: clear them.
        ClipboardImpl out = new ClipboardImpl(new ClipboardIOImpl.ClipboardMetadataImpl());
        Block air = new FabricBlockImpl("minecraft:air");
        int cleared = 0;
        for (java.util.Map.Entry<BlockPos3i, Block> e : blocks.entrySet()) {
            BlockPos3i p = e.getKey();
            int i = idx(p.getX() + 1, p.getY() + 1, p.getZ() + 1, pw, ph);
            if (solid[i] && depth[i] == -1) {
                out.set(p, air, null);
                cleared++;
            } else {
                out.set(p, e.getValue(), null);
            }
        }
        replaceHeld(player, out);
        return cleared;
    }

    /**
     * WorldEdit {@code //center} semantics on the held clipboard: sets the
     * centre cell of each axis — two cells where that axis has even length —
     * so up to eight blocks, drawn from {@code patternExpr}.
     *
     * @return blocks set, or a negative {@code ERR_*} code
     */
    public static int applyCenter(ServerPlayerEntity player, String patternExpr) {
        Clipboard cb = held(player);
        if (cb == null) return ERR_NO_SELECTION;
        dev.buildpali.api.edit.pattern.Pattern pattern;
        try {
            pattern = dev.buildpali.core.logic.edit.pattern.PatternParser.parse(
                patternExpr,
                dev.buildpali.core.platform.fabric.v1_21_1.command.executor.ShapeBlockResolver::resolveBlock);
        } catch (Exception e) {
            return ERR_NO_SELECTION;
        }

        int[] ext = extents(cb);
        int[] xs = centres(ext[0] + 1), ys = centres(ext[1] + 1), zs = centres(ext[2] + 1);
        java.util.Set<BlockPos3i> centre = new java.util.HashSet<>();
        for (int x : xs) for (int y : ys) for (int z : zs) centre.add(BlockPos3i.of(x, y, z));

        ClipboardImpl out = new ClipboardImpl(new ClipboardIOImpl.ClipboardMetadataImpl());
        java.util.Set<BlockPos3i> written = new java.util.HashSet<>();
        int set = 0;
        for (java.util.Iterator<dev.buildpali.api.clipboard.ClipboardBlockEntry> it =
                cb.streamBlocks().iterator(); it.hasNext(); ) {
            dev.buildpali.api.clipboard.ClipboardBlockEntry e = it.next();
            BlockPos3i p = e.position();
            if (p == null) continue;
            written.add(p);
            if (centre.contains(p)) {
                Block chosen = pattern.apply(null, p, e.block());
                out.set(p, chosen != null ? chosen : e.block(), null);
                set++;
            } else if (e.block() != null) {
                out.set(p, e.block(), null);
            }
        }
        // Centre cells the clipboard held no entry for (sparse clipboards).
        for (BlockPos3i p : centre) {
            if (written.contains(p)) continue;
            Block chosen = pattern.apply(null, p, null);
            if (chosen != null) { out.set(p, chosen, null); set++; }
        }
        replaceHeld(player, out);
        return set;
    }

    /** 1 centre index for odd length, 2 for even. */
    private static int[] centres(int n) {
        return (n % 2 == 1) ? new int[]{n / 2} : new int[]{n / 2 - 1, n / 2};
    }

    private static Clipboard held(ServerPlayerEntity player) {
        if (player == null) return null;
        Clipboard cb = BuildPaliCoreFabricMod.getPlayerClipboard(player.getUuidAsString());
        return (cb == null || cb.getBlockCount() == 0) ? null : cb;
    }

    /** Replaces the held clipboard with a derived one and records it in history. */
    private static void replaceHeld(ServerPlayerEntity player, Clipboard next) {
        BuildPaliCoreFabricMod.setPlayerClipboard(player.getUuidAsString(), next);
        ClipboardHistory.push(player.getUuidAsString(), next);
    }

    private static int[] extents(Clipboard cb) {
        int[] ext = {0, 0, 0};
        cb.streamBlocks().forEach(e -> {
            BlockPos3i p = e.position();
            if (p == null) return;
            ext[0] = Math.max(ext[0], p.getX());
            ext[1] = Math.max(ext[1], p.getY());
            ext[2] = Math.max(ext[2], p.getZ());
        });
        return ext;
    }

    private static int idx(int x, int y, int z, int w, int h) {
        return x + w * (y + h * z);
    }

    private static ClipboardTransform.FlipAxis parseFlipAxis(String axis) {
        switch (axis.toLowerCase(java.util.Locale.ROOT)) {
            case "y": case "up": case "down":            return ClipboardTransform.FlipAxis.Y;
            case "z": case "north": case "south":        return ClipboardTransform.FlipAxis.Z;
            default:                                     return ClipboardTransform.FlipAxis.X;
        }
    }

    /** Block count currently held, 0 when empty. */
    public static int size(ServerPlayerEntity player) {
        if (player == null) return 0;
        Clipboard cb = BuildPaliCoreFabricMod.getPlayerClipboard(player.getUuidAsString());
        return cb == null ? 0 : cb.getBlockCount();
    }

    private static boolean isAir(Block block) {
        String id = block.getId();
        return id == null || Block.isAirId(id);
    }

    private static long volumeOf(BlockPos3i min, BlockPos3i max) {
        return (long) (max.getX() - min.getX() + 1)
             * (max.getY() - min.getY() + 1)
             * (max.getZ() - min.getZ() + 1);
    }

    private static int maxVolume() {
        try {
            var cfg = BuildPaliCoreFabricMod.getConfig();
            if (cfg != null) return cfg.getMaxSelectionVolume();
        } catch (Exception e) {
            LOGGER.log(Level.FINE, "config unavailable, using default clipboard cap");
        }
        return DEFAULT_MAX_VOLUME;
    }
}
